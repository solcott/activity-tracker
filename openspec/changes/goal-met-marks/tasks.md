# Tasks

The sketches are `.impeccable/mocks/decision/goals-c-states.html` ("Week met", and the switch on the new goal form and the goal's page) and the feed card in `goals-now.html`. They're working material and aren't committed. iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Lexicons

- [x] 1.1 Add the optional boolean `sayWhenMet` to `goal.goal`, `goalMet` (`kind`, `measure?`, `every?`, open strings) and the optional `goalsMet` to `feed.defs#activityView`, and the optional `metBy` (activity URI, title, sport, local start date) to `goal.defs#periodView` (design.md decisions 1, 4 and 5). Verify: `./gradlew lintLexicons :core-lexicon:generateLexiconModels :core-lexicon:jvmTest --tests "*.LexiconMirrorTest"`.
- [x] 1.2 Run the `lexicon-auditor` agent over `goal.goal`, `goal.defs#periodView` and `feed.defs#activityView`. Verify: no mismatches reported.

## 2. Deriving marks

- [x] 2.1 Add the pure crossing walk beside `GoalProgress` in `core/lexicon/.../app/Goals.kt`. It takes a period's activities in start order with their amounts and returns the one whose running total reaches the target, or none. Verify: `GoalProgressTest` cases for the spec's "The run that crossed the line" and "Importing an earlier run", a sessions goal, and a period never met.
- [x] 2.2 Add a Flyway migration for `goal_met_marks` (design.md decision 2), indexed on `activity_uri` and on `author_did`, using the next free version after checking main. Verify: `./gradlew :server-appview:test` passes on H2.
- [x] 2.3 Add `rederiveGoalMarks(author)` (design.md decision 3). For each opted-in volume, sessions or event goal, count as the athlete would (`counted(author, author)`), keep met periods only (no skipped, paused or missed ones), walk each to its activity, and replace the author's rows. A met event marks the first activity on its date and of its sport that met it. Verify: AppView tests for every scenario in `goals/goal-met-marks`' "Which activity carries the mark", including an Only me run crossing the line and a combined activity marked once under its combined URI.
- [x] 2.4 Call rederive from activity upsert, delete, combination changes and moves between places; from goal upsert and delete; and from applying or removing a takedown label; and once more after a space is dropped. Verify: AppView tests for each scenario in "Marks follow the athlete's activities", for turning the switch off, a raised target moving the mark, and a takedown moving it, plus a timing test over a 3-year weekly goal.

## 3. Serving marks

- [x] 3.1 Add `goalMetMarksOf(uris)` to `Views.hydrate`, de-duplicated per activity on `(kind, measure, every)`, and serve `goalsMet` on every activity view. Verify: route tests where alice's Only me goal marks her public run and bob sees the mark on the feed, profile and detail reads but gets nothing from `getGoals`; an Only me marked run's mark goes to alice alone; and a blocked viewer gets neither the run nor the mark.
- [x] 3.2 Serve `metBy` on the owner's period views through `servedTo(owner)`. Verify: `getGoal` and `getGoals` route tests where alice gets `metBy` on the met week and bob, a follower of her Followers goal, doesn't.
- [x] 3.3 Add a Goals entry to `.agents/rules/privacy-model.md` covering add-goals and this change (design.md decision 7), and point `GoalViews`' KDoc and `appview.md`'s privacy inventory at it. Verify: `scripts/check-agent-sync.sh` passes and the entry names `goals`, `goal_pause_notes` and `goal_met_marks` with who each is served to.

## 4. Shared client words and data

- [x] 4.1 Add the `goalMet` `AppText` function to `:app-common-api` with its strings ("Weekly distance goal met", the month, year, one-span and event forms, "Goal met" for unknown parts, "2 goals met") and a flag drawable in `:ui-resources`. Run `generateIosResources`. Verify: a common test over every kind, measure and period, plus an unknown one, and `./gradlew generateIosResources` leaves no diff on a second run.
- [x] 4.2 Write `sayWhenMet` through `GoalRepository`'s existing put-goal outbox operation, only when true, keeping unknown fields on edit. Verify: repository tests for turning it on and off and for editing a goal whose record carries a field this client doesn't know.

## 5. Activity page and feed card

- [x] 5.1 Add a met-goal `LogbookStoryKind` with no jump, after With, in `ActivityLogbook.story`, and draw it with the flag in ink in `LogbookPanel` (Compose) and `LogbookPanelView.swift`. Add a sample with a PR and a met goal to the detail fixtures. Verify: `ActivityLogbook` unit test for the spec's "A run that met a goal", a UI test that the item isn't clickable, updated Android screenshot references, and the iOS logbook snapshot.
- [x] 5.2 Add the goals-met line after the figures in `ActivityCardContent`, drawn by `ActivityCard.kt` and `ActivityCardView.swift`: one mark's words, or "N goals met". Add feed samples for one and two marks. Verify: `ActivityCardContentTest` for both, a UI test that the line is never drawn in the kudos colour, updated Android screenshot references (`FeedScreenshots`), and the iOS feed card snapshot.

## 6. Goal screens

- [x] 6.1 Add the Say when it's met switch to the new goal form after Who sees it, off, with its line following the kind, measure and period, in `NewGoal*` and `NewGoalView.swift`. Verify: `NewGoalPresenterTest` saves it off by default and on when switched, a UI test for the spec's "The switch's line follows the goal", and updated screenshots and iOS snapshots.
- [x] 6.2 Add the switch to a goal's page after Who sees it, for the owner only, saving at once with the line that it applies to past periods too, in `GoalDetail*` and `GoalDetailView.swift`. Verify: `GoalDetailPresenterTest` for turning it on and for its absence for another viewer, and updated screenshots and iOS snapshots.
- [x] 6.3 In the This week card, for a met goal with the switch on, show "Saturday's run said so" and the line naming the activity and the goal's visibility. Tapping it opens the activity. Do this in `Goals*` and `GoalsView.swift`, with a "week met" sample. Verify: `GoalsPresenterTest` for the tap, `GoalsUiTest` for the spec's "A met week" and its absence on another athlete's page, and updated screenshots and iOS snapshots.

## 7. Finish

- [x] 7.1 Run `./gradlew check` and the iOS snapshot suites touched above. Verify: both pass.
- [x] 7.2 On the local stack, as alice, turn on Say when it's met for an Only me weekly goal and record runs across the target. Then, as bob following her, confirm the public run that crossed shows the mark on the feed card and the activity page, that her goals stay hidden, and that deleting an earlier run moves or removes the mark. Verify: the walk's results are recorded in the Goals surface brief's finish review.
