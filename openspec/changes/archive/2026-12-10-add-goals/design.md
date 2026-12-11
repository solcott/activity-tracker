# Design

## Context

See proposal.md for why. What exists that goals build on:

- **Where records live.** An activity's visibility is where it's stored: the repo for Public, the athlete's `app.activitytracker.space.athlete` space for each other tier, `self` for Only me. The AppView syncs every tier space and serves each record only to viewers `visibleTo` admits. Gear items work the same way and are the nearest precedent: indexed from the repo and every tier, with usage "totalled live over only the activities and references that viewer may see" (`api/GearViews.kt`).
- **Derived facts on activities.** The AppView already derives facts an activity shows and no record holds: segment PRs and efforts, the group pairs, linked club events.
- **Club stats.** `athlete_day_totals` and `athlete_month_totals` keep each athlete's day and month totals per club sport from their Public, Followers and Mutuals activities, never Only me, and serve only totals (`clubs/club-stats`). Weeks start on Monday, and each activity counts on its local start date against the viewer's current date.
- **Training thresholds** (FTP and others) are profile details with their own visibility and a history (`ThresholdHistoryScreen`).
- **UI vocabulary** (DESIGN.md): summary strips, choice lists, the save bar, the week strip, audience marks, year bars, figure strips.

## Goals / Non-Goals

**Goals:**
- One record shape for every goal kind, stored and served by the same tier rules as activities.
- Progress that never reveals more about an activity than the viewer could already see.
- A layout built from the existing design pieces, with one new chart (history bars against a target) and one reused (cumulative against a pace line).

**Non-Goals:**
- Training plans, suggested workouts or coaching. A goal measures; it doesn't prescribe.
- Notifications or reminders about goals (a later change).
- Goals other athletes can join, apart from club goals.
- Kudos or comments on a goal itself.

## Decisions

### 1. A goal is one record, `app.activitytracker.goal.goal`, stored by its visibility

A TID-keyed record with:
- `kind`: `volume`, `sessions` or `event` here, an open value that `goal-marks` and `club-goals` extend with `mark` and `club`;
- `sports`: the sport groups it counts (empty means every sport);
- `measure` for volume: `distance`, `movingTime` or `elevation`;
- `targets`: a list of `{from, value}` with integer units (metres, seconds, sessions), so a changed target applies from its date on and past periods keep theirs;
- `every`: `week`, `month` or `year` for a repeating goal, or left out for one span, which is then given by `start` and `end` dates;
- for an event: `name`, `date`, an optional `distance` and an optional target `time`;
- `pauses` (`{from, until?}`), `skips` (period start dates), `endedAt`, `createdAt`.

Like an activity, the record is in the repo when Public and in the tier space otherwise, and a visibility change moves it under the same rkey through the outbox. The client's default is Only me.

*Alternatives:* one collection per kind was rejected because the Goals page, history and pauses treat every kind alike, and an open `kind` lets later kinds come without a new collection. Keeping every goal in `self` with a separate visibility field was rejected because it breaks the rule that where a record is stored decides who sees it.

### 2. Pause notes stay in `self`

A pause's note (such as "Shoulder") is private even when the goal isn't. It goes in `app.activitytracker.goal.pauseNote`, in the `self` space under the goal's rkey, holding the note and the pause's `from`. Pausing several goals writes one note per goal. The AppView serves notes only to their author.

### 3. The AppView counts progress live, per viewer

`goal.getGoals` (an actor's goals, with this period's progress) and `goal.getGoal` (one goal with its period history) are served as gear usage is:
- **The owner** gets progress over all their activities, Only me included.
- **Anyone else** gets a goal only when its tier admits them, and its progress counts only the activities that viewer may see (`visibleTo`). A volume goal also counts only the figures whose detail category the viewer may see.
- Periods follow club stats: local start dates, weeks from Monday, and the client's current date when it sends one within a day of the AppView's.

Each period's outcome is derived when read: met, missed, skipped, paused, or the current one in progress. The run of met periods skips over skipped and paused ones.

*Alternatives:* computing on the client was rejected because a follower's view must count only what that follower may see, which only the AppView knows. Building on `athlete_day_totals` was rejected because those leave out Only me and don't know detail categories. A per-goal cache can come later if reads show it's needed (see Risks).

