# Tasks

iOS snapshots compare only on an iOS 26.0 simulator; run them with `scripts/ios-test.sh`.

## 1. Design round

- [x] 1.1 Run an Impeccable round on the segment rows, Segments heading, Tracks card, logbook story and segment page efforts, from design.md decision 6: a phone and a wide window, light and dark, the largest text size, long nested names, and rides with no marks, one PR, and seven first times. Verify: the user approves the sketches, including the PR badge's colour, and any change from decision 6 is written back to design.md and the specs before group 4 starts.
- [x] 1.2 Update `DESIGN.md` and `.impeccable/design-full.md` (Logbook panel, Small badges, An activity's tracks, the Amber Is Kudos Rule) to the approved marks. Verify: no two entries disagree on a PR's colour.

## 2. Lexicon

- [ ] 2.1 Add the optional `personalMark` and `gainMs` to `feed.defs#effortView` with their known values (design.md decision 1), and correct `best`'s description. Verify: `./gradlew lintLexicons generateLexiconModels :core-lexicon:jvmTest`, and the `lexicon-auditor` agent reports no mismatches.

## 3. AppView

- [ ] 3.1 Add the pure `PersonalMarks` function (design.md decision 2). Verify: unit tests for every scenario in `segments/personal-marks` that needs no viewer, plus two activities with the same start.
- [ ] 3.2 Serve the marks from `getActivitySegments` and `getSegmentEfforts`, judged as the athlete, with `gainMs` only where the viewer may see the beaten time (design.md decision 3). Verify: `SegmentEffortsTest` and `LapTracksTest` cover the athlete, a follower, a stranger and a signed-out viewer over an Only me previous best; importing, trimming, combining and deleting; and `best` and `rank` unchanged.
- [ ] 3.3 Bound the read. Verify: a test with 30 segments and 500 earlier efforts on each answers within the limit the other effort timing tests use.
- [ ] 3.4 Record the exception in `privacy-model.md` and `appview-segments.md`: marks are judged over every tier and served with the effort, and the gain only beside a visible effort. Verify: `scripts/check-agent-sync.sh` passes and both files name the fields.

## 4. Shared words

- [ ] 4.1 Add the marks to `EffortTexts` and `TrackSession`, the heading summary to `ActivityPageTexts`, and the PR count and top 3 places to `ActivityLogbook.story`, with their strings, screen reader words and medal icon. Run `generateIosResources`. Verify: common tests for the spec scenarios, `SharedTextNamesTest`, and no diff on a second `generateIosResources`.
- [ ] 4.2 Add fixtures for a mixed ride, all first times, a podium place, a PR without a gain, and a ranked track PR. Verify: `:app-fixtures` compiles and the samples show in both UIs' previews.

## 5. Compose UI

- [ ] 5.1 Add the solid form to `MarkBadge` and draw the marks in `EffortRow`, the Segments heading and `TrackSessionsCard`. Verify: UI tests for the row's order, a row with no marks, and its merged semantics, and reviewed screenshot references including large text.
- [ ] 5.2 Draw the story's PRs in ink and its top 3 place with an amber medal in `LogbookPanel`. Verify: `ActivityLogbookTest` and reviewed screenshot references.
- [ ] 5.3 Show Best and PR on the segment page's efforts. Verify: a `SegmentUi` test for the spec's "Three times faster", and reviewed screenshot references.

## 6. iOS

- [ ] 6.1 Draw the same marks, in the system's own list style, in `EffortLine`, the Tracks section, the Segments heading, `LogbookPanelView` and `SegmentPage`. Verify: `SegmentTextTests` and reviewed snapshots, light, dark and at an accessibility text size.

## 7. Integration

- [ ] 7.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [ ] 7.2 On the local stack, as alice, ride a segment on an Only me ride, then faster on a Public one, then faster again. Verify: bob sees PR without a gain on the second and with one on the third, alice sees both gains, and deleting the first ride turns the second into a first time.
