# Tasks

## 1. Descriptions through the write paths (design D1)

- [x] 1.1 Add `alt` to `NewPhoto`, `EditMedia.Picked` and `MediaEdit.Keep`, write it in `SessionClients.upload` and in `ActivityManager.edit` for a kept image (same blob), trimmed and blank as null; verify with `ActivityRepository`/`ActivityManager` tests in `:core-data` that a published Public and Followers activity and an edited kept photo carry the `alt` and keep the blob CID.
- [x] 1.2 Carry each photo's description from `DetailsForm` into `newPhotos()` and `mediaEdits()` (Edit, Add activity, the save after recording, single import), with in-recording photos keyed by id; verify with presenter tests in their `-presenter` modules that each form's save writes the `alt`.
- [x] 1.3 Add `alt` to the gear upload and `GearPhotoEdit.Describe(alt)`, and check `GearSaves`' move keeps it; verify with `GearRepository` tests for save, re-describe and a visibility move.
- [x] 1.4 Carry `alt` through `ReportPick`/`ReportDraft` (trail and site reports) and the club thread composer's `ThreadPhoto` and stewards' trail updates (`TrailStatusDraft`); verify with `TrailReportsTest`, the site report test and `ClubDiscussionRepositoryTest` that the posted records hold it.

## 2. Labels (design D5)

- [x] 2.1 Replace `LabelText.photoDescription` with `PhotoLabels.of(alt, position, count, subject)` in `:app-common-api` and its strings (`photo_label_of`, `photo_label_numbered`, `photo_label_numbered_of`); verify with a `:app-common-api`/`-ui` test of each fallback and a blank `alt`, and `SharedTextNamesTest`.
- [x] 2.2 Label every Compose photo with it: `MediaPhoto`/`MediaMosaicUi` (card and page, "+N" after the label), `MediaGalleryTexts`, gear rows and the gear page, report and thread photos, form tiles; verify with UI tests in the affected `-ui` modules finding each photo by its label.

## 3. The shared description editor and reminder (design D2, D3)

- [x] 3.1 Add `PhotoDescriptions` (state and events) to `:app-common-api` and `rememberPhotoDescriptions` to `:app-common-presenter`, counting graphemes against `MAX_ALT_GRAPHEMES`; verify with a presenter test: open fills the field, Done stores trimmed text, blank clears, over 300 holds Done back, Cancel keeps the old text.
- [x] 3.2 Add `PhotoReminderSetting` (a `key_value` flag, on by default) in `:core-data-base` and feed `remind`/`undescribed`/`DismissReminder` from it; verify with a test that Don't remind me hides it in another form and turning it on shows it again.
- [x] 3.3 Add the "Remind me to describe photos" toggle (this device) to Activity defaults' presenter and Compose UI; verify with an `ActivityDefaults` presenter test and UI test.
- [x] 3.4 Place `PhotoDescriptions` in `DetailsForm`, the gear editor, the trail and site report holders and the club thread composer and the trail update sheet; verify with one presenter test per host that Open/Done describes its photo and `undescribed` counts its photos.

## 4. Compose UI (design D4)

- [x] 4.1 Give `RemovablePhotoTile`/`PhotoTilesRow` the ALT chip (labels "Add description to photo N"/"Edit description of photo N", 48dp target) and the gear photo row the same; verify with a `:app-common-ui` UI test that the chip shows each state and sends `Open(index)`.
- [x] 4.2 Add the description sheet (header Cancel/Describe photo/Done, photo, multiline field with hint and count) and the reminder note, placed above the save bar or under the strip in header-saving sheets, in every host UI; verify with UI tests for the sheet's states and the note's Describe and Don't remind me.
- [x] 4.3 Add the gallery's ALT badge and description panel to `MediaGalleryUi`; verify with a UI test that the badge shows only on described photos and toggles the panel, and paging hides it.
- [x] 4.4 Add samples for each new state to `:app-fixtures` and the screenshot files for the sheet and note, run `updateDebugScreenshotTestDefaultTestSuite`, and look at every changed reference before keeping it; verify `testDebugScreenshotTestDefaultTestSuite` passes.

## 5. Gear on the AppView (design D6)

- [x] 5.1 Add `photoAlt` to `gear.defs#gearView` with the lexicon-change skill (JSON, generated model, `LexiconMirrorTest`), `V134__gear_photo_alt.sql`, the indexer storing the capped `alt`, and `GearViews` serving it; verify with `:server-appview:test` gear view tests that an item's `photoAlt` reaches a viewer who may see it and no one else.
- [x] 5.2 Read `photoAlt` in the client's gear views (and the record's `alt` for the owner's list) into the gear labels; verify with the gear presenter tests and the `lexicon-auditor` agent on `gear.defs`.

## 6. iOS (design D4, D5)

- [x] 6.1 Draw the ALT chip on iOS `RemovablePhotoTile`, `ActivityPhotoTiles` and `GearPhotoView`, the native description sheet (`.sheet` with its own `NavigationStack`, `AppTextField(layout: .multiline)` over the state's field) and the reminder note in the activity forms, the gear editor, the report sheets and the thread composers; verify the app builds with `xcodebuild` and the Swift export stub check passes.
- [x] 6.2 Label every iOS photo with `PhotoLabels` (`MediaPhotoTile` treating blank as none, `MediaMosaicView`, `MediaGalleryView`, `GearItemRow`, `GearItemView`, report and thread photos) and add the gallery badge and panel and the Activity defaults toggle; verify with Swift Testing tests where logic is native and VoiceOver labels in the simulator's accessibility tree (`inspect`).
- [x] 6.3 Add previews and snapshot tests for the sheet, the note, the chip states and the gallery badge, light and dark, on the iOS 26.0 simulator; verify the snapshots after looking at each new reference (`scripts/ios-test.sh`).

## 7. Integration

- [x] 7.1 On the local stack, describe photos on Add activity, Edit, a gear item, a trail report and a club thread on web and one phone; verify each `alt` in the written records (`com.atproto.repo.getRecord` or the space read) and in the AppView's activity and gear views, and that the reminder and Don't remind me behave as specified.
- [x] 7.2 Run `./gradlew check`; verify it passes.
