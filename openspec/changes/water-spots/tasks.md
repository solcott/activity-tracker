# Tasks

## 1. Before starting

- [ ] 1.1 Confirm `climbing-crags` is archived and merged, and merge `main` into the branch. Read the surface brief's "Water round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`) and the sketch `.impeccable/mocks/decision/water-spots-details.html`. Note the names crags shipped for the shared pieces this change reuses: DWELL, `siteCondition`, `site_reports`, the shared Conditions card and report sheet, `SiteReports`, `CragReportHolder`, the site closures mapping and the iOS `TrailReportsSection`. Verify `openspec validate water-spots --strict` still passes, now with `sites/crags` in the main specs.
- [ ] 1.2 Confirm on the OSM wiki the surfing break key and its values, and the swimming tags (`leisure=swimming_area`, `leisure=bathing_place`, `sport=swimming`) against a recent extract of one coastal and one lake region. Record the keys in design.md's Extraction section if they differ.

## 2. Lexicons

Follow the `lexicon-change` skill's layers.

- [ ] 2.1 Schema:
  - `feed.defs`: `siteKind` gains `surf` and `swim`; new `#siteWater` (`sports` of the open `waterSport`, at most 4; `break` of the open `surfBreak`; `water` of the open `waterBody`); `siteCondition` gains the size, surface, wind and hazard values; `officialTrailState` gains `advisory`; new `#spotConditions`; `siteVisitView` gains `inside`;
  - `feed.site` gains `water`, and `feed.siteReport` gains `waterTemp` (-20 to 400);
  - `siteView` gains `spotConditions`.

  Verify `./gradlew lintLexicons` passes.
