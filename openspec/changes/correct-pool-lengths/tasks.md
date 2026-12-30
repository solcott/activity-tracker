# Tasks

Start after `shift-recording-time` has merged, if it is being built. Don't build this beside it or `complete-recorded-dives`: all three edit `EntryEditor`, `FiguresChange` and the forms. The app isn't in production, so everything ships together. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon and AppView

- [ ] 1.1 With the `lexicon-change` skill, add `recordedLengths` to `feed.activityStreams`, `recordedPoolLength` to `feed.activity`, and the known value `lengths` to `typedFigures`. Verify: `lintLexicons`, `LexiconMirrorTest`, and that records without them decode as before.
- [ ] 1.2 Keep `recordedLengths` with the lengths in `DetailStreams`, and take the mark and pool off a record whose lengths are stored narrower. Verify: `ActivityLayout` tests for core lengths, narrower lengths, and an audience widened and narrowed.
- [ ] 1.3 Serve both from the AppView within the limits lengths have. Verify: AppView tests as the athlete, a follower and a stranger, and for hostile values.
- [ ] 1.4 Update the inventory in `privacy-model.md`. Verify: the `lexicon-auditor` agent reports no mismatch.

## 2. Rules

- [ ] 2.1 Write split, join, remove, put back and stroke changes in `core/model` (design decision 3). Verify: tests for odd seconds and strokes, no stroke count, a one-second length, a rest between, the last length, an unknown stroke, and a split after a join.
- [ ] 2.2 Write the likely-miscount rule (design decision 2) and try its bounds on the pool swims in the fixtures. Verify: a test per scenario, tests at each bound, a change of stroke, a warm-down, and that the fixtures' correct swims get no suggestion; record any changed bound in design.md.
- [ ] 2.3 Work out the record, charts and laps from corrected lengths, and Restore (design decision 4). Verify: tests per row of its table, laps that add up, rests kept flat, a stroke change that leaves an odd distance alone, and ten corrections then Restore giving the recorded values.

## 3. Saving

- [ ] 3.1 Carry a `LengthsChange` in `FiguresChange` and apply it in `ActivityMoves` (design decision 7). Verify: fake-PDS tests for a move sent twice, one cut short after the streams, a pool alone, Restore, and a title changed after it offline.
- [ ] 3.2 Drop the lengths part when the recorded lengths changed, and say so on the uploads page. Verify: a test with a trim made meanwhile, that the title still saves, and the page's text.
- [ ] 3.3 Show a queued correction at once in the page, charts and week. Verify: repository tests that end the same before and after the outbox drains.

## 4. Trim, combine and export

- [ ] 4.1 Cut both lists in a trim and work out the recorded distance from what is left. Verify: `ActivityTrimmerTest` for both scenarios, a cut between two halves, and an uncorrected swim unchanged.
- [ ] 4.2 Rebuild a combined activity when a member's lengths change, and mark it. Verify: tests for both scenarios, back-to-back swims, a rebuild offline that saves nothing, and existing combine tests unchanged.
- [ ] 4.3 Say in Export that a rebuilt file holds corrected lengths, and leave the marks out of an invite's copy. Verify: a FIT round trip, a TCX of the laps, the original file unchanged, and an accept test.

## 5. The form and page

- [ ] 5.1 Offer the Lengths strip in Edit activity, sharing the Pool strip's pool choice. Verify: presenter tests for each `feed/length-editor` scenario on the form, no lengths, unreadable lengths, a combined activity and its member, and the save bar naming Lengths.
- [ ] 5.2 Put the sheet's draft, selection and actions in the contract. Verify: presenter tests for Cancel, Done, several chosen, a range, and numbering after a split.
- [ ] 5.3 Add lengths to the page's line on typed figures. Verify: text tests for a changed distance, strokes alone, a combined activity and a viewer without the lengths, and `SharedTextNamesTest`.

## 6. Compose

- [ ] 6.1 Draw the strip and the sheet, with a lazy list. Verify: UI tests for split, join and remove, choosing a range by keyboard, a screen reader's reading of a length and its actions, large text, and a 400-length swim.
- [ ] 6.2 Add samples and update the screenshot references: suggestions, none, corrected, unreadable, the sheet, several chosen, the page's line. Verify: look at every changed image in light, dark, large text and wide.

## 7. iOS

- [ ] 7.1 Draw both natively, with the list's edit mode and swipe to remove. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [ ] 7.2 Correct and restore a swim on a simulator, reading the accessibility tree. Verify: each length is one element with its actions, and Restore is a button.

## 8. Docs

- [ ] 8.1 Update "Activity form" in `.impeccable/design-full.md`, and `data-and-auth.md` with where recorded lengths are kept. Verify: `scripts/check-agent-sync.sh`.

## 9. Integration checks

- [ ] 9.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [ ] 9.2 On the local stack, as alice, import a pool swim with a missed turn, take the suggestion, change a stroke and the pool, trim it, export it, then restore it. Look as a stranger. Verify: table, picture, laps, charts and totals agree at each step, and the stranger sees the mark.
- [ ] 9.3 On the local stack, combine that swim with a second recording, then correct it. Verify: both change.
- [ ] 9.4 Compare the built form with option A in the mockup, on a phone and in a wide window. Verify: the finish review in the surface brief has no open finding.
- [ ] 9.5 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Before archiving, copy "Edit activity groups what it changes in three cards" from the main spec again and add Lengths to it. `shift-recording-time` and `complete-recorded-dives` change the same requirement.
- Archive the change with `openspec-archive-change` once it has merged.
