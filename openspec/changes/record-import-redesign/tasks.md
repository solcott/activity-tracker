# Tasks

## 1. Shared parts

- [x] 1.1 Add `AppGpsStatus` (glyph and bars, four states, each with an accessible name) and the status pill to `ui/adaptive`, with `ComponentPreview` screenshots of all four states in light and dark. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then check the new references.
- [x] 1.2 Add the same glyph and pill to `iosApp/iosApp/Design` and the design gallery, drawing the same states. Verify: a snapshot suite renders the four states, light and dark, on iOS 26.0.
- [x] 1.3 Build the shared activity form in `:app-common-ui`: map-and-figures card, Photos from `ActivityDetailsFields`, and strips for sport, title and description, gear and who sees it, from `AppStripCard`. Add a UI test that finds each strip and the Photos add control. Verify: `./gradlew :app-common-ui:jvmTest`.
- [x] 1.4 Build its native counterpart from `StripLabel` and the photo picker (`PhotoPick`) beside `ActivityFormSections`, and add it to the design gallery. Verify: a gallery snapshot.

## 2. Recorder

- [x] 2.1 Derive `GpsSignal` (Searching, Weak, Good, Lost) from each fix's age and accuracy, with the thresholds in one place beside `ActivityRecorder`. Verify: unit tests covering each state's edges on `jvmTest`.
- [x] 2.2 Mark laps, kept in the recording store, restored with a recovered recording and saved as the activity's laps. Verify: recorder tests for marking, recovery and the saved laps.
- [x] 2.3 Start without GPS: time counts from Start and the route from the first fix. Verify: a recorder test where the first fix arrives two minutes after Start.
- [x] 2.4 Keep photos taken while recording: compressed with `PhotoCompression`, stored with the recording and their last fix, dropped on Discard and after Save, capped at `maxMedia`. Verify: recorder tests for keep, recover, Discard and the cap, and a test that a stored photo carries no location metadata.

## 3. Record contract and presenter

- [x] 3.1 Extend `RecordState`:
  - the live `RouteMap` (`key` fixed while recording), `GpsSignal` and laps;
  - the phase (Ready, Recording, Paused, Finishing), and `ActivityDetailsFields` for the Save step;
  - figure tiles per sport, read from and saved to the device's preferences.

  Text comes from `RecordTexts`, and the new samples go in `:app-fixtures`. Verify: `./gradlew :feature-record-api:compileKotlinJvm composeStabilityCheck`.
- [x] 3.2 Presenter:
  - Start is held while Searching, and Start without GPS starts anyway;
  - Finish moves to Finishing, and Keep going returns;
  - Save ride opens the Save step, and back from it returns to Finishing;
  - Discard asks first;
  - Lap and Take photo work, and photos picked on Save are added.

  Verify: presenter tests in `feature/record/presenter` `jvmTest`, including a double Save sending one write (`rememberSingleFlight`).
- [x] 3.3 Add Save to the recording's save path (description, gear, visibility, photos, laps) through the outbox, as Manual and import save. Verify: a presenter test asserting the saved record carries them and the uploaded photos.

## 4. Record on Android

- [x] 4.1 Compose `RecordUi`:
  - full-screen map, with back, sport chip and status pill floating over it, and Recenter and camera on its edge;
  - a Material bottom sheet at three heights, with the controls kept at its bottom;
  - the Finish question in the sheet;
  - the Save step as the shared activity form.

  Verify: UI tests for each phase and height.
- [x] 4.2 Take a photo through the system camera without leaving the recording, and show the confirmation with Undo. Verify: UI test of the notice and Undo against a fake capture.
- [x] 4.3 Update `RecordScreenshots` for each phase, height and GPS state, plus large text and dark. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then check each new reference.

## 5. Record on iOS

- [x] 5.1 Native `RecordView`:
  - MapKit map following the position, Recenter and camera;
  - the sheet as presentation detents (down, middle, up);
  - the status pill;
  - the Finish question, and the Save step as the native activity form.

  Verify: `xcodebuild` builds, and the view runs from the presenter host's samples.
