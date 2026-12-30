# Tasks

The app isn't in production, so everything ships together. Don't build this beside `manual-dive-details`: both edit `EntryEditor`, `FiguresChange` and the two forms. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Rules and saving

- [x] 1.1 Reword the description of `lengthCount` for a typed number and regenerate the models. Verify: `lintLexicons` and `LexiconMirrorTest`, with no field changed.
- [x] 1.2 Keep a record's own `lengthCount` in `CardPreviewData` when the streams hold no lengths (design decision 2). First write tests that lose it on a save and on a visibility change. Verify: those pass, and the tests for recorded swims pass unchanged, a trim and a swim with narrower lengths included.
- [x] 1.3 Add the count to `ActivityDraft` beside the pool length. Verify: `ActivityDraftTest` for both, each alone and neither, and that no detail category is added.
- [x] 1.4 Add the pool length and count to `FiguresChange` and lay them over a record, dropping `lengthTimes` and `lengthRests`. Verify: unit tests for each set and cleared, two edits merged, the speed following, and an invite's copy.

## 2. The editor

- [x] 2.1 Add the Pool strip's fields, events and texts to `app/common/api`: the closed line, the sum in yards and meters, where a suggestion came from, a reason per limit, spoken labels and the save bar's name. Verify: text tests in both unit systems and `SharedTextNamesTest`.
- [x] 2.2 Work the distance out from the lengths in `EntryEditor`, locked while there are any and given back when they are cleared. Verify: presenter tests for each `record/manual-entry` scenario on distance, limits and reading back, over 25 yd counts from 1 to 400.
- [x] 2.3 Suggest the pool (design decision 3): the venue's pool length on `VenueOption`, and the athlete's swims from the device. Verify: tests for the order of the three, a venue picked before and after lengths, a private venue pick of the athlete's own, no swims, and nothing stored while unused.
- [x] 2.4 Offer the strip in Add and Edit activity (design decision 4). Verify: presenter tests for Swim, Pool Swim, open water, a recorded swim, a typed swim whose sport was changed, an entry that couldn't be read, and the save bar naming Pool alone.

## 3. The page

- [x] 3.1 Show the number of lengths beside the pool length, on Android, desktop, web and iOS. Verify: `ActivityPageTest` for a typed swim, an imported one, one with no count, and that a typed one has no table or picture.

## 4. Compose

- [x] 4.1 Draw the strip after Venue in both forms, and the locked Distance. Verify: UI tests for Tab order past the locked field, the pool picked by keyboard, a screen reader's reading of the locked distance, and large text.
- [x] 4.2 Add samples: closed, lengths in yards and in meters, Other, a suggestion, no pool chosen and imperial. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [x] 4.3 Update the screenshot references. Verify: look at every changed image in light, dark, large text and wide.

## 5. iOS

- [x] 5.1 Build the strip natively, following `EntryFormRows`. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [x] 5.2 Add and then edit a swim on a simulator, reading the strip's accessibility tree. Verify: the pool's unit is read in full, and the locked distance says where it comes from.

## 6. Docs

- [x] 6.1 Update "Activity form" in `.impeccable/design-full.md` and `data-and-auth.md` (what a figures edit holds, and who decides `lengthCount`). Verify: `scripts/check-agent-sync.sh`.

## 7. Integration checks

- [x] 7.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [x] 7.2 On the local stack, as alice, add yesterday's Public swim of 64 × 25 yd at a venue with Map at Only me, change it to Followers, then correct the pool. Look as a follower and as a stranger, on the page and in the API's answers. Verify: the count survives both edits, the distance and week follow, and nobody else is served the venue.
- [x] 7.3 Share a typed pool swim to for-my.space. Verify: its record holds the pool length and the distance.
- [x] 7.4 Compare the built form with option A in the mockup, on a phone and in a wide window. Verify: the finish review in the surface brief has no open finding.
- [x] 7.5 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has merged.
- Then plan `correct-recordings` (F5) with its design round.
