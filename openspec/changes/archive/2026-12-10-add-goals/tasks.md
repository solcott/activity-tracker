# Tasks

The direction is option C of this change's decision round. Its sketches are `.impeccable/mocks/decision/goals-page-v2.html` (column C), `goals-c-states.html` and `goals-c-pause.html`. They're working material and aren't committed, and they predate the split: drop their met-mark, Marks and Club parts. iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Direction

- [x] 1.1 Write the Goals surface brief with its direction contract (THESIS, OWN-WORLD, STORY, FIRST VIEWPORT, FORM with `seed:e2b1771c389d7520`, FINISH) through `impeccable surface-brief`, targeting `feature/goals/ui/.../GoalsUi.kt` and the iOS views. Verify: `impeccable surface-brief read` prints it.
- [x] 1.2 Add Goals to `.impeccable/redesign-status.md` as direction chosen, with the three later goal changes listed as not started. Verify: every goal screen is listed exactly once.

## 2. Lexicons

- [x] 2.1 Add `lexicons/app/activitytracker/goal/`: the `goal` record (design.md decision 1, without `sayWhenMet`, `mark` or `club`), the `pauseNote` record (self only), `defs` (`goalView`, `periodView`, `progressView`), and the queries `getGoals`, `getGoal` and `getGoalHistoryPreview`. Verify: `./gradlew lintLexicons`.
- [x] 2.2 Mark the `goal` namespace `generated` in `lexicon-overrides.json`, add the NSIDs to `Nsid` and `Nsid.indexedCollections`, and declare any deliberate difference. Verify: `./gradlew :core-lexicon:generateLexiconModels :core-lexicon:jvmTest --tests "*.LexiconMirrorTest"`.
- [x] 2.3 Run the `lexicon-auditor` agent over the new NSIDs. Verify: no mismatches reported.

## 3. AppView

- [x] 3.1 Add a Flyway migration for `goals` (by author, rkey, origin tier) and `goal_pause_notes`, plus an index on activities by author and local start date if one is missing. Verify: `./gradlew :server-appview:test` passes on H2.
- [x] 3.2 Index goals from repos and every tier space, idempotently, treating every field as untrusted (bounded strings, known units, at most 100 targets, pauses and skips). A visibility move is a delete in one origin and a put in another. Verify: indexer tests for create, update, a move between tiers, a delete, and a malformed record skipped.
- [x] 3.3 Derive progress (`goals/goal-progress`): what counts, local-date periods with the client date rule, outcomes including skipped and paused, runs, pace and the daily series for spans. Verify: unit tests for each scenario in `goal-progress` and `goal-pauses`, including the late Sunday run and a pause starting mid-week.
- [x] 3.4 Serve `getGoals`, `getGoal` and `getGoalHistoryPreview`. Each viewer is served only what its tier admits, progress counts only activities and detail categories the viewer may see, blocks and take-downs apply, and notes go to the author alone. Verify: route tests for the owner, a follower, a mutual, a stranger, a blocked viewer and an Only me activity in a Followers goal.

## 4. Client data

- [x] 4.1 Add `:core-data-goals` (package `goals`) in a new layer above the independent domains. Update `DomainLayersTest` and re-export it from `:core-data`. Verify: `./gradlew checkModuleBoundaries :core-data:jvmTest --tests "*.DomainLayersTest"`.
- [x] 4.2 Add `GoalRepository`: reads through `XrpcClient`, and writes as outbox operations (put a goal, move it between tiers, skip, pause, pause several, resume, end, delete, put or delete a pause note) contributed into `OutboxOperation`, with discard cleanup in `OutboxDiscards`. Verify: repository tests with `MockEngine` and the in-memory Room outbox, including a move whose second write fails and retries.

## 5. Contracts, presenters and fixtures

