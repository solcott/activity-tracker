# Proposal

## Why

Some land managers publish whether each trail is open right now. Draper City's trail layer has a `Condition` field (Open, Closed, Not City Maintained) that the city updates as trails dry out or turn to mud: 12 of its trails were closed on 2026-11-28. Riders choosing where to go should see that official word next to the community trail reports, and it has to come live from the source. A one-time extract can't carry it.

## What Changes

- A mapped dataset (`segment-dataset-mappings`) MAY declare a **status field** and a table from its values to `open`, `closed` or `unknown`, plus a poll interval.
- The importer records, on every candidate and path, the **mapped features it lies along**, whatever its source, so an OSM segment in Corner Canyon still knows its Draper trail. `publish`, `refine` and `publish-paths` write these as `features` on the importer's `feed.segment` and `feed.path` records.
- The AppView **polls** each status-bearing dataset, asking only for each feature's key and status, at most once per interval and backing off on errors. It keeps each feature's current state and when it changed in an AppView table. It never writes a record.
- Segment and path views carry an **`officialStatus`** (`closed` or `open`, since when, when it was last checked, and who says so):
  - `closed` when any feature the record lies along is closed.
  - `open` only when all of them are open.
  - Nothing otherwise. `unknown` is never shown as closed.
  - Nothing at all once the dataset hasn't been read successfully for three intervals, so a dead feed never shows a stale "Closed".
- The Segment page's Conditions card and the Trail page show the official status ("Closed by Draper City", with since when) beside the riders' reports. An official closure leads the card.

## Capabilities

### New Capabilities
- `segments/official-trail-status`: the status declaration in a mapping, the AppView's polling, how a segment or path's status is derived and when it goes stale, and how it is served.

### Modified Capabilities
- `segments/trail-candidates`: a candidate lists the mapped features it lies along.
- `segments/segment-import`: published and refined segments carry those features.
- `segments/path-import`: paths carry the mapped features they lie along.
- `segments/trail-reports`: the Segment page's Conditions card shows an official status.
- `segments/path-page`: the Trail page shows its official status, and segment rows mark official closures.

## Impact

- **Depends on** `segment-dataset-mappings` (mapping files, the `--dataset` input).
- `server/segment-importer`: proximity of every candidate and path to mapped lines, the same test the closure filter uses; `features` on publish, refine and publish-paths.
- `lexicons`: `features` on `feed.segment` and `feed.path`, honoured only for the importer's records; `officialStatus` on `segmentView` and `pathView` in `feed/defs.json`; the `core/lexicon` mirror.
- `server/appview`:
  - a Flyway migration for `record_features` and `official_feature_status`
  - a status poller over `Outbound`, configured with `TRAIL_DATASETS_DIR`
  - indexing of `features`, and the view assembly.
- UI on Compose and SwiftUI: the official status in the Conditions card and on Trail rows. It is designed with the `impeccable:impeccable` skill against `DESIGN.md` before any UI code, and critiqued with it on both shells' screenshots afterwards. Android screenshot references and iOS snapshots are updated.
