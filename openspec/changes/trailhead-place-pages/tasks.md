# Tasks

## 1. The sign's rule

- [ ] 1.1 Add `PlaceSign` to `:app-common-api` (`app.segment`): look (`Trail`, `Paved`, `Dive`) from `SurfaceClass.of`, path kind and place type; kicker `AppText`; ratings or flag mark; name; `StatusMark`; figures as `StatText`s. Verify with `PlaceSignTest` covering dirt, mixed (70% paved), unknown trail, paved (95%), unknown-surface road and dive site, run by `:app-common-api:jvmTest`
- [ ] 1.2 Add `SegmentState.sign`, `PathState.sign` and `DiveSiteState.sign` getters in the feature `-api`s, with the kicker and figure choices the specs give: the segment's figure row, the path's Length, Segments and Closed, the dive site's Deepest, Dives and Water. Verify with tests in each `-api`'s `commonTest` matching the spec scenarios (Hogback Climb, Rush, Wasatch Boulevard, Blue Hole)
- [ ] 1.3 Add `DiveSiteState.photos` (newest media of the loaded dives, at most eight, with the count beyond) and the event that opens the gallery at a photo, handled in `DiveSitePresenter`. Verify with a `DiveSitePresenterTest` case that tapping a photo goes to the gallery, and a `-api` test for the eight-photo cap and the remaining count

## 2. The sign on Compose

- [ ] 2.1 Add `PlaceSignColors` to `:ui-designsystem` beside `TrailRatingColors`, the same in light and dark. Verify with a contrast test that cream on brown, white on asphalt and white on navy are at least 7:1, and the kickers at least 4.5:1
- [ ] 2.2 Add the `PlaceSign` composable to `:app-common-ui`: the routed border, the rating tile, the paved edge lines and the centre-line row, the drawn diver-down flag, the dark-scheme hairline, and the name as a heading. Verify with `PlaceSignUiTest` that the centre line sits below the name's last line for a long name at 200% font scale, and with component screenshots of all three looks, light and dark, at `@PreviewComponentVariants`
- [ ] 2.3 Give `MapSheetLayout` a `head` slot that stays at the sheet's top at every detent and sets Peek to its height, and size Middle to the head plus the first card. Verify with a `MapSheetLayout` UI test that the head stays on screen at Full while the body scrolls

## 3. The title rule

- [ ] 3.1 Let `AppTopBar` take a title shown only once the page's headline has scrolled out, or no title, keeping the page's name for screen readers. Verify with an `AppTopBar` UI test that the title appears once the headline leaves and goes when it returns
- [ ] 3.2 Add the same on iOS (`appToolbar`/`pageTitle`): an empty principal item until the headline scrolls away, `.navigationTitle` kept for accessibility and the back menu. Verify with a Swift test of the visibility rule and a snapshot of a scrolled page

## 4. Segment page

- [ ] 4.1 Move `SegmentUi` onto `MapSheetLayout` with the sign as head and the order from `segments/segment-page`: choices, boards row, efforts, Conditions, profile, Trail details, names and footer. Drop the heading block, the figures card and the footer's status line, and leave the bar untitled with Star. Update `SegmentUiTest` for the order, the lift, and nothing optional; update `SegmentSamples`. Verify with `:feature-segment-ui:jvmTest`
- [ ] 4.2 Re-record the segment page's Android references after looking at them. Verify that `:androidApp:testDebugScreenshotTestDefaultTestSuite` passes
- [ ] 4.3 Move the native `SegmentPage` onto the shared iOS `MapSheetLayout` (moved to `Design/`) with `PlaceSignView` as head, in the same order. Verify with the iOS build, and with `SegmentPage` snapshots re-recorded on the iOS 26.0 simulator and compared on a second run

## 5. Trail page

- [ ] 5.1 Replace `PathUi`'s name block with the sign at the sheet's head: the kicker, the rating shapes, the official status badge, and the Length, Segments and Closed figures. Move the credit to the end of the sheet, leave the bar untitled, and in the wide layout put the sign at the pane's head. Add a paved road and a long-named paved trail to `PathSamples`. Verify with `PathUiTest` for the Ann's, Rush, Wasatch Boulevard and closed-segment scenarios
- [ ] 5.2 Do the same on iOS `PathPage` with `PlaceSignView`. Verify with the iOS build and re-recorded, compared `PathPage` snapshots, including the paved trail whose name wraps to three lines
- [ ] 5.3 Re-record the Trail page's Android references after looking at them. Verify that the screenshot suite passes

## 6. Dive site page

- [ ] 6.1 Move `DiveSiteUi` onto `MapSheetLayout` with the dive sign as head, then the Conditions card (Stat Blocks, its dive count and latest), the photo strip, the leader cards, the Names and About strips (no Conditions strip), and Dives here. Update `DiveSiteStrip` to drop Conditions, and update `DiveSiteSamples` with photos. Verify with `DiveSiteUiTest` for the active, proposed, no-conditions and no-photos scenarios
- [ ] 6.2 Do the same on iOS `DiveSitePage`. Verify with the iOS build and re-recorded, compared `DiveSitePage` snapshots
- [ ] 6.3 Re-record the dive site page's Android references after looking at them. Verify that the screenshot suite passes

## 7. Docs and checks

- [ ] 7.1 Update DESIGN.md:
  - North Star: the place sign.
  - Colors: a "Place sign" palette and a "Sign Colours Stay On Signs" rule.
  - Place page: rewritten for the sheet and sign.
  - Trail Rating Line: the rating tile on the sign.
  - A title rule beside the bar guidance.

  Also persist `.impeccable/surfaces` for the place pages and mark the place-pages row done in `.impeccable/redesign-status.md`. Verify by reading DESIGN.md's Place page against the specs
- [ ] 7.2 Run `generateIosResources` for any new strings or icons, then `./gradlew check` and the iOS snapshot suites on the iOS 26.0 simulator. Verify that all pass

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it's applied and checked.
- Builds and tests wait until the architecture session's load test has finished.
