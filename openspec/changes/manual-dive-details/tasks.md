# Tasks

The app isn't in production, so everything ships together. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Rules and saving

- [ ] 1.1 Reword the descriptions of `dive`, `dive.tanks`, `dive.diveNumber` and `dive.rmv` (design decision 11) and regenerate the models. Verify: `lintLexicons` and `LexiconMirrorTest`, with no field changed.
- [ ] 1.2 Add psi, feet and cubic feet back to the record's units in `DiveConversions`, the named tanks with volumes checked against manufacturers' tables, and the RMV formula (design decisions 4 and 5). Verify: unit tests for the worked example (16.6 L/min), one incomplete tank, no average depth, 80 cubic feet at 3,000 psi, and each conversion there and back.
- [ ] 1.3 Add `DiveChange` to `FiguresChange` and lay it over a record: a part per figure and one for the tanks, gases from the tanks, `minTemperature` in place of `avgTemperature`, and RMV worked out again, kept or removed. Verify: unit tests for each, two edits merged, a duration-only edit, and a computer's RMV kept when nothing it comes from changed.
- [ ] 1.4 Put typed dive figures on `ActivityDraft.dive` beside the site. Verify: `ActivityDraftTest` for a full dive, an empty one, a site alone, and that Dive data isn't among the categories held.
- [ ] 1.5 Keep both when a dive's site and its figures change in one save or in separate offline ones. Verify: repository tests in either order, and with the connection cut between them.

## 2. The editor

- [ ] 2.1 Add the Dive strip's fields, events and texts to `app/common/api`: the closed line, labels and spoken labels, a reason per limit, tank rows, the air use line and the save bar's name. Verify: text tests in both unit systems and `SharedTextNamesTest`.
- [ ] 2.2 Add `DiveEditor` to `app/common/presenter`, with the tank sheet's draft, Done and Cancel. It outlives another page on top and process death as `EntryEditor` does. Verify: presenter tests for each `feed/dive-editor` scenario on limits, units, tanks, gas, size and air use.
- [ ] 2.3 Move the temperature into the strip for a dive, and leave out distance and elevation gain while empty (design decision 2). Verify: tests for a temperature typed before the sport, a sport changed and changed back, a distance kept, and an older dive's `avgTemperature`.
- [ ] 2.4 Offer the strip in Add and Edit activity (design decision 7). Verify: presenter tests for a dive, each apnea sport, a recorded dive, a typed dive whose sport was changed, an entry that couldn't be read, and the save bar's count when a figure is put back.

## 3. Compose

- [ ] 3.1 Draw the strip and the tank sheet with `AppSummaryStrip`, `EntryGrid`'s fields and `AppFormSheet`, after Dive site in both forms. Verify: UI tests for Tab order through the strip and sheet, a tank added and removed by keyboard, focus back on the tank's row after Done, and large text in one column.
- [ ] 3.2 Add samples: closed, open with two tanks, More open, a problem in a field, a tank with a stored size, Other mix, freediving and imperial. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [ ] 3.3 Update the screenshot references. Verify: look at every changed image in light, dark, large text and wide.

## 4. iOS

- [ ] 4.1 Build the strip and the native tank sheet, following `EntryFormRows` and `ActivityFormSets`, with swipe to remove. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [ ] 4.2 Add and then edit a dive on a simulator, reading the strip's and the sheet's accessibility trees. Verify: each figure is read with its unit in full, and each tank as one element.

## 5. Exports

- [ ] 5.1 Write a UDDF of a dive with no samples, and check it against the UDDF schema and by importing it into Subsurface. If Subsurface refuses it, stop and ask rather than add a depth line. Verify: `UddfWriterTest`, `UddfSchemaOrderTest`, a round trip through `UddfParser`, and the dive seen in Subsurface.
- [ ] 5.2 Write a FIT of the same dive. Verify: the FIT SDK integrity check, and a round trip with the summary, gases and tanks unchanged.
- [ ] 5.3 Offer both for a typed dive, and neither GPX nor TCX, and word the export's note for a file with no profile. Verify: `ActivityExporterTest`, the detail presenter's tests for a typed dive, one with only a site, and a typed run, and a data export holding a typed dive's FIT.

## 6. Docs

- [ ] 6.1 Update "Activity form" in `.impeccable/design-full.md`, `activity-files.md` (exports with no samples), `data-and-auth.md` (what a figures edit holds) and `privacy-model.md` (a typed summary is core). Verify: `scripts/check-agent-sync.sh`.

## 7. Integration checks

- [ ] 7.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [ ] 7.2 On the local stack, as alice, add yesterday's Followers dive in imperial with a site, depths and two tanks, then correct one tank and the duration. Look as a follower and as a stranger, on the page, the card and in the API's answers. Verify: the figures, the RMV and the units are right, the stranger is served nothing, and the named site's conditions and Regulars don't change.
- [ ] 7.3 Compare the built form with option A in the mockup, on a phone and in a wide window. Verify: the finish review in the surface brief has no open finding.
- [ ] 7.4 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has merged.
- Then plan `manual-pool-swims` (F4) with its design round.
