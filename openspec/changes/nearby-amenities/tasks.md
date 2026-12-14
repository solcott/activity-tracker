# Tasks

## 1. Before starting

- [x] 1.1 Merge `main` into the branch. Read the place pages' surface brief, "Amenities round" (`.impeccable/surfaces/activitytracker-app-segment-segmentui-kt-place-pages.md`), and the sketch `.impeccable/mocks/decision/nearby-amenities-details.html`. Note which changes landed since planning that touch `SiteUi.kt`, `SitePage.swift`, `PlaceRow`, `SegmentsMap`, `ActivityMap` or the Flyway numbering (water-spots, lap-tracks, climbing-route-ticks), and take the next free migration version. Verify `openspec validate nearby-amenities --strict` still passes.
- [x] 1.2 Check the tag table in design.md's "Extraction near what the region imported" against the OSM wiki and a recent extract of one mountain region and one coastal region (`osmium tags-filter` counts per rule). Record any tag that differs, and the region's count per kind, in design.md. Verify each kind has at least one hit in one of the two regions.

## 2. Lexicons

Follow the `lexicon-change` skill's layers.

- [x] 2.1 Schema: `feed.defs` gains the open `amenityKind` (the eleven kinds), the open `amenityWater`, `#amenityDetails` (hut type, seasonal, openingHours, fee, water, capacity, website, phone, with lengths) and `#amenityView` (key, kind, name, lat, lng, details, importedAt, along, off, away); `importer.defs` gains `#amenity`; new `importer.putAmenities` (dataset, revision, source, license, up to 500 amenities; returns `rejected`) and `importer.finishAmenities` (returns `removed`), with `InvalidRequest` and `NotImporter`; new `feed.getPlaceAmenities` (`subject` at-uri; `NotFound`) and `feed.searchAmenities` (box, `kinds`; returns `amenities` and `tooWide`). Verify `./gradlew lintLexicons` passes.
- [x] 2.2 Kotlin mirror: regenerate the `feed` and `importer` namespaces, and add `AmenityKind.known`. Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest` and serialization tests for a seasonal untreated water point and an unknown kind.
- [x] 2.3 Note in `.agents/rules/privacy-model.md` that amenities are public OSM reference data, outside every repo, with no author and nothing derived about athletes, served with their place's visibility. Run the `lexicon-auditor` agent over the six NSIDs. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. AppView

- [x] 3.1 Flyway migration: the `amenities` table (dataset, revision, osm_key, kind, name, lat_e7, lng_e7, cell, details, source, license, imported_at), unique on (dataset, osm_key, kind), indexed on cell and on (lat_e7, lng_e7). Verify the migration tests pass on H2.
- [x] 3.2 `AmenityStore`: `put` (importer only, the batch and string limits, unknown kinds and invalid positions rejected, upsert by key) and `finish` (drop the dataset's other revisions, clear the cache for its cells), routed in `Routes.kt` beside the boundary procedures. Verify tests for "Someone else loads amenities", "Unknown kind loaded", "Water point removed from OSM" and "Run not finished".
- [x] 3.3 `getPlaceAmenities` for paths and segments: cells of the line with a 300 m margin, the 150 m and end rules, `along` and `off` from `SegmentGeometry` in the line's direction, dedup by key and kind, at most 200, `NotFound` for a subject the caller can't see, an hour's cache per subject and revision. Verify tests for "Water partway along", "Viewpoint too far off", "Segment drawn the other way", a trailhead 250 m past the end, and "Deleted segment".
- [x] 3.4 `getPlaceAmenities` for sites: an amenity reach per `SiteKind` beside its radius (dive: diveCentre and slipway 20 km, parking 500 m; summit, pass, crag: the trail kinds 3 km), nearest first, at most 20. Verify tests for "Dive centres near a dive site" and "Toilets near a dive site".
- [x] 3.5 `searchAmenities`: kinds, the 0.05° limit with `tooWide`, at most 300. Verify tests for "Street-level box" and "Box too wide", and that a signed-out call works where `getPath` does.
- [x] 3.6 Update `.agents/rules/appview-segments.md` (or the rule that covers importer procedures) with the amenity table, its load procedures and the queries' rules, and `docs/runbooks/appview-backup-restore.md` with rerunning `stage-amenities` after a restore without the table. Verify `:server-appview:test` passes.

## 4. Importer

- [x] 4.1 `AmenityTags` in `OsmData.kt` (the rule table, the exclusions, and the details read from tags) and an amenity pass in `OsmReader` taking way and relation centroids. Verify `AmenityTagsTest` covers "Water point with quality", "Car park as an area", "Spring that isn't drinkable", "Bus shelter", "Private car park", "Wilderness hut" and "Scuba shop".
- [x] 4.2 `extract-amenities <region>`: read the region's `.ndjson`, `-paths.ndjson` and `-sites.ndjson`, index their lines by cell, keep amenities by the 500 m, parking and site-reach rules, write `<region>-amenities.ndjson`. Verify `ExtractAmenitiesTest` for "Water by a trail", "Town car park" and "Dive centre in town" on a synthetic PBF.
- [x] 4.3 `stage-amenities <region>`: batches of 500 to `putAmenities` under one revision, then `finishAmenities`, logging rejected keys. Add both steps to `scripts/segment-import.sh --all` after `extract-sites`. Verify `StageAmenitiesTest` against a mock AppView (batching, one revision, finish last, finish skipped after a failed batch).
- [x] 4.4 Update the `segment-import` skill: the amenity commands, the kinds and rules, that amenities are AppView reference data replaced per region, and that `whitewater-sections` extends the rule table. Verify `scripts/check-agent-sync.sh` passes.

## 5. Client data and state

- [x] 5.1 `:core-data-amenities` (depends on `:core-data-base` only, re-exported by `:core-data`) with `AmenityRepository.along(subject)` and `inBox(box, kinds)` mapped to `Amenity` in `:core-model`, skipping unknown kinds. Update `DomainLayersTest`. Verify `:core-data:jvmTest` tests against `MockEngine` for a path, a site, a too-wide box and an unknown kind, and `checkModuleBoundaries`.
- [x] 5.2 In `:app-common-api`: `AmenityList` and `AmenityRow` (glyph kind, title, muted line, `ValueParts`, detail lines, source line, point, directions link), `AmenityTexts` (kind words, Start, End, "mi in"/"km in", "off trail"/"off segment", "From OpenStreetMap, updated Dec 2026", the spoken phrase), the five-row fold, and the club event's directions builder moved here and reused by `ClubEventScreens`. Add the strings to `:ui-resources` and `SharedTextNamesTest`. Verify `AmenityTextsTest` for "Unnamed seasonal water", "Named viewpoint off the trail" and "Trailhead at the start" in miles and kilometres.
- [x] 5.3 Presenters: `PathPresenter` and `SegmentPresenter` load `along`, `SitePresenter` loads the site's amenities, each into its state with `Amenity(key)` in the page's selection (clearing a segment selection on the trail page, expanding the fold for a hidden row) and the map's marks; `MapBrowse` loads `inBox` under 0.05° with the screen's kinds and pins the amenity form of `BrowseSelection`. A failed or slow load leaves the card out. Verify presenter tests for "Trail with eight amenities", "Show all", "Selecting a mark", "Selecting a segment after an amenity", "Sheet still rests on the boards", "Crag with a trailhead", "Zoomed in near a trailhead", "Zoomed out" and "Amenities still loading or failed".

## 6. Apps (Compose)

- [x] 6.1 Glyphs in `:ui-resources` for the eleven kinds (Material symbols, a waterfall drawn for the set) and `BrowseMark.Amenity(kind)` in `PlaceRow` with the 26px neutral tile. Verify `PlaceRowUiTest` and a `PlaceRowScreenshots` row per kind, light and dark.
- [x] 6.2 `AmenityCard` in `:app-common-ui`: place rows, the open row's detail lines, source and outlined Directions, Show all, the credit foot, `lazyCardRow` in lazy lists. Put it in `PathUi` (after the description, before Trail details, updating `HEADER_ROWS` and `visibleKeys`), `SegmentUi` (after the profile) and `SiteUi` (before the strips, titled per kind). Verify UI tests reading a row's merged node as one phrase, Directions opening the link, and `ContentLoadingConformanceTest`.
- [x] 6.3 Map marks: `marks` on `SegmentsMap` and `ActivityMap` as a symbol layer (24px surface disc, ink glyph, small shadow, min zoom 14, the selected one always, collisions dropped but the selected), taps selecting, and the `PlacedMarks` fallback for previews; the enlarged segment map's card form; browse marks in `MapBrowseLayout` and the amenity form of its pinned card. Verify UI tests for selecting a mark, the browse card with no Open, and the enlarged map's card.
- [x] 6.4 Samples in `:app-fixtures` (`trailWithAmenities`, `trailAmenitySelected`, `segmentWithAmenities`, `diveSiteNearby`, `cragNearby`, `browseAmenityPinned`) with screenshots of each page at rest and with a row open, phone and expanded widths. Record them with `:androidApp:updateDebugScreenshotTestDefaultTestSuite`. Verify `:androidApp:testDebugScreenshotTestDefaultTestSuite` passes.

## 7. iOS

- [x] 7.1 Run `generateIosResources`; add the SF Symbols per kind to `AppIcon`. Draw `AmenitySection` in `iosApp/iosApp/Design` (system rows with the tile, the open row as a disclosure with its lines and Directions, Show all, the credit) in `PathPage`, `SegmentPage` and `SitePage`; amenity `Annotation`s in `SegmentsMapView` and `RouteMapView` shown under a 0.03° span (at most 60, the selected always) sharing the selection; the enlarged map's and browse's card forms in `SegmentMapView` and `MapBrowse.swift`. Export what Swift needs. Verify the simulator `xcodebuild`, the Swift stub check, and snapshots for the trail page with a row open, the segment page, the dive site's nearby card and a browse pin, light and dark.

## 8. Finish

- [x] 8.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's Amenities round and the sketch, on Compose captures and iOS snapshots, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [x] 8.2 Add to DESIGN.md: Place row's amenity tile; Place page's Along the way and Nearby cards, their order and the open row; Map browse's street-zoom marks and the amenity card form; the amenity disc beside the line arrow's mark; and the sidecar. Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` lists the amenity card.
- [x] 8.3 Run `./gradlew check`. Verify it passes.
- [x] 8.4 On the local stack (`scripts/dev.sh --seed alice`), build a small synthetic PBF holding one path with a trailhead, a car park at its start, two water points (one 40 m off, one 400 m off), a hut and a town car park; a segment on part of it drawn the other way; a dive site with a dive centre 9 km away and toilets 100 m away; and a crag with a trailhead. Run `extract`, `extract --paths`, `extract-sites`, `extract-amenities` and `stage-amenities` against the local AppView only, then run the stage again without one water point. Check the trail, segment, dive site and crag pages, the map marks and browse on desktop and the iOS simulator, and that the removed water point is gone. Record the result here. Never stage or publish to a real AppView or PDS.
  - Result (2026-12-14): the server and import side passes. Run on the local stack, with this branch's AppView on :8081 against a clone of the shared database (`appview_amenities`, migrated to V128, dropped afterwards; the shared `appview` database untouched at V118). The synthetic PBF has the parts above, minus the segment drawn the other way. `extract` gave 6 candidates and 1 path; `extract-sites` gave 1 dive site and 1 crag; `extract-amenities` kept 7 of 9. The toilets were dropped, since a dive site reaches only dive centres, slipways and parking, and so was the town car park 1.1 km off. `stage`, `publish --all`, `publish-paths`, `publish-sites` and `stage-amenities` ran as `importer.test`. `getPlaceAmenities` returns:
    - the trail: the trailhead and its car park at Start; the untreated seasonal water 40 m off at 849 m; the wilderness hut at 1,357 m. The water 400 m off is beyond the trail's reach.
    - the dive site: the dive centre 9.0 km away.
    - the crag: its trailhead 1.0 km away.
  
  `searchAmenities` over the trail's box returns all five near it. Staging again without the 40 m water point removed it ("1 from earlier runs removed"), and the trail no longer lists it. The published test records were deleted afterwards.
  - Client walk-through (second run, same day): a fresh clone, the same import, signed in as `alice.test`.
    - iOS simulator: the trail page lists the four rows Along the way, with one page credit and no card credit. A row opens in place with its details, source line and Directions. Tapping a disc on the map opens its row and rings the disc. The westbound segment reverses the order: hut 0.2 mi in, water 0.5 mi in, trailhead and car park at End. The dive site shows Dive centres nearby with Test Divers 5.6 mi away, and the crag shows Nearby with its trailhead 0.6 mi away, each with the card's credit. In map browse, the discs (including the water 400 m off) show at street zoom with their hairline ring. Tapping one pins its card, and zooming out hides them.
    - Desktop: the same trail page, row expansion and selected-disc ring. Map browse draws the trail and all four discs, and tapping the water 400 m off pins its card without a credit.
    - Seen in passing, not from this change: on iOS a List's pinned section header passes over a row while the sheet scrolls to a tapped disc's row. iOS map browse's area search didn't list the freshly imported (proposed) segments.
  The removed water point was already shown gone in the first run.

## Workflow follow-up

- `whitewater-sections`: add `putIn`, `egress` and `portage` to `amenityKind` and the rule table, shown as a section's access points.
- A trail-reports tag for a dry water source, shown on the water row.
- Amenities along a recorded route on the activity page.
