# Proposal

## Why

Draper City publishes a paragraph and a photo for each of its trails, under CC BY 4.0. Those are the first things a rider wants on a Trail page they've never visited, and OpenStreetMap rarely has either. Since the licence covers them, we can carry them. They have to come in safely, though: as plain text, and as a photo we host, never a hot-link to the city's server.

## What Changes

- A mapped dataset (`segment-dataset-mappings`) MAY name a description field and a photo URL field, used only when its mapping opts into media (`media: true`).
- `feed.path` gains an optional **`description`**: plain text of at most 3,000 graphemes, with HTML stripped and whitespace tidied, carrying its own attribution and licence.
- `feed.path` gains an optional **`photo`**: an image blob in the importer's repo, with alt text, aspect ratio, attribution and licence. The importer downloads it from the dataset's URL, re-encodes it without metadata within the size limit activity images use, and never puts the source URL in a record.
- An OSM path that absorbs an agency path (`path-import`) takes that path's description and photo, each still credited to its own source.
- `publish-paths` writes them and refreshes them, removing them when the source drops them.
- Path views serve the description and the photo, which goes through `/img` like trail-report photos. `getTrailPhotos` for a trail lists the official photo first, marked official and credited.
- The Trail page shows the description, folded after a few lines, and the photo at its head, each with its credit. iOS draws them natively.

## Capabilities

### New Capabilities
- `segments/path-media`: a path's official description and photo: where they come from, how they're cleaned and stored, what they're credited with, and how they're served.

### Modified Capabilities
- `segments/path-page`: the Trail page shows the description and the photo.
- `segments/trail-reports`: a trail's photo list starts with its official photo.

## Impact

- **Depends on** `segment-dataset-mappings`.
- `server/segment-importer`:
  - mapping fields for description, photo and `media`
  - HTML-to-text cleaning
  - photo download, re-encoding and blob upload in `publish-paths`.
- `lexicons`: `feed.path#description` and `#photo` (`feed.path#officialText`, `#officialPhoto`), `pathView`, and `getTrailPhotos` items gaining `official` and `credit`; the `core/lexicon` mirror.
- `server/appview`: indexing the fields (the blob ref, not the bytes), serving the photo through `/img`, and `getTrailPhotos` ordering.
- UI on Compose and SwiftUI: the description block and the photo on the Trail page and in the photo viewer. They are designed with the `impeccable:impeccable` skill against `DESIGN.md` before any UI code, and critiqued with it on both shells' screenshots afterwards. Android screenshot references and iOS snapshots are updated.
- `iosApp` strings through `generateIosResources`.
