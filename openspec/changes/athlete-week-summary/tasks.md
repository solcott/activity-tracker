# Tasks

## 1. Model

- [x] 1.1 Add `WeekDay`, `WeekTotals` and `WeekSummary` to `:core-model` (SI integers, `Duration` time, immutable lists, totals derived). Add a pure `WeekSummary.build(today, activities)` that applies the counting rules: Monday start via `goalPeriodStart`, the start day in the device zone, combined members skipped, `movingTime ?: elapsedTime`, no distance as 0. Verify with a `:core-model:jvmTest` covering the spec's Wednesday, combined ride, gym session, empty week and week-turnover cases.

## 2. Source

- [x] 2.1 Add `AthleteWeek` (`@SingleIn(SessionScope::class)`) to `:core-data-activity`'s `activity` package. It reads `ownViewsStartedBetween(lastMonday, nextMonday)`, lays the outbox's pending activity puts and deletes over it by rkey, and exposes `week: StateFlow<WeekSummary?>` and `refresh()`. Verify with a jvmTest on in-memory Room and a `MockEngine` AppView: a served week, plus a queued put and a queued delete, gives the expected days.
- [x] 2.2 Rebuild on `OutboxDao.queueState` (debounced), at the next local midnight and on `refresh()`, re-reading the AppView only when the last read is over a minute old. Verify with a jvmTest using a test clock and dispatcher: one rebuild for a burst of 500 queued writes, the weeks shift at midnight, and no second request within the minute.
- [x] 2.3 Keep the last served summary for the window in the key-value table (`AtJson`, a per-DID key), and fall back to it, with the outbox overlaid, when the read fails. Verify with a jvmTest where the AppView returns an error after one success, and a cold start with only the kept entry.
- [x] 2.4 Bridge the gap between a drained put and its indexing: lay just-sent puts over the served list until it contains their rkeys or a minute passes, reusing `FeedState`'s overlay if it has the athlete's own pending activities. Verify with a jvmTest where the outbox drains before the AppView serves the activity, and the week doesn't drop.
- [x] 2.5 Contribute an `AccountCleanup` that deletes the kept summary. Verify with a jvmTest: after `signedOut(did)` the key is gone, and running it twice is safe.

## 3. Exposure

- [x] 3.1 Add `shownWeek` (`StateFlow<ShownWeek>`) to `SessionHost`, wrapped for Swift as in `SwiftFlows.kt`, and run `AthleteWeek` with the session. Verify with `SessionHostTest`, and confirm the Swift export stubs regenerate cleanly (`ios.md`'s stub check).
- [x] 3.2 Have the feed's pull to refresh call `AthleteWeek.refresh()`. Verify with `FeedPresenterTest`: Refresh triggers a re-read.

## 4. Checks

- [x] 4.1 Confirm the privacy requirement: no new query, record or AppView code (`git diff --stat` shows no `server/` or `lexicons/` change). Run `./gradlew checkModuleBoundaries composeStabilityCheck` and the touched modules' `check` through gradle-runner.
