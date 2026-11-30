## 1. Lexicon

- [x] 1.1 Add `feed.path#description` (`#officialText`) and `#photo` (`#officialPhoto`) to `lexicons/app/activitytracker/feed/path.json`
- [x] 1.2 Add `#officialTextView` and `#officialPhotoView`, `pathView.description` and `pathView.photo` to `feed/defs.json`, and the optional `official` output to `getTrailPhotos.json`
- [x] 1.3 Mirror them in `core/lexicon` (`PathRecord`, `PathView`, `GetTrailPhotos.Output`), with serialization tests

## 2. Importer: mapping and text

- [x] 2.1 `DatasetMapping`: `media`, `description` and `photo`, with the refusal of `media` without a field; `MappedRules.mediaOf`; tests
- [x] 2.2 `OfficialText.clean` using jsoup: tags stripped, entities decoded, paragraphs kept, the 3,000-grapheme cut at a sentence or word end; tests for the spec's scenarios
- [x] 2.3 Turn on media in Draper's mapping (`scripts/segment-datasets/us-ut-draper.json`) and the test mapping

## 3. Importer: extract

- [x] 3.1 `AgencyReader` collects each mapped feature's cleaned description and photo URL when its mapping opts in
- [x] 3.2 `PathEntry.description` and `.photo`, picked from the feature with the most length on the path; `PATHS_VERSION` 8
- [x] 3.3 `TrailPaths.folded` passes an absorbed agency path's media to the OSM path, each keeping its credit; tests

## 4. Importer: publish-paths

- [x] 4.1 `PathPhotos`: download (http(s), timeout, size cap), apply EXIF orientation, scale to 2000 px, re-encode as metadata-free JPEG within 2 MB, compute its CID; tests with fixture images (a JPEG with GPS EXIF, a rotated photo, an HTML page)
- [x] 4.2 `publishPaths` writes the description and photo: uploads only a changed photo (by CID), reuses the held blob ref, keeps the held photo when a download fails, and removes media the file no longer has; it reports failed photos in the summary; tests with a fake PDS
- [x] 4.3 Update the importer README and the CLAUDE.md command notes where they describe paths

## 5. AppView

- [x] 5.1 Migration `V82__path_media.sql` and the `Paths` columns
- [x] 5.2 `upsertPath` indexes the description and the photo's blob ref, alt, size and credit
- [x] 5.3 `/img`: `isServedPathPhoto` in `BlobRedirects`
- [x] 5.4 Path views carry `description` and `photo`; `getTrailPhotos` on a path returns `official` on its first page; the trail's photo count includes it; tests (H2)
- [x] 5.5 Update `.agents/rules/appview.md` with the path media bullet

## 6. UI design (impeccable)

- [x] 6.1 Run an impeccable design pass for the Trail page's photo, description and credits, and the official photo in the photo strip and viewer, on both shells; record it in design.md

## 7. Compose UI

- [x] 7.1 Contract: `PathContent` exposes the photo, description and credit texts; strings in `:ui-resources`; samples in `:app-fixtures`
- [x] 7.2 `PathUi`: the photo at the head with its credit, opening the viewer; the description folded to 4 lines with More/Less, only when it overflows
- [x] 7.3 Trail photos strip and viewer list the official photo first, credited
- [x] 7.4 Presenter and UI tests; Android screenshot references updated

## 8. iOS UI

- [x] 8.1 `generateIosResources` for the new strings
- [x] 8.2 `PathPage.swift`: the photo, description and credits drawn natively; the official photo first in the strip and viewer
- [x] 8.3 iOS snapshot tests updated; the app builds

## 9. Verify

- [x] 9.1 Run an impeccable critique on both shells' screenshots, and fix what it finds
- [x] 9.2 `lexicon-auditor` over the changed NSIDs
- [x] 9.3 Full `check` passes
