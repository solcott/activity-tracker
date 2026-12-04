# Tasks

The direction contract is in `.impeccable/surfaces/itytracker-app-segment-segmentbrowseui-kt-716b9a6c.md`. The sketches are `.impeccable/mocks/decision/leads.html` and `leads-wide.html` (working material, not committed). iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 and an iPad with iOS 26.0. Eight Android club page references and the iOS club snapshots already fail on main for unrelated club work; leave them alone and don't count them as this change's.

## 1. Shared rules

- [x] 1.1 Add `BrowseSelection` (`mark`, `name`, `line`, `figures`, `openLabel`) and `BrowseMark` (a rating or a site ring) to `:app-common-api` (`app.browse`), and `MapBrowseTexts.heading(listShows, count)` ("In this area · 12", "Results"). Verify: unit tests in `MapBrowseTextsTest`.
- [x] 1.2 Add `SegmentBrowseTexts.selection(row, metersAway, units)` (Trail, Road or segment group line with the one-way wording, Length, Segments and Away, Away left out without a distance, the Open label), `SegmentBrowseTexts.line(row, units)` (the details without the distance) and `awayParts(metersAway, units)` (value and unit apart). Add `SegmentBrowseState.selection`, `sportChipLabel`, `secondChipLabel` and `secondChipNarrows`. Verify: `SegmentBrowseTextsTest` cases for Ridge Trail, Pine St (road), Rush (downhill only), a segment group, and a name result with no Away; a state test for each chip label at its first choice and after a choice.
- [x] 1.3 Add `DiveSiteBrowseTexts.selection(site, metersAway, units)`, `line` and `awayParts`, and `DiveSiteBrowseState.selection`. Verify: `DiveSiteBrowseTextsTest`.
- [x] 1.4 Add `SegmentMapContent.figures` (the first three of `SegmentPageTexts.figures(segment, null, units)`, or the view to make them from) and `SegmentMapState.figures(units)`, and `RouteMapContent.figures` from the activity's card figures (`ActivityCardContent.stats`) and `RouteMapState.figures(units)`, each list getter returning a copy for Swift. Add `StarredSegmentsTexts.line(segment)` ("Ride, Run · Active") and `lengthParts`. Verify: unit tests for each, including a segment with no elevation and an activity whose figures the viewer may not see.
- [x] 1.5 Add each new string (headings, Open labels, figure labels, Clear selection, Sport / Surface / Snow chip names and their spoken form) to `strings.xml`, and each new name to `SharedTextNamesTest` or the feature's text-names test. Verify: `./gradlew :app-common-ui:jvmTest :feature-segment-ui:jvmTest :feature-divesite-ui:jvmTest`.

## 2. Presenters and fixtures

- [x] 2.1 `SegmentMapPresenter` and `RouteMapPresenter`: fill the new figures from the views they already load. Verify: presenter tests that a loaded segment and a loaded ride carry their figures.
- [x] 2.2 Fixtures (`:app-fixtures`):
  - `SegmentBrowseSamples`: an area with a selected trail, a selected segment group, a selected name result, and Sport and Surface chosen;
  - `DiveSiteBrowseSamples`: a selected site;
  - `SegmentMapSamples`: figures with a credit, and an athlete's segment with figures and no credit;
  - `RouteMapSamples`: figures, and none for a viewer who may not see them;
  - `StarredSegmentsSamples`: the swatch and length on each row, and a gone segment.

  Verify: `./gradlew :app-fixtures:jvmTest` and `./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest"`.

## 3. Compose