- [ ] 2.2 Kotlin mirror: regenerate the `feed` namespace. Add `SiteKind.radiusOf` and `sportOf` for both kinds, and `SiteConditionGroup` (each tag's group, and which groups each kind keeps). Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest`, serialization tests for a surf spot with water details and a report with a water temperature, and `SiteConditionGroupTest`.
- [ ] 2.3 Note in `.agents/rules/privacy-model.md`: `water` as a public record field, the spot report's 24-hour window and temperature (public, and showing the author was there that day), `spotConditions` as totals of public reports, and `inside` at the visit's tier. Run the `lexicon-auditor` agent over the touched NSIDs. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. AppView

- [ ] 3.1 Flyway migration at the next free version after crags': `site_reports.water_temp` and `site_visits.inside_s`, both nullable integers. Verify `:server-appview:test`'s migration tests pass on H2.
- [ ] 3.2 `SiteKinds.SURF` (DWELL, 50–3000 m, 300 m, 200 m duplicates, the four board sports) and `SiteKinds.SWIM` (ENTRY, 25–500 m, 150 m, 100 m duplicates, swim without indoor sub-sports), both created by athletes. Make the DWELL branch store `inside_s`, and serve `siteVisitView.inside`. Verify matcher tests for each `sites/water-spots` visit scenario (the kite bay, the paddle past a break, a short session, the lake swim, a swim that starts elsewhere, a pool swim, a SUP at a swim spot) and the kind settings tests.
- [ ] 3.3 Reports: the per-kind tag filter (first known tag per single-choice group, hazards on both, nothing of a crag's on a spot or a spot's on a crag), `waterTemp` within range on spots only, and the 24-hour visit window for spots. Verify indexer tests for the two-sizes, size-at-a-swim-spot, out-of-range-temperature, "surfed this morning" and "yesterday morning" scenarios, and that crag acceptance is unchanged.
- [ ] 3.4 `spotConditions` in `getSite`: the 6-hour groups, the 3-day median temperature and hazards, the reporters line, photos and the last-report fallback, with blocks, mutes and labels filtered as for crags. `getSiteConditions` returns nothing for spots. Verify tests for the morning-reports, algae, muted-author and nothing-recent scenarios, and an imperial-independent stored value.
- [ ] 3.5 Site closures accept kinds `surf` and `swim`, and status values mapping to `advisory`. Verify the closure tests for the algae advisory and the stale layer, and that a crag's closed band is unchanged.
- [ ] 3.6 Update `.agents/rules/appview-segments.md` (or wherever crags recorded DWELL and reports) with the spot kinds, the report window and `advisory`. Verify `:server-appview:test` passes.

## 4. Importer

- [ ] 4.1 `OsmData.waterSpots()`: surf spots from `sport` values, swim spots from the swimming tags, the exclusions, two entries for a surf-and-swim beach (`-swim` id), break and water, and placement per kind. `publish-sites` writes `water`. Verify `ExtractSitesTest` covers each `sites/site-import` water scenario (mapped break, kite and windsurf beach, wave pool, lake swimming area, pool, surf-and-swim beach, lake from its area, kite node radius, swimming area outline), plus `PublishSitesTest`.
- [ ] 4.2 Update the `segment-import` skill: the water-spot rules, thin OSM coverage, and that beach advisory layers are mapped as site closures of kind `swim` or `surf`. Verify `scripts/check-agent-sync.sh` passes.

## 5. Client data

- [ ] 5.1 `SiteReports` posts a spot report with tags and `waterTemp` through the outbox, and reads `spotConditions` and `inside` into the client models. Creation writes `feed.site` of kind `surf` or `swim` with `water.sports` prefilled from the sport. Verify `:core-data:jvmTest` tests for both writes, and the source-activity rule for a public swim.

## 6. Apps (Compose)

- [ ] 6.1 Add the strings to `:ui-resources`, and the three glyphs (`ic_spot_wave`, `ic_spot_kite`, `ic_spot_swim`), drawn from the sketch's paths at the tile's and swatch's sizes. Build the kicker, row line, figures label, About line and visit title in the site texts. Verify `SitePageTextsTest` and `SiteBrowseTextsTest` cover each sign and row scenario (Ala Moana Bowls, the swim spot, no details, the kite beach, the search result).
- [ ] 6.2 `PlaceSignLook.Water` and `PlaceSignColors.Water`, the glyph tile, and the Advisory status. `BrowseMark.Water(glyph)` in `PlaceRow`. Verify `PlaceSignColorsTest` (7:1 and 4.5:1), `PlaceRowUiTest`, and the `PlaceRowScreenshots` with a water row.
- [ ] 6.3 The spot page: order, the Conditions card's `ConditionCells` body, hazards chips, the fallback and the band; About's Break or Water; Sessions or Swims. Verify presenter tests and a UI test reading the cells' merged nodes ("Size, Waist–chest, from 3"), and `ContentLoadingConformanceTest`.
- [ ] 6.4 The report sheet (`SpotReportFields` and `SpotReportHolder`): group chips, Hazards multi-select, the water stepper in the viewer's units, note, photos and the public notice. Post is enabled once one answer or photo is given. Verify presenter tests for the two-tap report and the imperial stepper, and a UI test.
- [ ] 6.5 The activity's Spot card with the row trailing the time inside, and Add spot: the prompt for the owner's spotless board session or swim, `CreateSiteScreen` with the kind, the median centre, privacy-zone and hidden-distance checks on start and end, and the `/new-spot` link. Verify `ActivityDetail*` presenter tests (owner, someone else, Map hidden), `CreateSitePresenterTest` (kite spot radius and sports, the break in front of home), and `LinkSample`.
- [ ] 6.6 Add the samples to `:app-fixtures` (`surfSpot`, `kiteSpot`, `swimSpot`, `swimAdvisory`, `spotNoReports`, `surfSession`, `surfNoSpot`, `createSpot`), with screenshots of the spot page at rest, the report sheet, the Spot card and the create form. Record them with `:androidApp:updateDebugScreenshotTestDefaultTestSuite`. Verify `:androidApp:testDebugScreenshotTestDefaultTestSuite` passes.

## 7. iOS

- [ ] 7.1 Run `generateIosResources`. Draw the sea-glass sign and tile in `PlaceSignView.swift`/`PlaceSignStyle` (asset colours), the swatch in `PlaceRow.swift`, the Conditions cells in `TrailReportsSection` with a `Grid`, the report sheet as a form sheet with capsule rows and a stepper, the activity's Spot card in `ActivityPageCards.swift`, and Add spot in `CreateSiteView`, all from the shared state. Export what Swift needs. Verify the simulator `xcodebuild`, the Swift stub check, `SiteTextTests`, and snapshots for the surf spot, the swim spot under an advisory, the report sheet and a place list with water rows.

## 8. Finish

- [ ] 8.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's Water round and the sketch, on Compose captures and iOS snapshots, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [ ] 8.2 Add to DESIGN.md:
  - Place sign: the sea-glass look and glyph tile;
  - Place row: the sea-glass swatch;
  - Place page: the Conditions strip's cells and the Spot card;
  - the Sign Colours Stay On Signs rule's list of colours;
  - the sidecar.

  Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows the water sign.
- [ ] 8.3 Run `./gradlew check`. Verify it passes.
- [ ] 8.4 On the local stack (`scripts/dev.sh --seed alice`), extract and publish a small synthetic extract: a reef break node, a kite beach way, a lake swimming area inside a `water=lake` polygon, a surf-and-swim beach and a wave pool. Import a synthetic surf GPX and an open-water swim for alice, post a report, and map a one-feature advisory layer served locally. Check the visits, the two beach entries, `spotConditions`, the advisory band and Add spot. Record the result here. Never publish to a real AppView or PDS.

## Workflow follow-up

- An athlete's spot pick on the activity, generalizing the crag pick, for sessions recorded without GPS.
- A spot browse layer and kind filter in site browse.
- Mapping state beach advisory programmes as site closures, region by region.
