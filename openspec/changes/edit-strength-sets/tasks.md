# Tasks

The app isn't in production, so everything ships together: deploy the AppView first, then the clients. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon and the Sets category

- [x] 1.1 With the `lexicon-change` skill, make `start` and `elapsed` optional on `feed.activityStreams#set`, add `setsEdited` to `#streamData`, `setPreview`, `setCount` and `setVolume` to `feed.activityDetails`, and `sets` to `actor.activityDefaults#details`, and update the descriptions that call sets core. Verify: `./gradlew lintLexicons :core-lexicon:jvmTest`.
- [x] 1.2 Add `DetailCategory.SETS` with the `sets` channel, `setsEdited` and the three summary fields, wherever Ticks is listed (`all`, `Actor.kt`, `CORE_*`, `DetailStreams.kt`). Verify: `DetailCategoryTest` with a Public workout whose Sets are Followers splitting, merging and narrowing later, `setsEdited` never at a wider tier, and `DetailCategoryLexiconTest`.
- [x] 1.3 Merge parts with no samples without dropping the wider one (`overlaid`). Verify: a test merging a manual entry's Followers sets over a Public part with no samples.
- [x] 1.4 Narrow `CardPreviewData.withoutCore` to lengths, and carry sets and their summaries through visibility moves and repairs. Verify: `ActivityMoves` tests for an unsplit activity from before categories, sets narrower than the activity, and a move cut short.

## 2. Sets without times

- [x] 2.1 Carry sets with no start or time through the combiner, the trimmer and `StructureRows`. Verify: their tests, with typed, recorded and mixed sets.
- [x] 2.2 Refuse a trim only when a set has a start (`TrimRules`), and keep every typed set. Verify: `TrimRulesTest` and `ActivityTrimmerTest`.
- [x] 2.3 Write and read FIT sets with no start (`FitWriter`, `WorkoutStructure.set`). Verify: a round-trip test of typed sets, a hold and recorded sets with rests, and that a file with a timestamp and duration still gets its start.
- [x] 2.4 Drop the table's Time column when no set has one (`StructureTableTexts`). Verify: its tests, spoken rows included.
- [x] 2.5 Draw a hold among bodyweight sets as a short outlined block (`EffortPictures`). Verify: its tests.

## 3. AppView

- [x] 3.1 Serve sets and their summaries by the Sets tier, and bound sets with no start or time (`ActivityStreamsViews`, `PictureBounds`). Verify: tests for an admitted viewer, a viewer outside the tier, a block, an unset category, malformed sets and more than 500 sets.
- [x] 3.2 Serve streams that hold sets and no samples. Verify: a route test for a manual entry, before and after its sets are narrowed.

## 4. Saving

- [x] 4.1 Add `sets` to `MovePayload` and `setVisibility`, and have `ActivityPlaces.save` take changed streams, creating or deleting the record as needed. Verify: `ActivityMoves` tests for a manual entry's first set, a corrected recorded set, every set removed, and a narrower Sets.
- [x] 4.2 Lay queued set summaries over a later rewrite (`laidOver`), show the edit at once, and give the editor the last queued sets. Verify: tests for a title change behind a queued set edit, two offline edits, and a discarded one.
- [x] 4.3 Mark a combined activity's sets edited and keep them on a rebuild, moving starts with the activity's. Verify: tests for a member added earlier, a changed source, every set removed, and an unedited rebuild.

## 5. The editor's shared state

- [x] 5.1 Expose the exercise catalogue from `core/activityfile`, without weighted twins. Verify: a test that every entry maps back to its FIT number and every twin left out has its plain form.
- [x] 5.2 Add `SetsField` and its texts to `:app-common-api`, with strings. Verify: `SharedTextNamesTest` and text tests in metric and imperial units.
- [x] 5.3 Build the editor's logic in `:app-common-presenter`: grouping, add, copy, remove, change exercise, Reps or Time, limits, and exact weights when unchanged. Verify: unit tests for each `feed/set-editor` scenario, circuits and rests included.
- [x] 5.4 Add recent exercises from the athlete's own activities on the device. Verify: a test with several workouts, repeats and none.
- [x] 5.5 Wire it into Edit activity (`EditVisibility`'s offer, `EditPart.Sets`, the save) and Add activity (`ActivityDraft.streams`). Verify: presenter tests for both, for streams that fail to load, and for a sport changed after sets were typed.

## 6. Compose

- [x] 6.1 Record the chosen direction (design.md, One sheet per exercise) in the Edit activity surface brief with `impeccable surface-brief write`. Verify: it reads back.
- [x] 6.2 Add samples: no sets, three exercises, a circuit, a hold, recorded times with rests, a set missing its reps, search results and none, sets that couldn't load, and long names. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [x] 6.3 Draw the strip, the sheet (a dialog on wide windows) and the exercise list in `:app-common-ui`. Verify: UI tests for add, copy, remove, Cancel, Tab order and each field's spoken label.
- [x] 6.4 Add Sets to Activity defaults and Who sees it, with its name and help line. Verify: the settings and edit UI tests.
- [x] 6.5 Update the screenshot references. Verify: look at every changed image in light, dark, large text and wide.

## 7. iOS

- [x] 7.1 Draw the strip, the exercise list and the sheet natively in `EditActivityView` and `ManualActivityView`. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [x] 7.2 Check swipe to delete, the keyboard and VoiceOver on a simulator. Verify: each `feed/set-editor` iOS scenario seen working.

## 8. Docs

- [x] 8.1 Update `privacy-model.md` and the area rules that call sets core. Verify: `scripts/check-agent-sync.sh`.

## 9. Integration checks

- [x] 9.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [x] 9.2 On the local stack, type a session as alice, set Sets to Followers, and look as a follower and as a stranger, on the page, the card and in the API's answers. Verify: the stranger is served no set data anywhere.
- [x] 9.3 Have the user import an exported FIT file of typed sets into Garmin Connect. Verify: it is accepted; if not, reopen design decision 8. Garmin Connect refused sets with no times, so decision 8 changed; on 2026-12-27 it accepted a hand-entered workout and a recording with typed sets from the changed export. Its pages show every set in order, with the right reps, weights and holds.
- [x] 9.4 Run `atproto-guidelines-review` and `lexicon-auditor` over the diff. Verify: no open finding.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has merged.
