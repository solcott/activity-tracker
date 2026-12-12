# Tasks

## 1. Before starting

- [x] 1.1 Read the surface brief's "Cave round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`) and the sketches `.impeccable/mocks/decision/cave-dive-sites-details.html` and `cave-dive-sites-mark.html`. Merge `main` into the branch. Verify browse's map and search read `siteView.record` rather than indexed columns for what they draw. If they don't, stop and report before going further (design.md, "No AppView column or migration").

## 2. Lexicons

- [x] 2.1 Add `diveType` (open enum: `cave`, `cavern`) and `access` (`#siteAccess`: `fee`, `permit`, `operator` of at most 100 graphemes) to `feed.site` and `feed.defs`, following the `lexicon-change` skill. Verify `./gradlew lintLexicons` passes.
- [x] 2.2 Regenerate the `feed` namespace and add `DiveType.isOverhead`. Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest`, plus a serialization test for a cave site with access.
- [x] 2.3 Note both fields as public record fields in `.agents/rules/privacy-model.md`, and run the `lexicon-auditor` agent over `feed.site` and `feed.defs`. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. Importer

- [x] 3.1 Extract named diving `natural=spring`, `cave_entrance` and `sinkhole` elements, with the type rule (`scuba_diving:type`, cave entrance, `cave=yes`) and 100 m for cave and cavern nodes. Verify `ExtractSitesTest` covers each `sites/site-import` scenario: spring tagged for diving, dry cave, cave entrance without a type tag, open spring basin, cavern on a cave entrance, and the cave entrance's radius.
- [x] 3.2 Read `fee`, `access` and `operator` into the entry's access. Make `publish-sites` write `diveType` and `access`. Verify tests for the paid spring park, no access tags, and an over-long operator dropped, plus `PublishSitesTest`.
- [x] 3.3 Check the licence of Florida DEP's springs layer. If it's open, add its `segment-datasets` mapping (named springs marked for diving) and a test that a spring within 50 m of a live site isn't published. If not, record why in the folder's README. Update the `segment-import` skill with the new rules, the missed-cave note and the untyped-backfill follow-up. Verify `scripts/check-agent-sync.sh` passes.

## 4. Apps: shared texts, sign and marks

- [x] 4.1 Add the strings to `:ui-resources`: the two kickers, "Overhead environment", the cave and cavern lines, "Access", "Entry fee" and "Permit required". Build the kicker, row line and Access line in the site texts from `diveType` and `access`, the Access line only for `osm`/`agency` sources. Verify `SitePageTextsTest` and `SiteBrowseTextsTest` cover each `sites/site-records` scenario (kickers, unknown type, type on a summit, the three Access cases, the athlete's record).
- [x] 4.2 Add `PlaceSignWarning` to `PlaceSign`, set by `signOf` for overhead dive sites. Draw the band in `PlaceSignView`: the darker navy from `PlaceSignColors.Dive`, the triangle, and the title over the line, merged for screen readers. Verify `PlaceSignColorsTest` gives 7:1 for both lines on the band, and a UI test finds one merged node with the full phrase and no band on an untyped site.
- [x] 4.3 Add the line arrow vector to `:ui-resources`, traced from `cave-dive-sites-mark.html`'s final path. Add `BrowseMark.Site(overhead)`, and draw the arrow in `PlaceMark` and on browse's selection card. Verify `PlaceRowUiTest` and the `PlaceRowScreenshots` (ordinary, cave, cavern) pass.
- [x] 4.4 Draw the arrow at an overhead site's centre on the site page's map and the browse map. Add cave and cavern sample states to `:app-fixtures`. Verify the presenter tests, `ContentLoadingConformanceTest` and new screenshots of the cave site page at rest and at its lowest detent pass, then record them with `:androidApp:updateDebugScreenshotTestDefaultTestSuite`.

## 5. iOS

- [x] 5.1 Run `generateIosResources`. Draw the band in `PlaceSignView.swift`/`PlaceSignStyle`, the arrow in `PlaceRow.swift`'s mark and on the iOS maps, and the Access line on `SitePage`, all from the shared state. Export what Swift needs. Verify the simulator `xcodebuild`, the Swift stub check, `SiteTextTests`, and new snapshots for a cave site, a cavern site and a browse list pass.

## 6. Finish

- [x] 6.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's Cave round and the sketches, on Compose captures and iOS snapshots, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [x] 6.2 Add to DESIGN.md:
  - Place sign: the overhead band, a new rule that the warning stays in the sign;
  - Place row: the line arrow in the ring;
  - the sidecar.

  Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows the band.
- [x] 6.3 Run `./gradlew check`. Verify it passes.
- [x] 6.4 On the local stack (`scripts/dev.sh --seed alice`), extract and publish a small synthetic extract: a diving cave entrance, a cavern-tagged spring with fee and operator, a dry cave and an open spring basin. Check the cave page's band at every sheet height, the kicker, About's Access line, and the browse rows and map arrow, in the Android or desktop app and on iOS. Record the result here.
  - Dec 12, 2026, local stack: a synthetic Florida extract of four nodes went through `extract-sites` and `publish-sites` to `importer.test` on the local PDS, read back by this branch's AppView. Results: the diving cave entrance came out as `cave` (100 m); the cavern-tagged spring as `cavern` (100 m) with access fee, permit and "Test Grotto Dive Resort"; the dry cave was skipped; the open spring basin was an ordinary 150 m site. `getSite` served `diveType` and `access` for each, and all three were `active`. The in-app look (band at every sheet height, kicker, Access line, browse rows and map arrow) is checked in the Compose and iOS captures (`CaveSiteLowest`, `DiveSiteStrips_cave`/`_cavern`, `CavernAccess`, `CavePlaceRows`, `DiveSiteBrowseStates_caves`; iOS `diveSiteVariant` cave/cavern, `cavernAbout-iPad`, `diveSiteBrowseCaves`), not by hand: the hand check in a signed-in app wasn't run and is left for the user.

## Workflow follow-up

- Create dive site gains a type choice (cave, cavern), so athletes' sites carry the warning.
- Backfill the type onto cave and cavern sites already published from OSM tags.
