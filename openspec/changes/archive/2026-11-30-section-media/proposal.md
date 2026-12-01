# Proposal

## Why

`fold-named-trail-paths` now folds Draper's Limelight Trail into Rush Trail's "Limelight" section, so Limelight no longer has a page of its own. Draper's description and photo of Limelight describe only that section, not all of Rush, so they no longer reach the whole trail either. As a result, the official text and photo of every trail that folds into a section are gone from the app. A rider looking at Rush's Limelight section should still read "downhill only, often open when other trails are closed" and see Draper's photo of it.

## What Changes

- A trail path's **section** (`feed.path#section`) gains an optional **`description`** (`#officialText`) and **`photo`** (`#officialPhoto`), each with its own attribution and licence, and cleaned and hosted exactly like a path's (`segments/path-media`).
- Extract gives a section the media of the agency path that folds into it by name (`segments/path-import`, "An absorbed agency trail's candidates join its section"). This is the media that path would have had on its own page. The paths file carries it per section, as a URL plus credit, and `PATHS_VERSION` moves to 9.
- `publish-paths` uploads, reuses (by CID) and removes section photos the same way it does path photos, and rewrites a path when a section's description or photo changes.
- The AppView indexes section media with the section, serves it on `getPath`'s `sectionView`, and serves section photos through `/img` like path photos.
- On the Trail page, an expanded section shows its photo and description above its rows, credited the same way the trail's own are. Tapping the photo opens the photo viewer with it first. iOS draws this natively. A section without media looks as it does today.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `segments/path-media`: sections can carry a description and photo; where they come from, how they're published and served.
- `segments/path-import`: a section that an agency path folds into takes that path's media.
- `segments/path-page`: an expanded section shows its media.

## Impact

- `lexicons`: `feed.path#section` gains `description` and `photo`; `feed.getPath#sectionView` gains `description` and `photo` (`feed.defs#officialTextView`, `#officialPhotoView`). Also the `core/lexicon` mirror.
- `server/segment-importer`:
  - `PathFolds.sectionJoins` carries the absorbed path's media
  - `PathEntry` gains section media (URL form)
  - `PATHS_VERSION` 9
  - `publish-paths` (`PathMedia`) plans and uploads per section
- `server/appview`:
  - a Flyway migration adding a `path_section_media` table (path, section order, text, credit, photo CID, alt, aspect)
  - `PathSectionIndex` writes it
  - `getPath` serves it
  - `BlobRedirects` serves section photo CIDs
- UI, Compose (`feature/segment` api/presenter/ui, `:app-fixtures`) and SwiftUI (`PathPage.swift`): the section body. Designed with `impeccable:impeccable` against `DESIGN.md` before UI code, and critiqued on both shells' screenshots after. Android screenshot references and iOS snapshots are updated.
- No new strings beyond an accessibility label, and those go through `generateIosResources`.
