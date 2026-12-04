# Tasks

The direction contract is in `.impeccable/surfaces/ctivitytracker-app-divesite-divesiteui-kt-41f2884f.md`. The sketches are `.impeccable/mocks/decision/strips.html` and `strips-wide.html` (working material, not committed). iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 and an iPad with iOS 26.0.

## 1. Shared rules

- [ ] 1.1 Add `DiveSitePageTexts` to `:feature-divesite-api`: `eyebrow(site)` ("Dive site · Active", the status otherwise), `figures(site, conditions, units)` (Radius, Dives, Deepest, each left out when unknown), `conditionsSummary(conditions, units)` ("26.5 °C water · 25 m visibility · 18 m typical depth", "No conditions yet"), `aboutSummary(site)` (creator and licence, or the OpenStreetMap credit) and the Your dives card's lines ("6", "#4", "None yet"). Verify: `DiveSitePageTextsTest` for an active site, a proposed OpenStreetMap site, a site with no conditions and an imperial viewer.
- [ ] 1.2 Add `PlaceNameTexts.summary(fields)` ("Blue Hole · 2 proposals to vote on", "Blue Hole · Propose a name", the name alone) to `:app-common-api`. Verify: unit tests for each case.
- [ ] 1.3 Add `DiveSiteState.openStrip` (`DiveSiteStrip`: Conditions, Names, About, or none) with `DiveSiteEvent.ToggleStrip(strip)`, and `DiveSiteState.offersConditionsStrip`. Verify: compiles; the presenter test in 2.1.
- [ ] 1.4 Add `CreateDiveSiteTexts` (`:feature-divesite-api`) and `CreateSegmentTexts` (`:feature-segment-api`): each strip's summary, the publish bar's two lines, why Publish is unavailable ("Name the site to publish", the stretch's problem), and Create segment's `figures(state, units)` (Length, Start). Add `openStrip` and `ToggleStrip` to both states, with Radius or Stretch open at first and an error opening its strip. Verify: `CreateDiveSiteTextsTest`, `CreateSegmentTextsTest`.
- [ ] 1.5 Add `TrailReportTexts.summary(report)` ("Muddy, Downed tree · 2 photos"), the headings with their counts, and `TrailReportsState.openReport` with `TrailReportsEvent.ToggleReport(uri)`, the newest open at first. Verify: `TrailReportTextsTest` and a state test.
- [ ] 1.6 Add each new string to `strings.xml` and each new name to `SharedTextNamesTest` or the feature's text-names test. Verify: `./gradlew :app-common-ui:jvmTest :feature-segment-ui:jvmTest :feature-divesite-ui:jvmTest`.

## 2. Presenters and fixtures

- [ ] 2.1 `DiveSitePresenter`, `CreateDiveSitePresenter`, `CreateSegmentPresenter` and `TrailReportsPresenter`: keep the open strip or report with `rememberRetained` (not saved), toggle one at a time, and open Names on a failed vote or proposal and the concerned strip on a form error. Verify: presenter tests for one-open-at-a-time, the strip kept across a return, and an error opening its strip.
- [ ] 2.2 Fixtures (`:app-fixtures`):
  - `DiveSiteSamples`: Blue Hole with each strip open, a viewer with no dives, no conditions, a proposed OpenStreetMap site and a duplicate;
  - `CreateDiveSiteSamples` and `CreateSegmentSamples`: each strip open, unnamed, a duplicate, the allowance reached, a too-short stretch;
  - `TrailReportsSamples`: the newest open, another open, older reports;
  - `TrailPhotosSamples`: unchanged unless the caption needs a field.

  Verify: `./gradlew :app-fixtures:jvmTest` and `./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest"`.

## 3. Compose

- [ ] 3.1 Redraw `DiveSiteUi`: the map, the eyebrow and name, the figures card (`AppStat`s in thirds), the two `LeaderCard`s side by side, the strip card (`AppStripCard` of `AppSummaryStrip`s: Conditions with its months, Names with the existing names section, About with the credit, licence and status help), then the dives. Wide: one centred column at the segment page's width, figures and leader cards on one row. Verify: `DiveSiteUiTest` for the figures, opening each strip, the leader card opening the board and Open the original; then the Dive site screenshots updated and checked.
- [ ] 3.2 Add a publish form of `AppSaveBar` (a title and line in place of the change count, a filled Publish with progress, unavailable with its reason) in `ui/adaptive`. Verify: a UI test and a `ComponentPreview` screenshot.
- [ ] 3.3 Redraw `CreateDiveSiteUi`: the map card, the notices, the Radius, Name and Who sees it strips, the publish bar at the bottom (wide, atop a 400dp pane beside the map card, as Edit activity). Verify: `CreateDiveSiteUiTest` for the radius strip's value, Publish unavailable without a name and a duplicate opening its site; then the screenshots updated and checked.
- [ ] 3.4 Redraw `CreateSegmentUi` the same way, with the stretch's Length and Start under the map and the Stretch strip holding the range slider. Verify: `CreateSegmentUiTest` for the figures following the slider, a too-short stretch opening its strip in red, and Publish; then the screenshots updated and checked.
- [ ] 3.5 Redraw `TrailReportsUi` as cards of report strips under "Last 14 days · 5 reports" and "Older", the newest open, a tile opening the viewer, the menu unchanged. Verify: `TrailReportsUiTest` for one open at a time and the menus; then the screenshots updated and checked.
- [ ] 3.6 Redraw `TrailPhotosUi` on black with the person row, tags, alt text and See report and See segment on a dark scrim. Verify: `TrailPhotosUiTest` for both links; then the screenshots updated and checked.
- [ ] 3.7 Run `./gradlew :composeApp:jvmTest --tests "*.ScreenshotCoverageTest"` and `./gradlew :androidApp:testDebugScreenshotTestDefaultTestSuite` after `updateDebugScreenshotTestDefaultTestSuite`. Verify: both pass, and only these screens' files (and the new publish bar preview) changed.

## 4. iOS

- [ ] 4.1 `SaveBar`: the publish form, with a `DesignGallery` entry. Verify: `DesignSnapshotTests` on iPhone 17 / iOS 26.0, unchanged except the new entry.
- [ ] 4.2 `DiveSitePage`: the map, the status line and name, a `StatBlock` row in `EqualColumns`, two `LeaderCardView`s, a grouped `Section` of `DisclosureGroup`s with `StripLabel` for Conditions, Names (`PlaceNamesSection` inside, `placeNames(_:)` unchanged) and About (`CreditLines`, `PlaceStatusHelp`), opened from `state.openStrip`, then the dive cards. Verify: `DiveSiteSnapshotTests` re-recorded, light and dark, iPhone and iPad, checked by eye.
- [ ] 4.3 `CreateDiveSiteView` and `CreateSegmentView`: the map card, the notices, the strips as `DisclosureGroup`s holding the slider (`RangeSlider` for a segment) and `AppTextField`, Publish moved from the bar to the bottom `SaveBar` in a `safeAreaInset` (atop a 400-point pane from a regular width of 840). Verify: their snapshots re-recorded and checked, and the Swift tests for Publish's availability.
- [ ] 4.4 `TrailReportsView` and `TrailPhotosView` (`TrailReportsView.swift`): the report strips and the black viewer with its caption. Verify: their snapshots re-recorded and checked.
- [ ] 4.5 Run the full iOS tests on iPhone 17 / iOS 26.0 (`xcodebuild test`). Verify: all pass, and only these screens' snapshots changed.

## 5. Finish

- [ ] 5.1 Run `./gradlew check`. Verify: green.
- [ ] 5.2 Finish review: spawn `impeccable-finish-reviewer` with the contract, phone and tablet captures from both platforms, and the sketches as the critique reference; apply its material fixes once and recapture. Verify: the verdict is recorded in the surface brief.
- [x] 5.3 DESIGN.md: the publish bar (Save bar) and the Place page section, approved and added during the decision round. Verify: `impeccable context` loads them.
- [ ] 5.4 Mark group 7 done in `.impeccable/redesign-status.md`. Verify: `openspec validate places-redesign --strict` and `scripts/check-public-safety.sh` pass.