### 4. A new domain module above the independent domains

Goals read activities now, and with the later changes segments, profile thresholds and clubs, so `:core-data-goals` sits in a new layer above the eight independent domain modules. It contributes its outbox operations (`OutboxOperation`) and discard cleanup, and `DomainLayersTest` gains the layer.

### 5. Screens: option C of the decision round

Sketches: `goals-page-v2.html` (option C), `goals-c-states.html` and `goals-c-pause.html` under `.impeccable/mocks/decision/`. These are working material and are not committed.

- **Goals page.** The This week card leads: a kicker with the dates, one sentence of what's left across the weekly goals ("18 km and 1 run to go, 3 days left"), the week strip of the days that counted, each weekly goal's bar with the pace tick, and a tile with the last 8 weeks as bars (met in violet, missed in grey, the current week light). Then one card per kind for the longer goals: Distance & time and Events here (Marks and Club come with their changes). Each card shows its goals with their charts (cumulative progress against a dashed pace line, with a Today rule). Goals paused with no end date fold into a Paused strip at the foot.
- **A goal's page.** The kicker ("RUN · EVERY WEEK") and title, then this period, then the history chart against the dashed target line (met, missed, skipped hatched, paused flat), with its legend and headline ("Met 7 of 9 counted · 2 skipped · 1 paused"). Then the weekly average, best period and start date, then strips: Who sees it, Pause or skip, Change the goal. End this goal comes last, in its own card.
- **New goal.** Kind, then the goal's fields, then a line comparing the target with the athlete's own recent history, then Who sees it (a choice list on Only me), with Add goal in the save bar.
- **Empty.** "Set your first goal" with a line that goals stay Only me, and a strip per kind with an example.
- **Feed head.** A row of goal tiles that scrolls sideways, on the athlete's own feed only, while they have goals in progress.
- **Profile.** A Goals card with this week's sentence on the athlete's own profile, then a row per goal with its bar and audience mark, then All goals. Other viewers see only goals they may see, with no sentence.

The new shared pieces are the history bars (`PeriodBars`) and the pace chart (`PaceChart`), in `:app-common-ui` and `iosApp/iosApp/Design` (Swift Charts). Everything else reuses `WeekStrip`, `AppSummaryStrip`, `AppChoiceList`, `AppSaveBar` and `AudienceMark`. Violet stays on actions, the charts and selection. A met period uses ink check marks, never amber, which is kept for kudos.

## Risks / Trade-offs

- [Live progress over many goals or long spans is slow on a profile read] → Index activities by author and local start date per sport. Cap a profile card at its active goals. Add a per-goal, per-tier cache only if the timeline benchmarks (`docs/perf`) show a cost.
- [Changing a goal's visibility moves its record, and a move that fails halfway leaves two copies] → Use the outbox's existing move for activities, which is idempotent by rkey.

## Migration Plan

New collections, tables and routes only: a Flyway migration adds the goal tables, and the indexer adds the new collections to `Nsid.indexedCollections`. Nothing existing changes shape. Rollback is removing the routes. Records athletes wrote stay in their repos and spaces and are indexed again when goals return.

## Later changes

Decided in this round and planned in their own changes, so this one leaves room for them:

- **`goal-met-marks`.** A goal gets `sayWhenMet` (off by default). The AppView derives which activity took the goal over its target, the first in start order whose running total reaches it, and serves `activityView.goalsMet` as a kind, measure and period only ("Weekly distance goal met"). It never carries the target, the progress or the goal's URI. Whoever may see the activity sees the mark, whatever the goal's own tier. It's derived rather than written to the activity record, as PRs are, so imports and deletions move it without churning records.
- **`goal-marks`.** Kind `mark`: a segment time, an FTP or a pace over a distance. The current value is served only at the narrowest of the goal's tier and its source's: segment efforts as `segments/segment-efforts` serves them, FTP at the threshold detail's visibility.
- **`club-goals`.** A club's admins write `club.goal` records where the club keeps its events, served to the same audience. Progress is the club's stats total over the goal's span (`clubs/club-stats`), so Only me activities and unlisted members never count. Joining writes the member's own goal of kind `club` naming it, and their share is their own total, served only to them.
