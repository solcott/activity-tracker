# Tasks

## 1. Before starting

- [x] 1.1 Read the surface brief's "Crag round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`), the sketch `.impeccable/mocks/decision/climbing-crags-details.html` and design.md. Merge `main` into the branch, and note the next free Flyway version (V119 or later). Confirm OSM's climbing keys for styles, routes, rock and each grade system against the wiki's climbing scheme, and correct design.md's list if any differs. Verify the brief and design agree.

## 2. Lexicons

- [x] 2.1 Following the `lexicon-change` skill:
  - add `crag` to `feed.defs#siteKind`;
  - add `#siteClimbing` (with `climbingStyle` and `gradeSystem` open enums) and `feed.site#climbing`;
  - add `#cragPick` and `crag` to `feed.activity` and `feed.activityDetails`;
  - add `feed.siteReport` with `siteCondition` (`dry`, `damp`, `wet`, `seeping`);
  - add `#cragConditions` and `#siteReportView`, and `siteView`'s `cragConditions`, `officialStatus`, `stewardship` and `landManager`;
  - add `reason` and `until` to `#officialStatus`, and `canReport` to `siteViewerState`;
  - add the queries `feed.getSiteReports` and `feed.getActivityCrags`;
  - let `club.trailUpdate#subjects` (and the stewardship application's) name crag sites.

  Verify `./gradlew lintLexicons` passes.
- [x] 2.2 Regenerate the generated namespaces, add `SiteKind` radius bounds for `crag` (20–1000 m, 75 m) and `sportOf(crag) = climb`, and add the pick to `DetailCategory.SUMMARY_FIELDS` under Map. Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest`, `DetailCategoryTest` (the pick splits and merges like the polyline), and serialization tests for a crag, a boulder field, a pick and a report.
- [x] 2.3 Add the new public fields, the report record and the pick's Map-tier rule to `.agents/rules/privacy-model.md`, then run the `lexicon-auditor` agent over every changed NSID. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. Importer

- [x] 3.1 Add `OsmData.crags()`: crags, climbing cliffs, boulder fields, lone boulders, areas as names only, routes skipped, and the placement and radius rules. Verify `ExtractSitesTest` covers every `sites/site-import` crag scenario: mapped crag, climbing cliff, a route, Horse Pens 40, Red River Gorge, lone boulder, crag node, and boulder field outline.
- [x] 3.2 Read styles, routes, grades (first system in design.md's order, over-long dropped), rock and area. Make `publish-sites` write `climbing`. Verify tests for the tagged crag, two grade systems, and an over-long grade, plus `PublishSitesTest` with a crag entry.
- [x] 3.3 Update the `segment-import` skill: the crag rules, the area-node caveat, why OpenBeta, Mountain Project and theCrag aren't read, and a per-region check. Add a crag-bearing region preset only if one is asked for. Verify `scripts/check-agent-sync.sh` passes.

## 4. AppView: kind, visits and picks

- [x] 4.1 Add `SiteKinds.CRAG` and `VisitRule.DWELL`: time inside each crag's radius over the track's cells, the 10-minute floor, the nearer-centre tie, and the short-track entry fallback. Verify matcher tests for every `sites/crags` visit scenario: approach under another crag, brief stop, short recording, gym session, bouldering admitted, and an athlete's crag ignored.
- [x] 4.2 Read the crag pick from the record or the Map tier's details record. Apply it with the live, sport, consent and 2 km checks, queue a `crag` job when only the pick changes, and give the visit the narrowest of the activity's and Map's tiers. Serve the crag in `activityView.site` (never `diveSite`). Verify tests for two crags in range, no GPS, a pick far from the track, Map narrower than the activity, Not at a crag, and a pick with matching off.
- [x] 4.3 Add `feed.getActivityCrags` (owner only): live crags within 2 km of the usable track with their distance and DWELL's choice. Verify route tests: the owner, another viewer refused, and no track (empty).

## 5. AppView: reports and closures

- [x] 5.1 Add the migration (the next free version): `site_reports`, keyed like `trail_reports`, and `site_closure_features`. Index `feed.siteReport` under the acceptance rules (active crag, a visit within 30 days at any tier, 5 per day, a known tag or a photo, none from spaces). Serve `cragConditions` and `canReport` on `getSite`, and `getSiteReports` with the block, mute and label filters. Verify tests for each report scenario: report written, report on a dive site, climbed there last week, last there in the spring, Seeping after rain, nothing recent, and a blocked author left out. Check `MigrationVersionsTest` too.
- [x] 5.2 Read `siteClosures` mappings and refuse a bad one at startup, as status mappings are refused. Poll them with geometry and back off as the status poller does. Apply the season and live states to imported crags whose centres they hold, then serve `siteView.officialStatus` with reason, until, since, checked and source, dropping it when stale. Verify tests for raptor season (in and out of season), a live closure layer, a feed gone quiet, a point feature's 100 m, and an athlete's site ignored.
- [x] 5.3 Extend stewardship and land-manager grants to the crags inside their areas or named in them, and apply `club.trailUpdate`s naming crags. Serve `stewardship` and `landManager` on `siteView` with the existing precedence. Verify tests for the climbing coalition closing a crag, a crag outside its area, and precedence against an official closure.
- [x] 5.4 Add the crag routes and query rules to `.agents/rules/appview.md`'s privacy inventory. Verify `:server-appview:test` passes.

## 6. Apps: texts, sign, rows and page

- [x] 6.1 Add the strings to `:ui-resources` (kicker parts, styles, Routes, Problems, Climbers, the tags, "No recent reports", the strip's lines, Climbs, the About lines, the band's reason line) and the `ic_carabiner` and `ic_boulder` vectors traced from the sketch. Build the kicker, area line, row line, strip lines and band lines in the site and form texts. Verify `SitePageTextsTest`, `SiteBrowseTextsTest` and `SharedTextNamesTest` cover the Left Flank, boulder field and no-grade cases.
- [x] 6.2 Add `PlaceSignLook.Crag` and `PlaceSignColors.Crag` with the cross-bedding detail, the grade tile (`PlaceSign.grades`), the `subtitle` line and Closed in the status slot. Add `BrowseMark.Crag(boulder)` to `PlaceRow`. Verify `PlaceSignColorsTest` (cream and muted on rust at least 4.5:1, ink near 8:1), `PlaceRowUiTest`, and new `PlaceRowScreenshots` (crag, boulder field).
- [x] 6.3 Move the trail Conditions card pieces (card, chips, `StatusBand`, thumbnails, report sheet) from `:feature-segment-ui` to `:app-common-ui`, parameterized by tags and labels. Verify the segment page's UI tests and screenshots are unchanged.
- [x] 6.4 Lay out the crag page in `SiteUi.kt`: the Conditions card as `mapSheetLead()` with the band(s) first, Top regular and Your visits, Names and About (Rock, Styles), and the visits as Climbs. Add the report flow and the steward's status sheet from the card. Add `SiteSamples` `crag`, `cragClosed`, `boulderField` and `cragNoConditions`. Verify presenter tests (report offered or not, sheet posting), `ContentLoadingConformanceTest`, and new site page screenshots at rest and closed, light and dark, recorded with `:androidApp:updateDebugScreenshotTestDefaultTestSuite`.
- [x] 6.5 Add the Crag card to the activity page above Summits and passes. Verify `ActivityDetailUiTest` and screenshots for a climb with a crag and one with Map hidden.
- [x] 6.6 Add `ActivityFormCragStrip` and place it in Edit activity's About card for crag sports. It loads `getActivityCrags`, searches through `searchSites` (kind `crag`), and saves the pick under the Map tier through `ActivityRepository`, naming the change. Verify `EditActivityPresenterTest` (opening the strip, choosing, None, search with no track, double save written once), a UI test that a run has no strip, and the `cragPicker` screenshot.

## 7. iOS

- [x] 7.1 Run `generateIosResources`. Then draw:
  - the crag look in `PlaceSignStyle`, `PlaceSignView.swift` and `PlaceRow.swift`;
  - the shared Conditions card and band, moved beside the trail page's;
  - the crag page on `SitePage`, and the Crag card on `ActivityPage`;
  - the Crag strip in `ActivityForm.swift` and `EditActivityView`, a disclosure row with an inline picker.

  Export what Swift needs. Verify the simulator `xcodebuild`, the Swift stub check, the Swift tests, and new snapshots (crag, closed crag, boulder field, crag rows, crag picker), light and dark.

## 8. Finish

- [x] 8.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's Crag round and the sketch, on Compose captures and iOS snapshots, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [x] 8.2 Add to DESIGN.md:
  - Place sign: the sandstone look with its grade tile and area line;
  - Place row: the sandstone swatch;
  - Place page: the crag's Conditions card under the One Authority Rule;
  - Activity form: the Crag strip;
  - the sidecar.

  Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows the crag sign.
- [x] 8.3 Run `./gradlew check`. Verify it passes.
- [x] 8.4 On the local stack (`scripts/dev.sh --seed alice`), extract and publish a small synthetic extract: a crag way, a boulder field with boulders, an area holding two crags, and a route node. Then:
  - log a climb with a track at one crag and one with no GPS and a pick;
  - post a report;
  - mount a seasonal closure mapping.

  Check the page, the rows, the Crag strip and the band in a Compose app and on iOS, and record the result here.

  Result (Dec 13, 2026). The branch's AppView ran on :8081 against a clone of the local database (`appview_crags`), dropped afterwards; the shared AppView was restored exactly and its database never saw V120.
  - Extract: `extract-sites` made 3 crags from the synthetic OSM file: Shady Test Buttress (node, trad, 12 routes, 5.6–5.10c, granite), Sunset Test Wall (way, sport, 2 routes from route nodes, 5.8–5.11a, sandstone), both in the area Crags Test Canyon, and Test Boulder Garden (way, boulder, 3 problems, V0–V6, no site per boulder). `publish-sites` published all three, and name search finds them.
  - Closure: a `siteClosures` mapping pointed at a local https stand-in for an ArcGIS layer (raptor nesting, Dec 1 to Mar 15, America/Denver). The poller read it, and Shady's `officialStatus` is closed until March 15, 2027; Sunset has none.
  - Climbs: a tracked climb at Sunset got its visit from dwell time. A manual climb (no GPS) picked Shady in Edit activity's Crag strip, and its record carries `crag.site`. Manual entry has no Crag strip, by design.
  - Report: Dry plus a note posted on Sunset; its card read Dry, "1 climber · latest today", with the note.
  - Desktop (Compose) and iOS: each climb's Crag card (name, style, area, grade range, routes). Sunset's sign with figures, conditions, Top regular and Your place. Shady's Closed badge and the band "Closed by Test Open Space · Raptor nesting · Until March 15, 2027". The Crag strip's search and pick, with "1 change Crag". All as designed.
  - Found and fixed: a picked crag with no track was served but left out of the crag's Visits and Climbers and its Regulars (an inner join on segment tracks); the report sheet's notice said photos stay "on the trail", and its photo hint said alt text "carries over from the ride", for a crag.
  - Left on the local PDS: the three importer.test crags, alice's two climbs and her report.

## Workflow follow-up

- Revisit OpenBeta if it republishes bulk data with clean provenance.
- A crag layer or kind filter in site browse.
