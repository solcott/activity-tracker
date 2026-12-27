# Tasks

Start after `no-map-activity-pictures` is merged. The app isn't in production, so there is no staged release: deploy the AppView first, then the clients. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon

- [x] 1.1 With the `lexicon-change` skill, add `highlights` and `#highlight` to `feed.defs`, `firstVisit` to `#siteReach` and `hardestYet` to `#tickView`, all optional. Verify: `./gradlew lintLexicons :core-lexicon:jvmTest`.

## 2. AppView: judging

- [x] 2.1 Write the pure functions for distances, sends and visits beside `PersonalMarks`. Verify: unit tests for each scenario in `feed/activity-highlights`: ties, first of a kind, implausible times, equal starts, routes apart from boulders, ungraded routes, several sends of one grade.
- [x] 2.2 Add the next free Flyway migration for `activity_highlights` and its Exposed table. Verify: `:server-appview:test` applies it on H2.
- [x] 2.3 Rederive the subjects a change touches, at every point that calls `rederiveGoalMarks`, sharing its lock and deferral, and when a route's grade or duplicate changes. Verify: index tests for add, import of an older activity, edit, category move, trim, combine, uncombine, delete, take-down and a grade change.
- [x] 2.4 Compare the table with a full derivation after each step of a random series of changes. Verify: the test passes with a fixed seed and 200 steps.
- [x] 2.5 Fill the table once per athlete in a one-off worker. Verify: a test over activities indexed before the migration, and a second run that changes nothing.

## 3. AppView: serving

- [x] 3.1 Serve `highlights` from `hydrate`, each kind through its source's own visibility rule, in leading order, and the two row flags. Verify: AppView tests over HTTP for the athlete, a follower and a stranger, with Pace/Speed, Map and Ticks each narrower than the activity, an Only me earlier activity, a block, and a segment the viewer isn't served.
- [x] 3.2 Bound the cost of a feed page. Verify: a test that a page of 50 activities makes the same number of statements for athletes with 5 and with 500 earlier activities.
- [x] 3.3 Check that card and page agree. Verify: a test that `highlights`' segment PRs equal `getActivitySegments`' PR marks for the same viewer.
- [x] 3.4 Update `privacy-model.md` and `appview-visibility.md`. Verify: `scripts/check-agent-sync.sh`.

## 4. Shared text and Compose

- [x] 4.1 Write `HighlightTexts` with its strings, spoken label and the summit icon, and use it in `ActivityCardContent` and `LogbookTexts.story`, with "segment PRs". Verify: unit tests for each scenario in the three client specs, `SharedTextNamesTest`, and `./gradlew generateIosResources`.
- [x] 4.2 Add samples: a run with several PRs and a goal, one segment PR, a long segment name, a climb with a hardest send, a first summit, and a card with an effort picture and a highlight. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [x] 4.3 Draw the card's line, the story's items and their jumps, and the marks in the Summits and passes and Routes cards. Verify: UI tests for the order on the card, no gap without a highlight, one spoken phrase, and each jump.
- [x] 4.4 Update the screenshot references. Verify: look at every changed image, in light, dark and the largest text.

## 5. iOS

- [x] 5.1 Draw the same in `ActivityCardView`, `LogbookPanelView` and the two cards, from the same Kotlin texts. Verify: snapshots on iOS 26.0 in light, dark and an accessibility size, and an accessibility label test for the line.

## 6. Older runs

- [x] 6.1 Make sure every run with a distance stream has its best efforts: `EffortPictureUpgrade` in `no-map-activity-pictures` adds them, as the user agreed; build a temporary step here only if it ran without them. Verify: tests for a run without them, one whose Pace/Speed is Only me staying there, a ride left alone, and an interrupted run.
- [x] 6.2 Run it on the local stack, then on the real accounts with the user's go-ahead. Verify: no run with a distance stream lacks best efforts, and feed order and inbox are unchanged.
- [x] 6.3 Delete the step if this change added it. Verify: `./gradlew fastCheck`.

`EffortPictureUpgrade` ran on the real account before this change began and is deleted there, tests included, so nothing was built here. Checked 2026-12-27 in the local index: no run with a distance stream lacks best efforts. The real account has no runs at all (rides, walks, skiing and hikes), so it shows no distance PRs yet; the 82 runs with them are `importprofile.test`'s.

## 7. Finish

- [x] 7.1 Run the Impeccable finish review on the card and page, on Compose and iOS, against the sketches, then update DESIGN.md, `.impeccable/design-full.md` and both surface briefs. Verify: the review's material fixes are done.
- [x] 7.2 Run `atproto-guidelines-review` and the `lexicon-auditor`. Verify: no open findings.
- [x] 7.3 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [x] 7.4 On the local stack with two accounts, check a distance PR, a segment PR and a first summit in the feed and on the page, then hide the run's Pace/Speed and delete the earlier run. Verify: the follower's card and page change as the specs say.

7.4 done (2026-12-27): over HTTP against the local PDS and Jetstream with carol's runs and dave following, on a copy of the local index; then in the iPhone app signed in as alice, following bob, with main's AppView on port 8081. The feed and the pages showed a distance PR, a new hardest send, segment PRs and first visits to a summit and a pass. The distance PR left the follower's card and page when the run's best times were taken off its record, as hiding its pace does, and when the earlier run was deleted. For 61 activities with segment PRs or first visits, card and page agreed.
