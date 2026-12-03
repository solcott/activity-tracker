# Tasks

The direction contract is in `.impeccable/surfaces/olcott-activitytracker-app-gear-gearui-kt-ee105fbb.md`. The sketches are `.impeccable/mocks/decision/ledger.html` and `ledger-wide.html` (working material, not committed). iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Shared rules

- [ ] 1.1 Add `GearLedger` to `:feature-gear-api`: `hero` and `heroNote` from the main total and starting usage, `figures` (three, in the order per main total, skipping zero totals), `table` (the rest), `years` (year, value text, fraction of the busiest year, at most six with "Earlier") and `yearNote(year)`. Verify: unit tests for a bike with starting usage, skis led by vertical, a dive set, a helmet with no distance, one year (no bars), and seven years (an Earlier bar).
- [ ] 1.2 Add `GearListTexts.totalParts` (value and unit apart, for the trailing stat) and `GearPageTexts.previousSummary` ("2 earlier · Chain #3, Chain #2"), `collectionsSummary` and `linksSummary`. Verify: unit tests in `GearListTextsTest` and `GearPageTextsTest`.
- [ ] 1.3 Add `GearChange` and `EditGearState.changes`, and `EditGearTexts.typeSummary`, `nameSummary`, `makerSummary`, `photoSummary`, `startingSummary`, `changesTitle`, `changesLine` and the new item's needs-a-name line; add `EditGearCollectionState.changes` and its texts. Verify: unit tests in `EditGearTextsTest`, including a weight in pounds for imperial units and an acquired date through `DateText`.
- [ ] 1.4 Add each new string name to `EditGearTextNamesTest` or `GearPageTextNamesTest` (`feature/gear/ui`). Verify: `./gradlew :feature-gear-ui:jvmTest`.

## 2. Presenters and fixtures