- [x] 5.1 Scaffold `feature/goals/{api,presenter,ui}` with the `new-screen` skill: `GoalsScreen`, `GoalDetailScreen` (not `GoalScreen`: its state would clash with the lexicon's `GoalState`), `NewGoalScreen` and the Pause goals sheet (`GoalPausesScreen`), with `State` and `Event` in `-api`. Add the screens' paths to `AppLinkRoutes`. Verify: `./gradlew checkModuleBoundaries checkSwiftExportSources`.
- [x] 5.2 Add the text rules to `-api`: This week's sentence, each kind's names and kickers, pace standing ("3 days ahead"), history headlines, pause and skip lines, and the charts' spoken sentences. Their strings go in `:ui-resources`. Verify: unit tests for each example in `goals-page` and plurals.
- [x] 5.3 Write the presenters: the Goals page (sections derived from goals and progress), a goal's page, the new goal form (`TextFieldState` fields, the history preview, `changes` and the save bar), and pausing several goals. Use `rememberSingleFlight` for writes. Verify: presenter tests for each `goals-page` scenario and a double-tapped Add goal writing once.
- [x] 5.4 Add fixtures in `:app-fixtures`: the Goals page (two weekly goals, met, skipped, paused, empty, loading, failed), a weekly goal's page with skips and pauses, a span goal, an event, the new goal form at each kind, a follower's view, and Pause goals. Verify: `./gradlew :app-fixtures:jvmTest` and `./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest"`.

## 6. Compose

- [x] 6.1 Add `PeriodBars` (met, missed, skipped hatched, paused flat, current lighter, target line) and `PaceChart` (cumulative against a dashed pace line with a Today rule) to `:app-common-ui`, each read as one sentence. Verify: UI tests for the spoken sentence and `ComponentPreview` screenshots, light and dark.
- [x] 6.2 Build `GoalsUi`: the This week card (with `WeekStrip`), the kind cards, the Paused strip, the empty state, and the menu with Pause goals. Verify: `GoalsUiTest` for Undo on a skip and opening a goal, then screenshots checked at phone, tablet and desktop, light and dark, at large text.
- [x] 6.3 Build `GoalUi`, `NewGoalUi` (with `AppSaveBar`, Cancel asking first) and the Pause goals sheet, from `AppSummaryStrip`s and `AppChoiceList`. Verify: UI tests for choosing Pause with a date and adding a goal, then screenshots checked as in 6.2.
- [x] 6.4 Add the goal tiles to the head of the athlete's own feed, and the Goals card to the profile. Verify: `FeedUiTest` (tiles on one's own feed only) and profile UI tests (the follower's view and no card), then their screenshots updated.
- [x] 6.5 Run `ScreenshotCoverageTest` and the Android screenshot suite after updating references. Verify: both pass, and only goal, feed head and profile files changed.

## 7. iOS

- [x] 7.1 Add `PeriodBars` and `PaceChart` (Swift Charts) to `iosApp/iosApp/Design`, with `DesignGallery` entries. Verify: `DesignSnapshotTests` on iPhone 17 / iOS 26.0.
- [x] 7.2 Add `GoalsView`, `GoalView`, `NewGoalView` (`SaveBar` in a bottom `safeAreaInset`) and the Pause goals sheet over the presenters, and run `generateIosResources`. Verify: new `GoalsSnapshotTests` light and dark at iPhone and iPad sizes, and `checkIosResources`.
- [x] 7.3 Add the feed's goal tiles and the profile's Goals card to the native feed and profile. Verify: their snapshot tests re-recorded and checked by eye.
- [x] 7.4 Build with `xcodebuild` and walk the flow in the simulator: add a goal, skip a week, pause until a date, open history. Verify: the build passes and the screenshots are attached to the finish review.

## 8. Integration

- [x] 8.1 On the local stack (`scripts/dev.sh --seed alice`), add an Only me and a Followers goal as alice. As bob following her, check the profile shows only the Followers goal with progress leaving out her Only me runs. Verify: the steps and results recorded in the finish review.
- [x] 8.2 Run `./gradlew check`. Verify: it passes.
- [x] 8.3 Run the impeccable finish review against the surface brief and record the verdict in it. Update DESIGN.md with `PeriodBars`, `PaceChart` and the goal tiles. Verify: the brief's FINISH line is discharged.
