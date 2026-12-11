# Tasks

## 1. Before starting

- [x] 1.1 Read the surface brief (`impeccable surface-brief read feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/SiteUi.kt`) and the sketch `.impeccable/mocks/decision/peaks-and-passes-signs.html` (direction C); merge `main` into the branch and note in this file the next free migration version across `main` and open branches; verify the note names it (2026-12-11: synced to `40d2c3c2`; `main` ends at `V116`, the club-goals change claims **V117**, so this change takes **V118**)

## 2. Lexicons

- [x] 2.1 Add `summit` and `pass` to `feed.defs#siteKind`, the optional `elevation` (integer metres, -500 to 9000) to `feed.site`, `#siteReach` and `activityView.sitesReached` (at most 50), `siteView.visitCounts` and `siteViewerState.visits`, following the `lexicon-change` skill; verify `./gradlew lintLexicons` passes
- [x] 2.2 Regenerate the `feed` namespace and add the helpers its views need (the kinds' shared radius bounds in `SiteKind.radiusOf`: 10-100 m, 30 by default); verify `:core-lexicon:jvmTest` (`LexiconMirrorTest`, a serialization test for a summit with elevation) passes
- [x] 2.3 Run the `lexicon-auditor` agent over the changed NSIDs and fix what it reports (2026-12-11: no mismatches; `sitesOf` now serves a visit to a kind this build doesn't know as neither `site` nor `sitesReached`, and the cap's doc says the first reached are kept; its note that `siteView` has no `elevation` needs nothing, since the page reads the record's `elevation`)

## 3. AppView: kinds, migration and matching

- [x] 3.1 Add the `summit` and `pass` kind settings (100 m and 50 m duplicates, the matcher's athlete count, 180 days, the admitted sports and excluded sub-sports from `sites/summits`, `VisitRule.APPROACH`, no athlete creation); verify tests for an importer summit indexed active, an athlete summit indexed proposed, a 300 m pass dropped and `checkSite` refusing an athlete's summit pass
- [x] 3.2 Write the migration that re-keys `site_visits` to `(activity_uri, site_uri)`, adds `reached_s` and `sites.elevation_m`; index `elevation` for summits and passes only; verify it applies on H2 in `:server-appview:test` and on the local stack's database, and that the dive-site tests still pass (H2 and every AppView test pass; V118 applied to the local stack's shared database on Dec 11, 2026, beside main's V116, with Goals' V117 to apply out of order)
- [x] 3.3 Implement the approach rule in the matcher's `track` job (sites in the track's cells, point-to-segment distance per piece, the first time within the radius, interpolated offset in seconds, one visit per site) beside the unchanged entry rule, all through `dropSegmentUseOf*` for teardown; verify tests for each `sites/summits` matching scenario (between two samples, out and back, ridge traverse, near miss, virtual ride, privacy-zone trim) pass
- [x] 3.4 Serve `activityView.sitesReached` in `hydrate` (visible visits only, in order reached, with elevation), `siteView.visitCounts` under the Regulars predicate for active sites, and `siteViewerState.visits` for the signed-in viewer; verify end-to-end tests for Map hidden, a signed-out count leaving out Only me visits, a hidden athlete not counted, and the viewer's log with and without visits pass
- [x] 3.5 Update `.agents/rules/privacy-model.md`, `appview.md` and `appview-segments.md` for the new kinds, the approach rule and the new served fields (all at the visit's narrowest tier, counts only under the Regulars rule); verify `scripts/check-agent-sync.sh` passes

## 4. Importer

- [x] 4.1 Extract named `natural=peak`/`volcano` nodes as summits and named `mountain_pass=yes` nodes and `natural=saddle` nodes on a `highway` way as passes, 30 m radius, with `ele` parsed as plain metres; verify `ExtractSitesTest` cases for each `sites/site-import` scenario (unnamed peak, saddle off every path, decimal and feet `ele`) pass
- [x] 4.2 Add the GNIS Domestic Names reader (`extract-sites --gnis`): class Summit, ids `gnis-<feature id>`, `agency`/`CC0-1.0` with the USGS attribution, dropped within 100 m of an OSM summit; add the file to the US region presets; verify tests for a peak OSM lacks, one it has, and a stable id across files pass
- [x] 4.3 Make `publish-sites` write `elevation`, and update the `segment-import` skill for summits, passes and GNIS; verify `PublishSitesTest` and `scripts/check-agent-sync.sh` pass (GNIS columns per USGS's GNIS_file_format.pdf; today's Domestic Names file has no elevation, so GNIS summits carry none)

## 5. Apps: data and the site page

- [x] 5.1 Carry `sitesReached`, `visitCounts` and the viewer's visits through `:core-data-sites` and the activity repository into `:core-model`; verify repository tests with `MockEngine` pass (the repositories hand the lexicon views through whole, so the new fields reach the presenters with no mapping; their tests pass)
- [x] 5.2 Add `PlaceSignLook.Summit` with `PlaceSign.elevation` and its glyph, `PlaceSignColors.Summit` (granite, white, muted) with the contour rings and the elevation tile in `PlaceSignView`, and `signLookOf`/`kickerOf` for both kinds; verify `PlaceSignColorsTest` (name 7:1, kicker 4.5:1 on granite) and a sign UI test pass
- [x] 5.3 Build the summit page's state: sign figures (Visits, This year, Athletes, left out when zero or unknown), Your summits as `mapSheetLead()` when the viewer has visits, the leader cards, Regulars and visits, no Conditions or photos; add the summit and pass sample states to `:app-fixtures`; verify presenter tests and `ContentLoadingConformanceTest` pass
- [x] 5.4 Add the activity page's Summits and passes card after the segments section (`PlaceRow` with the granite swatch and glyph, "Summit · 1h 52m in", elevation trailing), opening the site; verify a UI test for order, absence and tapping passes, and record the new screenshots with `:androidApp:updateDebugScreenshotTestDefaultTestSuite`

## 6. iOS

- [x] 6.1 Draw the granite sign with its elevation tile in `PlaceSignStyle` and `PlaceSignView.swift`, Your summits on `SitePage`, and the Summits and passes card on `ActivityPage`, from the shared state; export what Swift needs and run `generateIosResources` if strings moved; verify the simulator `xcodebuild`, the Swift tests and new snapshots for a summit, a pass without elevation and the activity card pass

## 7. Finish

- [x] 7.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the surface brief and the sketch, on Compose captures and iOS snapshots in light and dark; apply its material fixes and record the verdict in the brief; verify the brief has a Finish review section
- [x] 7.2 Add the granite summit sign to DESIGN.md's Place sign section and semantic palettes (and its sidecar), and move the change's row in `.impeccable/redesign-status.md` to done; verify `impeccable context` shows the new look
- [x] 7.3 Run `./gradlew check`; verify it passes
- [x] 7.4 On the local stack (`scripts/dev.sh --seed alice`): extract and publish a small region's summits and passes, seed a hike for alice that reaches a pass and a summit with matching on, and check the activity's card, the summit page's sign, Your summits and Regulars in the Android or desktop app and on iOS; record the result here (Dec 11, 2026, with a synthetic extract instead of a Geofabrik download: `extract-sites` wrote a named peak and a `mountain_pass=yes` node and skipped an unnamed peak, `publish-sites` published both, active; alice's seeded hike (`seed-effort.sh --sport hike --speed 1.2`) reached Dev Pass at 741 s and Dev Summit at 1,511 s; `getActivity` served `sitesReached` in that order with the summit's elevation, and `getSite` signed out served the counts (1, 1, 1) and no viewer visits; on iOS signed in as alice, the activity's Summits and passes card read "12 min in" and "25 min in" with 13,527 ft, and the summit page showed the granite sign with its tile, the figures, Your summits (1, Dec 2026, Dec 11, first this year Dec 11), Top regular and Your place)

## Workflow follow-up

- After deploying the AppView, queue every usable track's `track` job from the admin site's Queues page so past activities gain visits, then import regions in turn (design.md's Migration Plan).
- A map browse layer for summits and passes is a later change.
