# Tasks

The sketch is the Marks card in `.impeccable/mocks/decision/goals-page-v2.html`. It's working material and isn't committed. iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Lexicons

- [ ] 1.1 Add the `mark` kind and `#mark` (`subject` open, `segment` strong ref, `distance`) to `goal.goal`, `attempts` (`#attempt`: `day`, `value`) to `goal.defs#periodView`, and `goal.getMarkPreview` (design.md decisions 1, 5 and 7). Verify: `./gradlew lintLexicons :core-lexicon:generateLexiconModels :core-lexicon:jvmTest --tests "*.LexiconMirrorTest"`.
- [ ] 1.2 Add `bestEfforts` (`{distance, seconds}`, at most 7) to `feed.activity` and `feed.activityDetails`, and file it under speed in `DetailCategory` (design.md decision 2). Verify: `DetailCategoryTest` and `DetailRecordsSerializationTest` cover it, and `LexiconMirrorTest` passes.
- [ ] 1.3 Add the open `subject` to `feed.defs#goalMet` and `mark` to its `kind` values (design.md decision 9). Verify: `LexiconMirrorTest` passes.
- [ ] 1.4 Run the `lexicon-auditor` agent over `goal.goal`, `goal.defs`, `goal.getMarkPreview`, `feed.defs#goalMet`, `feed.activity` and `feed.activityDetails`. Verify: no mismatches reported.

## 2. Shared rules

- [ ] 2.1 Add `BestEfforts.of(distance, time)` to `:core-model` with the standard distances (design.md decision 2). Verify: unit tests for the spec's "A 12 km run", a stream with a pause, a run shorter than 400 m, and a 10-hour stream under a time bound.
- [ ] 2.2 Add `MarkProgress(record, today, attempts)` beside `GoalProgress` in `core/lexicon/.../app/Goals.kt`, and accept `mark` in `GoalRecord.known` (design.md decision 5). Verify: `GoalProgressTest` cases for "Beaten on the second try", "Out of time", "An effort before the goal", "Lowering a mark's target", an FTP met by a higher entry, and an unknown subject listed with no value.

## 3. Saving best efforts on the client

- [ ] 3.1 Write `bestEfforts` from `CardPreviewData` when recording, importing and combining, and recompute it in `ActivityTrimmer`. Verify: `CardPreviewDataTest` and a trimmer test showing a trimmed run's 5 km best changes, and `RecordFlowPresenterTest` showing a saved run carries it.
- [ ] 3.2 Check that `ActivityLayout` puts `bestEfforts` in the Pace/Speed tier's details when that category is narrower than the activity. Verify: a layout test for the spec's "Pace kept Only me".

## 4. AppView indexing

- [ ] 4.1 Add a Flyway migration for `activity_best_efforts` and `athlete_ftp` (design.md decisions 3 and 4), using the next free version after checking main. Verify: `./gradlew :server-appview:test` passes on H2.
- [ ] 4.2 Index `bestEfforts` by origin from activity and details records, replaced on each upsert and delete. Verify: AppView tests where a Public run with Only me Pace/Speed stores its rows at `self` only, and deleting the details record drops them.
- [ ] 4.3 Add `actor.privateDetails` to the tier collections, and index only FTP entries (history entries for no sport or cycling, plus the current `functionalThresholdPower`) into `athlete_ftp`, with the public profile's under origin `repo`. Drop them with the record and when the space stops being readable. Verify: AppView tests for "FTP kept for followers", that no other private detail is stored, and that a dropped space removes the rows.
- [ ] 4.4 Validate a mark in `GoalIndex.requireValues`: a subject's required field present, target ≥ 1, distance from the standard list. Verify: indexer tests rejecting a segment time without a segment and a distance time of 3 km, and keeping an unknown subject.

## 5. AppView serving

