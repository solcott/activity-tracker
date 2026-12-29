# Tasks

The app isn't in production, so everything ships together. Don't build this beside `manual-dive-details` or `manual-pool-swims`: all three edit `EntryEditor`, `FiguresChange` and the forms. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon and AppView

- [x] 1.1 Add `typedFigures` to `feed.activity` and `feed.activityDetails` and `recordedDistance` to `feed.activity`, with the `lexicon-change` skill. Verify: `lintLexicons`, `LexiconMirrorTest`, and that a record without them decodes as before.
- [x] 1.2 Split and join `typedFigures` by its figures' categories in `DetailCategory` and `ActivityLayout`, with `recordedDistance` as core. Verify: tests for one hidden category, two hidden tiers, a category widened and narrowed, an unknown token, and that no wider record ever names a hidden figure.
- [x] 1.3 Serve both from the AppView, cut to the lexicon's limits. Verify: AppView tests as the athlete, a follower and a stranger, with Heart rate at Only me, and for hostile values.
- [x] 1.4 Update the inventory in `privacy-model.md`. Verify: the `lexicon-auditor` agent reports no mismatch.

## 2. Rules and saving

- [x] 2.1 Write `FigureCorrections` in `core/model` (design decision 2). Verify: a test per row of its table, a recorded 0, one stray position, two legs, a dive, a combined activity, and a figure already marked as typed.
- [x] 2.2 Write the rescale of a record and its streams by a new distance, and Restore (design decision 4). Verify: tests that times and other channels don't change, laps add up to the total, best efforts follow, no distance stream works, and ten corrections then Restore end within the spec's tolerance.
- [x] 2.3 Lay a `FiguresChange` over a recording, setting and clearing the marks. Verify: tests for fill, change, clear, correct, correct again, restore by button and by typing the recorded value.
- [x] 2.4 Apply it in `ActivityMoves` as the move is sent, asking `FigureCorrections` again and saving streams with the record. Verify: fake-PDS tests for speed stored narrower than the activity, a track that arrived since, an unreadable details record, a move cut short and retried, and a title changed after it offline.
- [x] 2.5 Show a queued correction at once in the page, charts and week. Verify: repository tests that end the same before and after the outbox drains.

## 3. Trim, combine, import and export

- [x] 3.1 Keep the marks through a trim. Verify: `ActivityTrimmerTest` for both trim scenarios, a typed calorie figure, and a trim with no correction unchanged.
- [x] 3.2 Rebuild a combined activity when a member is corrected, and prefer recorded figures over added ones. Verify: tests for the three combined scenarios, a rebuild offline that saves nothing, and that existing combine tests pass unchanged.
- [x] 3.3 Compare duplicates by the recorded distance, and leave the marks out of an invite's copy. Verify: `ActivityMatcher` tests for a corrected and an added distance, and an accept test.
- [x] 3.4 Say in Export that a rebuilt file holds typed figures. Verify: export tests for FIT and TCX of a corrected run, and the original file unchanged.

## 4. The form and page

- [x] 4.1 Let `EntryEditor` offer some of its fields, with the recorded distance, Restore and the line on what stays. Verify: presenter tests for each `feed/figure-corrections` scenario on the form, both unit systems, and an unchanged figure keeping its stored value.
- [x] 4.2 Offer the strip on recordings in Edit activity, and each added figure's category under Who sees it. Verify: presenter tests for a GPS ride, a treadmill run, a pool swim, a full recording, an unread one, and the save bar naming Figures.
- [x] 4.3 Add the page's line on typed figures to `app/common/api`. Verify: text tests for edited, added, both, a combined activity, a viewer without the figure, and `SharedTextNamesTest`.

## 5. Compose

- [x] 5.1 Draw the strip's recorded value and Restore, and the page's line. Verify: UI tests for Restore by keyboard, a screen reader's reading of the distance, and large text.
- [x] 5.2 Add samples and update the screenshot references: gaps only, a corrected distance, unreadable, the page's line. Verify: look at every changed image in light, dark, large text and wide.

## 6. iOS

- [x] 6.1 Draw both natively, following `EntryFormRows`. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [x] 6.2 Correct and restore a treadmill run on a simulator, reading the accessibility tree. Verify: the distance is read with its recorded value, and Restore is a button.

## 7. Docs

- [x] 7.1 Update "Activity form" in `.impeccable/design-full.md`, and `data-and-auth.md` with how a correction is marked and undone. Verify: `scripts/check-agent-sync.sh`.

## 8. Integration checks

- [x] 8.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [x] 8.2 On the local stack, as alice, import a treadmill run without calories, correct its distance, and add calories at Only me. Look as a stranger on the page and in the API's answers, trim it, import the file again, then restore. Verify: the stranger sees the distance's mark and nothing about calories, and every total matches the charts.
- [x] 8.3 On the local stack, combine that run with a second recording, then correct the first. Verify: both change, and a recorded figure wins over an added one.
- [x] 8.4 Compare the built form with option A in the mockup, on a phone and in a wide window. Verify: the finish review in the surface brief has no open finding.
- [x] 8.5 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- If `manual-dive-details` was archived first, copy "Edit activity groups what it changes in three cards" from the main spec again before archiving, so its Dive strip isn't lost. If this one goes first, do the same there.
- Archive the change with `openspec-archive-change` once it has merged.
- Then plan `shift-recording-time`, `correct-pool-lengths` or `complete-recorded-dives`, which reuse decision 3.