- [x] 3.1 Add `PlaceRow` to `:app-common-ui`: a leading `RatingSwatch` or site ring, the name, the muted line, an optional trailing value over unit and an optional trailing control, filling its card (Card rows), selected and hovered through `SelectableRow`. Verify: a UI test that the row reads name, line and distance, and a `ComponentPreview` screenshot.
- [x] 3.2 Add `BrowseSelectionCard` to `:app-common-ui`: an `AppCard` with the mark, the name, a "Clear selection" `AppIconButton`, the line, `AppStat`s in thirds and one filled `AppButton`, entering and leaving with `StripMotion`. Verify: a UI test that Open and Clear send their events, and a `ComponentPreview` screenshot.
- [x] 3.3 `MapBrowseLayout` and `MapBrowseLists`: the map at `MAP_FRACTION` of the height on a phone, a heading slot with trailing chips that wrap, a selection slot outside the scrolling rows, `LIST_PANE_WIDTH` 400dp, and no legend over the map. Verify: the browse UI tests below.
- [x] 3.4 Redraw `SegmentBrowseUi`: the heading with the Sport and Surface or Snow `AppMenuChip`s, the pinned card, and `PlaceRow`s for area rows and name results. Verify: `SegmentBrowseUiTest` for the heading count after a filter, the card after a tap on a row, Open from the card and Clear; then the Segment browse screenshots updated and checked.
- [x] 3.5 Redraw `DiveSiteBrowseUi` the same way, with no chips. Verify: `DiveSiteBrowseUiTest` for the card and Open; then the screenshots updated and checked.
- [x] 3.6 Redraw `SegmentMapUi` and `RouteMapUi`: the map above a card of three `AppStat`s and (segment) the `CreditLines`, dropping the credit overlay and its framing offset. Verify: UI tests that the card shows the figures and the credit opens its link; then the screenshots updated and checked.
- [x] 3.7 Redraw `StarredSegmentsUi` as one card of `PlaceRow`s with the filled star trailing. Verify: `StarredSegmentsUiTest` for unstar and a gone segment; then the screenshots updated and checked.
- [x] 3.8 Run `./gradlew :composeApp:jvmTest --tests "*.ScreenshotCoverageTest"` and `./gradlew :androidApp:testDebugScreenshotTestDefaultTestSuite` after `updateDebugScreenshotTestDefaultTestSuite`. Verify: both pass apart from the known club references, and only these screens' files (and the two new component previews) changed.

## 4. iOS

- [x] 4.1 Add `PlaceRow` and `BrowseSelectionCard` to `iosApp/iosApp/Design`, with `DesignGallery` entries. Verify: `DesignSnapshotTests` on iPhone 17 / iOS 26.0, unchanged except the new entries.
- [x] 4.2 `MapBrowse.swift`, `SegmentBrowseView` and `DiveSiteBrowseView`: the map at two fifths of the height over the list on a phone and a 400-point pane beside it from a regular width of 840, the heading `Section` with its `AppMenuChip`s in a `FlowRow`, the pinned card's `Section` above the rows with `stripMotion`, `PlaceRow`s, no legend. Verify: the browse snapshot suites re-recorded, light and dark, iPhone and iPad, checked by eye, and the Swift tests for selection pass.
- [x] 4.3 `SegmentMapView` and `ActivityRouteMapView`: `RouteMapView` above a card of `StatBlock`s and (segment) `CreditBox`, the credit gone from the map's corner. Verify: their snapshots re-recorded and checked.
- [x] 4.4 `StarredSegmentsView`: `PlaceRow`s with the filled star in one inset grouped section. Verify: `StarredSegmentsSnapshotTests` re-recorded and checked.

## 5. Records and checks

- [x] 5.1 Update DESIGN.md's Map browse and Place row sections (proposed in the decision round) to what shipped, and mark group 6 done in `.impeccable/redesign-status.md`. Verify: `scripts/check-public-safety.sh`.
- [x] 5.2 Run `./gradlew check` and the iOS build and tests (`xcodebuild … build`, then `xcodebuild test` on iOS 26.0). Verify: green apart from the known club references and snapshots.
- [x] 5.3 Run the impeccable finish review against the direction contract with phone and tablet captures from both platforms, and apply its fixes. Verify: the verdict is recorded in the surface brief.

## 6. From the finish review

- [x] 6.1 Browse map selection: the selected or hovered line in its own colour on its casing over a violet halo, on both platforms and their stand-ins, the Trail page unchanged. Verify: the browse screenshots and snapshots re-recorded and checked.
- [x] 6.2 Recenter: `MapBrowseEvent.Recenter` and `MapBrowseState.offersRecenter`, `MapBrowse.recenter`, both presenters, and the button on both maps. Verify: `MapBrowseLocateTest` for a recenter answered once and none without location, and `SegmentBrowseUiTest` for the button and its absence.
- [x] 6.3 Run `./gradlew check` and the iOS tests again. Verify: green.
