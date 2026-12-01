# Tasks

## 1. Lexicon

- [x] 1.1 `feed.path#section` gains optional `description` (`#officialText`) and `photo` (`#officialPhoto`); `feed.getPath#sectionView` gains `description` (`feed.defs#officialTextView`) and `photo` (`#officialPhotoView`)
- [x] 1.2 Mirror both in `core/lexicon` (`PathSection`, `SectionView`) with round-trip tests
- [x] 1.3 Run `lexicon-auditor` on the changed NSIDs

## 2. Importer: extract

- [x] 2.1 Section descriptions on `PathSection`, photo sources in `PathEntry.sectionPhotos`; `PATHS_VERSION` 9
- [x] 2.2 `PathFolds.sectionJoins` returns each joined section's media: the first description and first photo among the absorbed paths joining it, in id order
- [x] 2.3 `TrailPaths.folded` writes them to the keeping path's sections and `sectionPhotos`; media from absorbed paths agreeing with neither the path nor a section goes nowhere
- [x] 2.4 `PathFoldingTest`: Limelight's media land on Rush's Limelight section and not on Rush; Oak Hollow by geometry passes none

## 3. Importer: publish-paths

- [x] 3.1 Generalise `PathMedia.photoFor` and `upload` to a section (alt = section name), cached by URL for the run
- [x] 3.2 `pathRecord` writes each section's `description` and `photo`; `staleFor` compares section text and photo CIDs, matched by section name
- [x] 3.3 A failed section fetch keeps the held section photo and reports "<path> › <section>: <reason>"
- [x] 3.4 Tests: new section photo uploaded; same bytes reuse the blob and don't rewrite; removed media removed; 404 keeps the held photo and reports

## 4. AppView

- [x] 4.1 Flyway migration: `path_section_media` (path_uri, section_order, text and credit, photo CID, alt, aspect, credit), H2-portable
- [x] 4.2 `PathSectionIndex` writes it with the sections, replacing it on each path write and dropping it with the path; importer records only
- [x] 4.3 `getPath` serves `sectionView.description` and `photo` through `/img`; `isServedPathPhoto` accepts section photo CIDs
- [x] 4.4 Tests: indexed and served; another account's path ignored; redirect serves a section photo; rewrite without media clears it

## 5. Design pass

- [x] 5.1 Run `impeccable:impeccable` on the section body (Compose `PathUi.kt` section rows, SwiftUI `PathPage.swift` disclosure content) against `DESIGN.md`, and record the chosen layout, wording and accessibility labels in design.md's UI section

## 6. Compose UI

- [x] 6.1 `PathListItem.Section` gains `officialText` and `photo`; the presenter fills them from `sectionView`, and keeps a one-row section with media as a section
- [x] 6.2 Expanded section shows photo, credit and description (3 lines, More/Less) above its rows, reusing the path media composables; tapping the photo opens the trail's photos (`TrailPhotosScreen(section)`) with it first
- [x] 6.3 `:app-fixtures` sample with a Limelight section with media; presenter and UI tests (collapsed hides media, one-row section with media stays a section)
- [x] 6.4 Update Android screenshot references

## 7. iOS UI

- [x] 7.1 Native section media inside the `DisclosureGroup` content above its rows, reusing the path media views
- [x] 7.2 No new strings (reuses `path_photo_label` and the More/Less labels); iOS snapshots recorded for both new samples

## 8. Verify

- [x] 8.1 `impeccable:impeccable` critique and polish on both shells' screenshots
- [x] 8.2 Re-extract Utah, `publish-paths` locally: Rush's Limelight section shows Draper's text and photo in the desktop app and iOS simulator; Rush itself shows none
- [x] 8.3 `./gradlew check`
