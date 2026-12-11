# Design

## Context

See proposal.md for why, and the specs for the behaviour. What add-goals left that this builds on:

- **Goal records.** `app.activitytracker.goal.goal` is stored by its visibility (repo or tier space) and indexed into `goals` from every place (`index/GoalIndex.kt`, `V110__goals.sql`). Its Kotlin models are generated (`app.activitytracker.goal` is in `lexicon-overrides.json`'s generated list), and the calendar and progress rules beside them in `core/lexicon/.../app/Goals.kt` are hand-written.
- **Progress is computed at read time.** `GoalViews.progressOf` totals the athlete's counted activities per local day (`dayTotals`) for the viewer and hands them to `GoalProgress` (shared in `:core-lexicon`), which derives the periods, outcomes, skips, pauses and runs. Nothing about goals is stored per activity.
- **Activity views.** `Views.hydrate` builds every `ActivityView` the AppView serves (feed, profile, detail, club). It only gets rows the viewer may already see, and adds derived facts by batch lookups keyed on the page's URIs (`partnersOf`, `clubEventsOf`, `detailsOf`).
- **Client surfaces.** The panel's story is `ActivityLogbook.story` (`feature/detail/api`), drawn by `LogbookPanel` in Compose and `LogbookPanelView.swift`. The card's words come from `ActivityCardContent` (`app/common/api`), drawn by `ActivityCard.kt` and `ActivityCardView.swift`. The goal form and page are `NewGoal*` and `GoalDetail*` in `feature/goals`, plus `NewGoalView.swift` and `GoalDetailView.swift`.
- **Privacy docs.** `.agents/rules/privacy-model.md` has no goals entry yet. add-goals' privacy rules live only in its specs and `GoalViews`' KDoc.

## Goals / Non-Goals

**Goals:**
- Serving a mark costs `hydrate` one indexed lookup per page, never a progress computation.
- A mark is always the one the athlete's own progress would name, Only me activities included, kept up to date as the athlete's activities change.
- A mark never carries more than its three words' worth of fields.

**Non-Goals:**
- Marks for the `mark` and `club` kinds that goal-marks and club-goals add. They can opt in later by extending the derivation.
- Notifying followers when a goal is met.
- Liking or commenting on a mark itself.

## Decisions

### 1. `sayWhenMet` on the goal record, absent meaning off

The goal record gains an optional boolean `sayWhenMet`. Clients write it only when it's true, so goals saved before this change and by older clients read as off, and an older client that edits a goal keeps the field (the record round-trips through `AtJson` with unknown keys kept, as add-goals does for unknown kinds). The switch saves through the same outbox `putRecord` as other goal edits, at the goal's own place.

*Alternative:* a separate record or a profile-wide setting. Rejected: the setting is per goal and has no privacy of its own beyond the goal's, so it belongs with the goal.

### 2. Marks are stored in a derived table, `goal_met_marks`

A new table holds one row per met period of an opted-in goal: `goal_uri`, `author_did`, `period_start`, `activity_uri`, and the three served fields `goal_kind`, `goal_measure` (null for sessions and event), `goal_every` (null for one span and event). `every` alone is a reserved word in H2. It is indexed on `activity_uri` for `hydrate` and on `author_did` for rederiving. A Flyway migration adds it. Its number is the next free one when this lands: main holds V109 and V111, add-goals took V110, and the account-types change holds V112, so it's V113.

*Alternative:* derive marks inside `hydrate`. Rejected: a feed page spans many authors, and deciding which activity crossed a target needs the author's whole period, Only me activities included, which `hydrate`'s viewer-scoped reads never see. That would mean computing each author's progress on every feed read.

### 3. Rederive per athlete, inside the indexing transaction

`rederiveGoalMarks(author)` replaces every row of an author's opted-in goals in the same transaction as the change that triggered it. It runs from:
- the activity index paths: upsert, delete, combination changes, and a held copy moving place, since a visibility move can change a combination's validity;
- the goal index paths: upsert and delete, so the switch, targets, pauses and skips are all covered;
- applying or removing a takedown label on an activity.

For each opted-in goal it counts as add-goals does, with the athlete as the viewer (`goalCounted(author, author)`, shared with `GoalViews`, so Only me counts and recordings, members and taken-down activities don't), feeds `GoalProgress`, and keeps the met periods. For each met period it walks that period's counted activities in start order to the first whose running total reaches the target. For a met event it takes the first activity on its date and of its sport that met it, found in the same activity read, so `eventTries` stays as it is.

The walk lives beside `GoalProgress` as a pure function (`goalCrossing`), so `GoalProgressTest` covers it without a database.

*Alternative:* a background worker rederiving from a dirty set, or rederiving once per import batch. Rejected for now: rederive runs per write, as club stat totals do, and for an athlete with no opted-in goal it costs one indexed read of their goals. With one, it's one read of their counted activities since their earliest such goal. `GoalMetMarksTest` bounds a 3-year weekly goal's rederive under 2 seconds on H2.

### 4. `goalsMet` on `feed.defs#activityView`, words made on the client

`activityView` gains an optional `goalsMet: goalMet[]`, where `#goalMet` is `{kind, measure?, every?}` (open strings, as on the goal record), generated like the rest of `feed`. `hydrate` adds a `goalMetMarksOf(uris)` lookup, de-duplicated per activity on the three fields. It needs no viewer filter: `hydrate` only receives rows the viewer may see, and the mark goes wherever its activity goes (goals/goal-met-marks, "Who sees a mark"). A combined activity's mark is keyed on the combined URI, because members never count.

The words ("Weekly distance goal met") are made by one shared `AppText` function in `:app-common-api`, beside `ActivityCardContent`. The card, the panel's story and the goal form's line all use it, and iOS reads it through Swift export, so no platform spells it out. A `goalMet` of a kind or measure the client doesn't know reads "Goal met".

*Alternative:* serve the sentence. Rejected: the AppView serves no UI text anywhere else, and a localised client needs the parts.

### 5. The Goals page learns the marked activity from the period view

`goal.defs#periodView` gains `metBy`: the marked activity's URI, title, sport and local start date, served to the owner alone through the existing `servedTo(owner)` (as `countedDays` is). `GoalViews` reads it from `goal_met_marks`, so the This week card's "Saturday's run said so" needs no second query.

### 6. The flag icon

The story and the card draw a flag icon in ink. Compose takes a flag drawable added to `:ui-resources`. iOS uses the SF Symbol `flag`, or the generated sport-image pipeline if `generateIosResources` requires every drawable to have a counterpart. Neither uses the kudos colour (feed/feed-cards: only a given like or repost is amber).

### 7. Privacy docs

This adds a fact the AppView derives from private data (Only me activities and goals) and serves at a wider tier than its source. `.agents/rules/privacy-model.md` gains a Goals entry covering add-goals and this change together: what `goals` and `goal_met_marks` store, who each query serves, and the one deliberate widening, which is a met mark's three fields at its activity's tier, opted into per goal. `GoalViews`' KDoc points to it.

## Risks / Trade-offs

- [A mark on a public run tells followers the athlete reached a target that their visible runs alone don't explain, which hints that hidden activities exist] → Opt-in per goal, off by default. The switch's line says exactly what shows. No number, date or other activity is ever served.
- [Rederiving inside indexing slows hot paths for athletes with opted-in goals, above all a bulk import] → One activity read per write, bounded by the athlete's goals. An AppView test bounds a 3-year weekly goal. Batching per import is the next step if imports show it.
- [A missed trigger leaves a stale mark, such as a label path or reindex not calling rederive] → `server-appview` tests cover each trigger in the spec's "Marks follow the athlete's activities". A repo reindex writes through the same paths, and dropping a space rederives its athlete.
- [Turning the switch on marks years of old activities at once] → The goal page's line says it applies to past periods too (goals-page, "Say when it's met on a goal's page").
- [Older clients] → They ignore `goalsMet` and never write `sayWhenMet`, and editing a goal on an older client keeps the field.

## Migration Plan

1. The migration adds `goal_met_marks`. No backfill is needed: no goal has `sayWhenMet` yet.
2. Deploy the AppView before clients ship the switch, so a goal turned on is derived at once.
3. Rollback: clients stop offering the switch. The AppView can drop the table, after which `hydrate` serves no `goalsMet`. Records keep the field harmlessly.
