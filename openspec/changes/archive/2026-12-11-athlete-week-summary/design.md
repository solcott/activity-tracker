# Design

## Context

See proposal.md for why. What the code has today:

- **No local copy of the athlete's activities.** Room caches feed pages (`feed_item`), the outbox and a key-value table, nothing more. The athlete's own activities by start time come from the AppView: `ActivityViews.ownViewsStartedBetween(since, until)` (`:core-data-activity`, implemented by `FeedRepository` in `:core-data-feed`), which pages `getAuthorActivitiesByStart` and drops what was deleted this session. Combine suggestions, the club thread picker and the combine picker already use it.
- **Saves wait in the outbox.** `OutboxEntity.pendingActivity(did)` decodes a queued activity put into an `OwnActivity`, and `OutboxDao.queueState(did)` is a flow that changes on every enqueue and drain.
- **Goals don't sum on the device.** The AppView works out each goal's periods, counting only what the goal's rules admit; `GoalsPage.of` only arranges them. Weekly periods start on Monday (`goalPeriodStart(GoalEvery.WEEK, day)` in `:core-lexicon`'s `Goals.kt`), and `GoalRepository.today()` is the clock's date in the device's time zone.
- **The iOS shell reads the session through `SessionHost`** (`:app-host`), whose Swift-facing state is wrapped values such as `shownUnits`; Compose presenters inject repositories.

## Goals / Non-Goals

**Goals:**
- One source of the week, so every surface that draws it shows the same numbers.
- Figures that move at once when the athlete saves, edits or deletes, and survive a cold start offline.

**Non-Goals:**
- Drawing the week anywhere: `app-shell-foundation` and the platform shells do that.
- Per-sport splits, elevation, or weeks before last week.
- Changing goals: the Goals page keeps the AppView's per-goal progress.

## Decisions

### Read the AppView, overlay the outbox, keep the last result

The summary is built from `ownViewsStartedBetween(lastMonday, nextMonday)`, with the outbox's pending activity puts laid over it by rkey (a pending put replaces the served copy, or adds a new one) and pending deletes removed. The last summary built from a successful read is kept in the key-value table as JSON (`AtJson`, under a key with the DID), together with the window it covers. When the read fails, the kept summary for the same window is used, with the outbox laid over it again.

- *Alternative: a local activity table.* Room would then hold every activity, which needs a sync with the AppView, conflict rules and a migration. That's far more than two weeks of sums need.
- *Alternative: a new AppView query returning the sums.* That would need a server change and a new lexicon. It would also still need the outbox overlay to move at once, and still fail offline. Fourteen days of the athlete's own activities is one page in practice (`Paging.MAX_LIMIT`), so the client sums them for free.

### Where it lives: `AthleteWeek` in `:core-data-activity`

`AthleteWeek` is a `@SingleIn(SessionScope::class)` class in the `activity` package. It exposes `week: StateFlow<WeekSummary?>`, which is null until the first build, plus `suspend fun refresh()`. It sits where `ActivityViews` and the outbox helpers already are. Goals sit above it and don't need it. Putting it in `:core-data-goals` would pull the shell's dependency up a layer for nothing.

**When it rebuilds:**
- on the first collection;
- when `queueState` changes, debounced so an import's thousands of queued writes rebuild it once;
- when the local date changes, at the next midnight in the device's time zone;
- on `refresh()`, which the feed's pull to refresh calls.

A rebuild after an outbox change re-reads the AppView only when the previous read is over a minute old. Otherwise it lays the outbox over the last served list again, so saving doesn't cost a request.

### The model: `WeekSummary` and `WeekDay` in `:core-model`

```kotlin
@Immutable data class WeekDay(val date: LocalDate, val movingTime: Duration, val distance: Int /* metres */, val activities: Int)
@Immutable data class WeekTotals(val movingTime: Duration, val distance: Int, val activities: Int)
@Immutable data class WeekSummary(val today: LocalDate, val thisWeek: ImmutableList<WeekDay>, val lastWeek: ImmutableList<WeekDay>) {
    val thisWeekTotals: WeekTotals; val lastWeekTotals: WeekTotals
}
```

The model holds SI integers, as the lexicons do. Units are applied where the week is drawn. The model lives in `:core-model` because contracts' value types live there and Swift export reaches them. `SessionHost` gains `shownWeek: StateFlow<ShownWeek>`, wrapped for Swift like `shownUnits`.

### Counting rules

- **Week start:** `goalPeriodStart(GoalEvery.WEEK, today)`, so the shell and goals can never disagree.
- **Day:** an activity counts on the day of `record.startedAt` in the device's time zone, the zone `today` uses.
- **Combined activities:** views with `combinedInto != null` are skipped, so the combined activity counts once. For pending puts, members are skipped the same way, by their `combined` link.
- **Time:** `movingTime ?: elapsedTime`.
- **Distance:** `distance ?: 0`.
- **Visibility:** every activity counts. `ownViewsStartedBetween` already returns the athlete's own non-public activities to them.

### Sign-out

`AthleteWeek` contributes an `AccountCleanup` that deletes the kept summary for the DID.

## Risks / Trade-offs

- **Travel across time zones.** Days follow the device's current zone, not the zone each activity was recorded in, so an activity near midnight can move a day after a flight. Goals' `today` has the same rule. Accepted for now.
- **The AppView is behind.** A saved activity leaves the outbox before Jetstream has indexed it. For a moment it is in neither list, and the week drops back. **Mitigation:** after a drain, keep laying the just-sent puts over the served list until it contains their rkeys or a minute passes. This is the same window the feed's optimistic overlay covers (`FeedState`), so reuse that overlay if it exposes the athlete's own pending activities.
- **Large imports.** An import queues many writes at once. **Mitigation:** the debounce, and the overlay reads only activity puts whose `startedAt` falls in the fourteen days.
- **More than one page.** An athlete with over `Paging.MAX_LIMIT` activities in fourteen days still gets paged reads, which `ownViewsStartedBetween` already handles up to `MAX_RANGE_PAGES`.

## Migration Plan

Nothing to migrate: no schema, lexicon or server change. The key-value entry is created on the first successful read. Rolling back removes the class, and the orphaned key is harmless.