- [x] 5.2 Take a photo with the camera (`UIImagePickerController` or `AVCapture`), handed to `PhotoCompressor` through `PhotoPick`. Verify: a Swift Testing test of the hand-off, and `NSCameraUsageDescription` in `Info.plist` (iOS ends an app that opens the camera without it). The simulator has no camera and no device is to hand, so the system camera handing back a photo is unchecked: try it on a real device when one is.
- [x] 5.3 Snapshot suite for each phase, height and GPS state, light and dark, plus an accessibility-size snapshot. Verify: `xcodebuild test` on an iOS 26.0 simulator, then check the new references.

## 6. Manual activity and the single-file import

- [x] 6.1 Give `ManualActivityState` an `ActivityDetailsFields` (photos), save them with the activity, and draw Manual activity with the shared activity form on both platforms. Verify: a presenter test for saved photos, Compose UI test, screenshots and iOS snapshots.
- [x] 6.2 Draw the single-file import preview with the shared activity form under a From card (file, device, start). Keep its duplicate notice, time zone and new devices as strips. Verify: `ImportActivityScreenshots`' preview samples and the iOS import snapshots updated and checked.

## 7. Import batch form

- [x] 7.1 Add the batch calendar's shared rules in `feature/record/api`:
  - the months that hold activities;
  - each day's new and duplicate counts;
  - the range and "N of M shown";
  - the duplicate reason text;
  - the save summary (to save, new, combined, ignored).

  Verify: unit tests, including one combining the range with each of All, New and Duplicates.
- [x] 7.2 Add the range to the batch presenter beside the existing filter, plus Review (sets Duplicates), and make sure select or deselect all and one action for many duplicates apply to what both filters show. Verify: presenter tests, including saving while filtered saving every selected activity.
- [x] 7.3 Compose batch form:
  - the duplicates banner, month grid and range chip;
  - decision cards under Duplicates, as segmented buttons that become a menu at large font scale;
  - the save bar's summary;
  - the grid in the side pane from Expanded.

  Verify: UI tests and the `ImportActivityScreenshots` batch samples (including large text and 900-wide) updated and checked.
- [x] 7.4 Native batch form: the same, with a segmented `Picker` that becomes a `Menu` at accessibility sizes, and the grid in the side pane at a regular width of 840pt. Verify: snapshot suite updated and checked on iOS 26.0.

## 8. The feed's batch screen

- [x] 8.1 Add the read-only month grid and range filter to `ImportBatchState` and its presenter, marking days of loaded pages and loading more as a range reaches them. Verify: presenter tests over two pages.
- [x] 8.2 Draw it in Compose and on iOS. Verify: `ImportBatchScreenshots`, iOS batch snapshots, and `ContentLoadingConformanceTest` still passing.

## 9. Uploads

- [x] 9.1 Group an import's items by start month in shared code, and order the group: count with bar, then needs the athlete, then months, then Cancel the rest. Verify: unit tests for the grouping and for the needs section only showing when something is refused or skipped.
- [x] 9.2 Draw it in Compose and on iOS. Verify: `UploadsScreenshots` and the iOS `UploadsSnapshotTests` updated and checked.

## 10. Design system record and checks

- [ ] 10.1 DESIGN.md already holds this change's rules (Status Is Ink, Activity form, Live capture, GPS status, Month grid, Decisions lead; approved 2026-12-01). Reconcile them with what shipped, add the new parts to `.agents/rules/adaptive-ui.md`'s wrapper list, and refresh `.impeccable/design.json` with the impeccable documenter. Verify: DESIGN.md matches the built screens, and the sidecar lists the new components.
- [ ] 10.2 Run the impeccable finish review for both surface briefs (Record; import, batch, uploads) on Android and iOS captures, and fix what it finds. Verify: the reviewer's verdict recorded in the surface briefs.
- [ ] 10.3 Mark group 1 done in `.impeccable/redesign-status.md`. Verify: `./gradlew check` passes and `scripts/check-public-safety.sh` passes.

## Workflow follow-up

- Archive with `/opsx:archive record-import-redesign` once every task is done.
- Then `record-heart-rate-sensors`, `record-live-segments` and `import-duplicate-compare` can start, each building on this layout.
