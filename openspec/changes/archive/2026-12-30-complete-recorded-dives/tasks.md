# Tasks

Don't build this beside `shift-recording-time` or `correct-pool-lengths`: all three edit `EntryEditor`, `FiguresChange` and the forms. The app isn't in production, so everything ships together. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon and AppView

- [x] 1.1 With the `lexicon-change` skill, add `recorded` and `typedFigures` to `feed.activity#dive` and `#diveTank`, and say in `waterType`, `gases` and `tanks` that they may be typed. Verify: `lintLexicons`, `LexiconMirrorTest`, and that a dive without them decodes as before.
- [x] 1.2 Bound both in the indexer as the dive's other fields are, and serve them. Verify: AppView tests as the athlete, a follower and a stranger, and for hostile values.
- [x] 1.3 Add visibility, lowest temperature and max depth to `MatchInputs`, so a changed dive's visit is placed again. Verify: `SiteVisits` tests for one added, corrected and cleared, a dive with no position, a narrower Dive data category, and that a changed title places nothing.
- [x] 1.4 Update the inventory in `privacy-model.md`. Verify: the `lexicon-auditor` agent reports no mismatch.

## 2. Rules and saving

- [x] 2.1 Write `DiveCorrections` in `core/model` (design decision 2). Verify: a test per row of its table, a recorded 0, a temperature chart with no summary value, one pressure recorded, a combined dive and a typed dive.
- [x] 2.2 Lay a change over a recorded dive, keeping and clearing the recorded values (design decisions 3, 4 and 7). Verify: tests for fill in, correct, correct again, restore by button and by typing, a gas row turned into a tank, two gases corrected into one, and the 8-tank limit.
- [x] 2.3 Work out air use beside a computer's own (design decision 5). Verify: tests for each numbered rule, a corrected size then restored, a gas with no tank details, and that typed dives' tests pass unchanged.
- [x] 2.4 Read gas switches through the corrections in one place. Verify: tests for one gas, two tanks of one gas, a deco gas, and a gas switched to twice.
- [x] 2.5 Apply the change in `ActivityMoves` as the move is sent (design decision 9). Verify: fake-PDS tests for a move sent twice, a value added on another device, recorded tanks that changed, and a title or dive site changed after it offline.

## 3. Combine and export

- [x] 3.1 Rebuild a combined dive when a member's figures change. Verify: tests for both scenarios, a rebuild offline that saves nothing, and existing combine tests unchanged.
- [x] 3.2 Say in Export that a rebuilt file holds typed values, and leave the marks out of an invite's copy. Verify: UDDF and FIT round trips of a corrected gas, a filled tank and a dive number, the original file unchanged, and an accept test.

## 4. The form and page

- [x] 4.1 Offer the Dive strip on recorded dives through `DiveEditor`, with the recorded value, Restore and the quiet line. Verify: presenter tests for each `feed/dive-editor` scenario on the form, both unit systems, an apnea dive, a combined dive and its member, and the save bar naming Dive.
- [x] 4.2 Open the tank sheet on a recorded tank, a gas with no tank and an added one. Verify: presenter tests for locked pressures, one recorded pressure, Restore for gas and size, Cancel, and Remove only on an added tank.
- [x] 4.3 Add the page's line, with the gas sentence. Verify: text tests for each figure edited and added, two gases, a dive with no deco figures, and `SharedTextNamesTest`.

## 5. Compose

- [x] 5.1 Draw the strip's and the sheet's new parts and the page's line. Verify: UI tests for Restore by keyboard, a screen reader's reading of a recorded pressure and of a corrected gas, and large text.
- [x] 5.2 Add samples and update the screenshot references: nothing filled in, filled in, corrected, a gas with no tank, the sheet with recorded pressures, the page's line. Verify: look at every changed image in light, dark, large text and wide.

## 6. iOS

- [x] 6.1 Draw the same natively, following `ActivityFormDiveStrip`. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [x] 6.2 Complete and restore a dive on a simulator, reading the accessibility tree. Verify: the recorded values are read, and Restore is a button.

## 7. Docs

- [x] 7.1 Update "Activity form" in `.impeccable/design-full.md`, and `activity-files.md` with how switches are read. Verify: `scripts/check-agent-sync.sh`.

## 8. Integration checks

- [x] 8.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [x] 8.2 On the local stack, as alice, import a FIT dive with a position and one gas and no tank. Correct the gas, add its tank, a visibility and a dive number, export it as UDDF, then restore it. Look as a stranger. Verify: page, chart and file agree, the stranger sees the marks, and depth and deco never change.
- [x] 8.3 On the local stack, open that dive's site as alice and as a stranger, with Dive data shown and hidden. Verify: the conditions follow each change, and the hidden dive adds nothing for the stranger.
- [x] 8.4 On the local stack, combine two computers' recordings of one dive, then complete the first. Verify: both change.
- [x] 8.5 Compare the built form with option A in the mockup, on a phone and in a wide window. Verify: the finish review in the surface brief has no open finding.
- [x] 8.6 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Before archiving, copy "Edit activity groups what it changes in three cards" from the main spec again and add a recorded dive's Dive to it. `shift-recording-time` and `correct-pool-lengths` change the same requirement.
- After archiving, reword the Purpose of `feed/dive-editor`, which speaks only of a dive nobody recorded.
- Archive the change with `openspec-archive-change` once it has merged.