- [ ] 5.1 Add the mark branch to `GoalViews.progressOf`: load the viewer's attempts per subject (`SegmentPlace.usesVisibleTo`, admitted `athlete_ftp` tiers, `activity_best_efforts` through `goalCounted`), run `MarkProgress`, and serve `value`, `target`, outcome and `attempts`. Verify: route tests for "A follower and an Only me effort", "FTP kept Only me", a blocked viewer, and a taken-down activity's effort left out.
- [ ] 5.2 Add `goal.getMarkPreview` for the athlete alone: their all-time best for the subject and the segments they have efforts on, most recent first, at most 50. Verify: route tests that alice gets her best and segments, and that a service-auth call for another athlete is refused.
- [ ] 5.3 Mark the met attempt's activity for segment time and distance time marks with Say when it's met on: add `mark` to `MARKED_KINDS` for those subjects, derive through `MarkProgress` over the owner's attempts, serve `subject` on `goalMet`, and rederive after the matcher's effort writes for an author (design.md decision 9). Verify: AppView tests for "The ride that beat the time", "Trimming the ride that beat the time", an FTP mark never marking, and bob seeing "Segment time goal met" on alice's public ride while getting none of her goals.
- [ ] 5.4 Update `.agents/rules/privacy-model.md`'s Goals entry and `appview.md`'s inventory for `athlete_ftp` and `activity_best_efforts`, and point `GoalViews`' KDoc at them. Verify: `scripts/check-agent-sync.sh` passes and the entry says who each table is served to.

## 6. Client data and words

- [ ] 6.1 Save marks through `GoalRepository`'s put-goal operation, keeping an unknown subject on edit, and read `getMarkPreview`. Verify: repository tests for saving each subject and for editing a mark whose record carries a field this client doesn't know.
- [ ] 6.2 Add the mark words to `GoalTexts`/`GoalGlance` ("Best 4:05 · 5 s to go", "Now 248 W · 12 W to go", "No attempt yet", "by Jan 31", subjects as kickers, "248 of 260 W") and `MarkChart` to `GoalCharts`, with strings in `:ui-resources`. Run `generateIosResources`. Verify: common tests over each subject, met and missed, and `./gradlew generateIosResources` leaves no diff on a second run.
- [ ] 6.3 Add "Segment time goal met" and "Distance time goal met" to the `goalMet` `AppText` and the switch's line. Verify: the common test over every kind covers both subjects and an unknown subject, which reads "Goal met".

## 7. Goal screens

- [ ] 7.1 Add the Marks card after Events in `Goals*` and `GoalsView.swift`, with a two-mark sample. Verify: `GoalsUiTest` for "Two marks", updated Android screenshot references and iOS snapshots.
- [ ] 7.2 Add the mark layout to `GoalDetail*` and `GoalDetailView.swift`: kicker, value, attempts chart with its headline, and Who sees it, Say when it's met (not for FTP), Change the goal and End, with no Pause or skip. Verify: `GoalDetailPresenterTest` and a UI test for "A mark's attempts", and updated screenshots and iOS snapshots.
- [ ] 7.3 Add the mark fields to `NewGoal*` and `NewGoalView.swift`: subject, segment (starred plus `getMarkPreview`'s), distance, target, By, "Your best", "Counts runs saved from now on" under a distance time, and the Say when it's met switch for segment and distance times only. Verify: `NewGoalPresenterTest` for "Adding a segment time" and an FTP, a UI test that the switch is absent for FTP, and updated screenshots and iOS snapshots.
- [ ] 7.4 Show marks in the feed's goal tiles with no bar, in the feed's tile code and its Swift view. Verify: a presenter or UI test for "A mark's tile", and updated screenshots and iOS snapshots.

## 8. Segment page

- [ ] 8.1 Give `NewGoalScreen` an optional `segment` that presets a segment time mark, with its link route and `LinkSample`. Verify: `NewGoalPresenterTest` opening with a segment, and `LinkRoundTripTest` and `LinkCoverageTest` pass.
- [ ] 8.2 End the Segment page's efforts part with Set a time goal, or "Your goal: under 4:00 · Best 4:05" opening the goal, in the segment presenter, its shared UI and `SegmentPage.swift`, never on a lift (design.md decision 10). Verify: segment presenter tests for "Setting a goal from the segment", "A goal already set" and "A lift", `checkModuleBoundaries`, and updated screenshot references and iOS snapshots.

## 9. Finish

- [ ] 9.1 Run `./gradlew check` and the iOS snapshot suites touched above. Verify: both pass.
- [ ] 9.2 On the local stack, as alice, set a segment time mark from the segment page with Say when it's met on, and an FTP mark, both as Followers, with her training at Followers. Ride the segment once under and once over the time at different visibilities, and save a run to see its best efforts. Then, as bob following her, confirm he sees only the attempts he may see, that her public ride that beat the time says "Segment time goal met", and that a non-follower sees neither goal. Verify: the walk's results are recorded in the Goals surface brief's finish review.
