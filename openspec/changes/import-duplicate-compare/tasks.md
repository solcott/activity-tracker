## 1. Contracts and texts

- [x] 1.1 Add `DuplicateCompare` (both sides' label, route, figures, channels and span; reason, action, actions, `exactCopy`, the other side's load state) to `ImportActivityState`, with `OpenCompare(index)`, `CloseCompare` and `RetryCompare` events (D2, D3)
- [x] 1.2 Add `DuplicateCompareTexts` in `feature/record/api`: the reason line, each card's heading answer, the figures' differences, the legend, the Combine line and the bar's line, with unit tests for every rule (D1, D4–D7)
- [x] 1.3 Add the strings to `:ui-resources` and run `generateIosResources`

## 2. Presenter

- [x] 2.1 Build the file's side from the parsed file the presenter holds; load the other side from the log (activity and streams), the outbox's local copy, or the earlier batch row (D3)
- [x] 2.2 Compute the overlap share with `SegmentGeometry.CORRIDOR_M` and `PathOverlap`'s stretch test, rounded down to a whole percent; fall back to the time lanes (`CombineLanes`) with no route (D4)
- [x] 2.3 Choosing sends `DuplicateActionChanged` and closes Compare; Combine is left out while the other activity is still uploading; Add a recording opens it with no actions (D7)
- [x] 2.4 A failed load sets the other side's error, `RetryCompare` reloads it, and the choice still works
- [x] 2.5 Presenter tests: each entry point, each side's source, exact copy, no route, still uploading, a failed load and retry, choosing closes

## 3. Shared pieces

- [x] 3.1 `RouteMap` draws a second route dashed in ink, 3px, under the first's violet line with casing, in Compose and iOS (`RouteMapView`) (D4, D10)
- [ ] 3.2 Show the DESIGN.md entry "Two routes on one map" to the user, then add it

## 4. Compose page

- [x] 4.1 `DuplicateCompareUi`: the reason line, the three cards with their heading answers, the Combine line and the pinned choice bar (`AppSegmentedButtons`), from `ui/adaptive` (D1, D5–D7)
- [x] 4.2 Open it from the batch's duplicate cards, the single-file duplicate notice, and the Add a recording preview; replace the opened row's comparison block with a Compare strip (D2, D8)
- [x] 4.3 Wide windows: Compare in the batch's side pane in place of the grid, with close (D9)
- [x] 4.4 Accessibility: the map decorative; each figures and streams row one element; the bar reads its line and the selection (D11)
- [x] 4.5 UI tests: the cards, the choice closes the page, the error with Retry

## 5. iOS

- [x] 5.1 `DuplicateCompareView` as a `List` with a section per card and the bar in a bottom `safeAreaInset` (segmented `Picker`), pushed from the state
- [x] 5.2 The entry points in `ImportBatchView`, `ImportActivityView` and the Add a recording preview; remove `ImportComparison` for the Compare strip
- [x] 5.3 The side pane on wide windows (`sidePaneFits`), and the accessibility of D11

## 6. Samples, screenshots and snapshots

- [x] 6.1 Samples in `:app-fixtures`: another device, exact copy, recorded twice in the batch, zone-shifted, no route, still uploading, loading, failed, and Add a recording
- [x] 6.2 Android screenshots for the samples (phone and wide) and iOS snapshot tests on iOS 26.0

## 7. Finish

- [ ] 7.1 `./gradlew check` and the iOS build and tests pass
- [ ] 7.2 Finish review against `dup-questions.html` and the surface brief; fix what it finds; record the verdict in the brief and DESIGN.md
