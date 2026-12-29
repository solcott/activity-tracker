# Tasks

Start after `correct-recordings` has merged. Don't build this beside `manual-dive-details`, `manual-pool-swims`, `correct-pool-lengths` or `complete-recorded-dives`: all edit `EntryEditor` and the forms. The app isn't in production, so everything ships together. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon

- [ ] 1.1 Add `recordedStart` to `feed.activity` and `feed.activityDetails` with the `lexicon-change` skill. Verify: `lintLexicons`, `LexiconMirrorTest`, and that a record without it decodes as before.
- [ ] 1.2 Put it in the Start time category in `DetailCategory` and `ActivityLayout`. Verify: tests for a hidden start, one hidden and shown again, and that no wider record holds the field.

## 2. Moving and saving

- [ ] 2.1 Write the time rules in `core/model`: shift, kept seconds, limits, both zone answers, and the offset on a new date. Verify: a test per `feed/time-correction` scenario, a daylight saving change each way, no stored offset, and a recorded start in the future.
- [ ] 2.2 Carry the shift and offset in `FiguresChange` and apply them in `ActivityMoves` (design decision 5). Verify: fake-PDS tests for a move sent twice, a trim made meanwhile, Restore by button and by picking, a hidden start, and a title changed after it offline.
- [ ] 2.3 Read every full track on the activity's clock from one place (design decision 6). Verify: a test each for export, trim, combine, combine suggestions, route re-trim and the shared record, with a moved activity.
- [ ] 2.4 Show a queued move at once in the page, profile and week. Verify: repository tests that end the same before and after the outbox drains.

## 3. Trim, combine, import and export

- [ ] 3.1 Move the recorded start with a trim. Verify: `ActivityTrimmerTest` for a trimmed start, a trimmed end, and a second trim.
- [ ] 3.2 Rebuild a combined activity when a member moves, and mark it. Verify: tests for clocks lined up, a member that no longer overlaps, sets edited on the combined activity, a zone corrected alone, and a rebuild offline that saves nothing.
- [ ] 3.3 Compare an import with the recorded start for exact copies only, in the log search and on the device. Verify: `ActivityMatcher` tests for the first three `feed/import-duplicates` scenarios, and a batch with a file dated 2000.
- [ ] 3.4 Leave the mark out of an invite's copy, and say in Export that a rebuilt file holds the corrected time. Verify: an accept test, and export tests for GPX, FIT, TCX and UDDF with the original file unchanged.

## 4. AppView

- [ ] 4.1 Index and serve `recordedStart` at the Start time tier, checking its limits. Verify: AppView tests as the athlete, a follower and a stranger with a hidden start, and for hostile values.
- [ ] 4.2 Match an activity again when its UTC offset changes. Verify: tests that effort dates, period boards, Mayors and personal marks follow a moved start and a zone corrected alone, and that board rows match a rebuild.
- [ ] 4.3 Check that group pairs, club event links, goals, club stats and feed place follow a moved start. Verify: a test each, moved there and restored.
- [ ] 4.4 Leave moved recordings out of race finishes and tell the athlete. Verify: `RaceViews` tests for moved in, moved out, a zone alone, a hidden start, a combined activity with a moved member, a restore, and another racer's answer holding nothing about it.
- [ ] 4.5 Return the caller's own activities by recorded start in `getAuthorActivitiesByStart`. Verify: tests as the athlete, a follower and signed out.
- [ ] 4.6 Pair shared activities at either start. Verify: `FormyIndex` tests for a move, a restore and a deletion.
- [ ] 4.7 Update the inventory in `privacy-model.md`. Verify: the `lexicon-auditor` agent reports no mismatch.

## 5. The form and page

- [ ] 5.1 Move the zone options and search from `feature/record` to `app/common`. Verify: import's tests and screenshots pass unchanged.
- [ ] 5.2 Offer When on recordings, with the recorded time, Restore, the amount and the zone question. Verify: presenter tests for each scenario on the form, a dive, a combined activity without the strip, a 24-hour clock, and the save bar naming When.
- [ ] 5.3 Add the time to the page's line on edits. Verify: text tests for a moved start, a zone alone, a combined activity, time and distance both edited, and a viewer without the start time.

## 6. Compose

- [ ] 6.1 Draw the strip's new parts and the race board's notice. Verify: UI tests for Restore, the swap and the zone question by keyboard, a screen reader's reading of the start, and large text.
- [ ] 6.2 Add samples and update the screenshot references: unchanged, moved, by an amount, the zone question, a refused time, the page's line, the notice. Verify: look at every changed image in light, dark, large text and wide.

## 7. iOS

- [ ] 7.1 Draw the same natively, with the system's pickers and a searchable zone list. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [ ] 7.2 Move and restore a ride on a simulator, reading the accessibility tree. Verify: the start is read with its recorded value, and Restore is a button.

## 8. Docs

- [ ] 8.1 Update "Activity form" in `.impeccable/design-full.md`, and `data-and-auth.md` with the recorded start and the track's clock. Verify: `scripts/check-agent-sync.sh`.

## 9. Integration checks

- [ ] 9.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [ ] 9.2 On the local stack, as alice, import a ride with a track dated January 1, 2000 and move it to this week. Trim it, export it, import the file again, then restore it. Look as a stranger with Start time shown and hidden. Verify: map and charts line up throughout, the file is an exact copy, and the hidden start shows no mark.
- [ ] 9.3 On the local stack, move a ride over a race's course into its window. Verify: it isn't in the results, only its athlete is told why, and the segments' monthly boards count it.
- [ ] 9.4 On the local stack, combine two recordings 3 minutes apart, then line them up. Verify: the charts match and the combined activity says its time was edited.
- [ ] 9.5 Compare the built form with option A in the mockup, on a phone and in a wide window. Verify: the finish review in the surface brief has no open finding.
- [ ] 9.6 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Before archiving, copy "Edit activity groups what it changes in three cards" from the main spec again and reapply this change's two edits, so what earlier changes added to it isn't lost.
- Archive the change with `openspec-archive-change` once it has merged.