- [ ] 2.1 `EditGearPresenter`: derive `changes` against the seed (replacing today's dirty check behind leaving), refuse `Retire` and `Unretire` while `changes` isn't empty, and open the failing strip on a refused save. Verify: `EditGearPresenterTest` cases for one change counted and undone, Retire refused with a change, a new item without a name, and Save sent twice while the first is in flight writing once.
- [ ] 2.2 `EditGearCollectionPresenter`: derive `changes` (Name and notes, Items). Verify: `GearCollectionPresenterTest` cases for a reorder counted and a rename undone.
- [ ] 2.3 Fixtures (`:app-fixtures`, `GearSamples.kt`):
  - `GearListSamples`: loaded with retired items and ignored devices, and with no collections;
  - `GearSamples`: the bike ledger (starting usage, three years, two sports, a chain on it, one previous), skis led by vertical, shoes with one year and one sport, a follower's view, a component's page with Mounted on;
  - `EditGearSamples`: one change, a new item without a name, retired, saving, failed;
  - `EditGearCollectionSamples`: a reorder pending, full;
  - `IgnoredSensorsSamples`: a weak key.

  Verify: `./gradlew :app-fixtures:jvmTest` (`GearPagesSamplesTest`) and `./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest"`.

## 3. Compose

- [ ] 3.1 Add `GearItemRow` to `:app-common-ui` (44dp thumbnail or the type's icon on a tonal tile, name, kind and audience mark, the main total trailing through `AppStat`'s value-over-unit form). Verify: a UI test that the row reads name, kind, audience and total, and a `ComponentPreview` screenshot.
- [ ] 3.2 Redraw `GearListUi`: Collections card with New collection as its last row, a heading and card per type, the More card with the Retired strip and the Ignored devices row; drop the ⋮ menu. Verify: `GearListUiTest` for opening Retired and Ignored devices, then the Gear list screenshots updated and checked by eye at phone, tablet and desktop sizes, light and dark, at large text.
- [ ] 3.3 Redraw `GearUi`: identity, the ledger card (hero `AppStat` at display size, three figures, the table), By year bars with selection, By sport rows, On it now with its ⋯ menus, Mount a component and the Previous strip, Mounted on, the Yours only strips, then the activities; in Expanded the 400dp pane per design.md decision 5. Verify: `GearUiTest` for selecting a year (the note changes and changes back), a follower seeing no menus, and Unlink sending its event, then the Gear screenshots updated and checked as in 3.2.
- [ ] 3.4 Redraw `EditGearUi`: About it, Its usage, Who sees it and Its life under `AppSectionHeader`s, from `AppSummaryStrip`s, with `AppSaveBar` at the bottom (in the pane's top card when Expanded); the dialogs and sheets unchanged. Verify: UI tests for the save bar after one change, the type strip's icon, and Retire unavailable with a change, then the Edit gear screenshots updated and checked.
- [ ] 3.5 Redraw `GearCollectionUi` and `EditGearCollectionUi` with `GearItemRow`, the Items card, Delete collection as `AppDestructiveButton`, and `AppSaveBar` on the editor. Verify: `GearCollectionUiTest` updated, then both screens' screenshots updated and checked.
- [ ] 3.6 Redraw `IgnoredSensorsUi`: `AppExplanation`, then a card of rows with Un-ignore outlined. Verify: `GearSensorsUiTest` for Un-ignore, then the screenshots updated and checked.
- [ ] 3.7 Run `./gradlew :composeApp:jvmTest --tests "*.ScreenshotCoverageTest"` and `./gradlew :androidApp:testDebugScreenshotTestDefaultTestSuite` after `updateDebugScreenshotTestDefaultTestSuite`. Verify: both pass, and only the gear files (and the new row's component preview) changed.

## 4. iOS

- [ ] 4.1 Add `GearItemRow` to `iosApp/iosApp/Design` with a `DesignGallery` entry. Verify: `DesignSnapshotTests` on iPhone 17 / iOS 26.0, unchanged except the new entry.
- [ ] 4.2 `GearListView`: the same cards, the More section with the Retired `DisclosureGroup` and the Ignored devices row; drop the bar's menu. Verify: `GearPagesSnapshotTests` re-recorded, light and dark, and checked by eye.
- [ ] 4.3 `GearItemView` and `GearItemSheets`: the ledger section with `StatBlock`, year bars drawn with Swift Charts from `GearLedger.years` with selection, the By sport rows, On it now with menus, the Previous and Yours only disclosure groups, the activity cards; from a regular width of 840 points the 400-point pane. Verify: `GearItemSnapshotTests` re-recorded at iPhone and iPad sizes, and `GearItemTextTests` for the year note.
- [ ] 4.4 `EditGearView` and `GearEditorSheets`: the four sections with `SectionHeader`s and `StripLabel` disclosure groups, `SaveBar` in a bottom `safeAreaInset`, Cancel leading and asking first (`canGoBack: false`), Save gone from the bar. Verify: `GearEditorsSnapshotTests` re-recorded and `GearEditorLogicTests` updated.
- [ ] 4.5 `GearCollectionView`, `EditGearCollectionView` and `GearCollectionsSection`: `GearItemRow`s, the Items section in edit mode, `SaveBar`, Delete collection destructive. Verify: `GearEditorsSnapshotTests` and `GearPagesSnapshotTests` re-recorded.
- [ ] 4.6 `IgnoredSensorsView`: `Explanation`, then the rows with Un-ignore as `AppSecondaryButton`. Verify: `GearPagesSnapshotTests` re-recorded.
- [ ] 4.7 Regenerate iOS resources for the new strings (`./gradlew generateIosResources`) and build the app (`xcodebuild … build`). Verify: `checkIosResources` and `checkSwiftExportStubs` pass.

## 5. Finish

- [ ] 5.1 Run `./gradlew check` and `scripts/check-public-safety.sh`. Verify: both pass.
- [ ] 5.2 Run the impeccable finish review against the direction contract with phone and tablet captures of both platforms; apply its material fixes. Verify: the verdict is recorded in the surface brief.
- [ ] 5.3 Check DESIGN.md's Gear item row, Year bars and Save bar entries (added in the decision round) against the build, and correct them where the build settled otherwise. Verify: the user has seen any diff before it is written.
- [ ] 5.4 Mark group 5 done in `.impeccable/redesign-status.md`. Verify: `openspec validate gear-redesign --strict` passes.
