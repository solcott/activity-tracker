# Design

## Context

See proposal.md for why; see specs for the requirements. Today:
- Published segments are keyed by candidate id, but neither the records nor the AppView keep the agency features a candidate followed. `agencyFeatures` lives only in the candidates file, and staged candidates are replaced on every run.
- Many Corner Canyon segments were published from OSM candidates before any Draper data existed. Draper candidates will dedup against them and never be published.
- So a key-to-segment link built only from Draper candidates would miss the trails that matter most.
- The AppView already runs background work from one queue (`segment_match_jobs`, `SegmentMatcher`), reads optional directories from env (`TERRAIN_TILES_DIR`), and makes outbound requests through `Outbound`.

## Goals / Non-Goals

**Goals:**
- A live status for any importer segment or path, whatever its line's source, from one polite poll per dataset.
- Never show a stale or guessed closure.

**Non-Goals:**
- Statuses from non-mapped agencies. USFS, NPS and BLM publish no live field.
- Push notifications on closure.
- History of statuses beyond the current state and its start.
- Athletes' own segments.

## Decisions

### Features travel on the records, computed by proximity in the importer
- At extract, the importer tests every candidate and path against every mapped line, using the closure filter's existing "lies along" test (sampled within `NEAR_M`, `SegmentCells` index), and lists the matches as `<dataset>:<key>`.
- `publish`, `refine` and `publish-paths` write them as `features` on `feed.segment` and `feed.path`. `refine` already rewrites published segments' lines, names, one-way, climb and trail attributes, so already-published OSM segments gain Draper features on the next refine.
- The AppView indexes `features` only from `SEGMENT_IMPORTER_DID` records into `record_features(uri, feature)`.
- Rejected:
  - **AppView-side geometry matching on every poll:** heavy, and it duplicates the importer's tested closure logic.
  - **Linking through staged candidates:** they're replaced per run and miss OSM-sourced segments.
  - **Writing status into records:** the AppView never writes repos, and status changes hourly.

### The AppView polls; the importer doesn't
Status must stay fresh between imports, so the poller is an AppView loop:
- **Config:** `TRAIL_DATASETS_DIR` points at a copy of `scripts/segment-datasets/` (baked into the image, like terrain tiles mounted from disk). Only mappings with a `status` block are polled, and only if their licence passes the same allow-list.
- **Requests:** `<layer>/query?where=1=1&outFields=<key>,<status>&returnGeometry=false&f=json`, paged by `resultOffset`, through `Outbound`, with a timeout and a descriptive User-Agent with no personal details.
- **Scheduling:**
  - Each dataset has a due time in `official_status_datasets(id, next_due_at, last_success_at, failures)`.
  - The loop wakes once a minute and polls due datasets one at a time. On failure, the next due time doubles up to 4 intervals.
  - This lives in its own table, not `segment_match_jobs`, whose rows are per subject and retried to give-up. A poll is periodic and never gives up.
- **Writes:** `official_feature_status(dataset, key, state, since, seen_at)`. A changed state resets `since`. Keys missing from a complete successful poll become `unknown`.

### Status is derived when a view is read
- `segmentView` and `pathView` join `record_features` with `official_feature_status` and `official_status_datasets`:
  - closed when any feature is closed
  - open when all are open
  - nothing when any dataset is stale (`now - last_success_at > 3 x interval`).
- Every viewer sees the same thing, so the result per record is cached briefly (`Caches`, for 1 minute).
- Rejected: materialising per-segment status on every poll. It's cheap to derive, and materialising would add invalidation paths.
- A closure on any feature closes the whole segment, because riding a segment means riding its every stretch. "Open" needs every stretch known open, so `unknown` never reads as open or closed.

### Lexicon
- `feed.segment#features` and `feed.path#features`: optional arrays of strings of at most 128 characters, max 64 on a segment and 256 on a path, documented as honoured only for the importer's records.
- `feed.defs#officialStatus`: `{ state: "open"|"closed" (knownValues), since?: datetime, checkedAt: datetime, by: string (≤100 graphemes) }`, optional on `segmentView` and `pathView`.

### UI is designed with impeccable first
- Before writing any Compose or SwiftUI code for the Conditions card and Trail rows, run the `impeccable:impeccable` skill against `DESIGN.md` and the existing Conditions card. It settles:
  - how an official line sits above riders' tags
  - its icon and colour next to the riders' Closed lead
  - the "since" wording
  - the empty card with only an official status.
- Record its decisions in this section.
- After implementation, run its critique on Android, desktop, web and iOS screenshots, then update the screenshot references and iOS snapshots.

## Risks / Trade-offs

- [The city forgets to reopen a trail] → We show what the authority says, credited to it. Riders' newer reports still show beneath the official status.
- [A feature's line moves and proximity no longer matches] → The next import's refine updates `features`. In between, the old key still points at the right trail.
- [Draper's layer is renamed or fields change] → Polls fail and the status goes stale, then hidden. Failures are logged with the dataset id, and the admin site can list `official_status_datasets` (follow-up).
- [Load on a small city server] → One request (or a few pages) per interval, with no geometry: about 180 rows every 15 minutes for Draper.
- [Proximity false positive: a parallel road within `NEAR_M`] → Same tolerance and sampling as closures, which already must avoid this. Only mapped features are tested.

## Migration Plan

1. Release the lexicon fields and the AppView indexing and poller (with no `TRAIL_DATASETS_DIR` it polls nothing).
2. Set `TRAIL_DATASETS_DIR`.
3. Run an import of `us-utah` with Draper, then `refine` and `publish-paths`, to write `features`.

Rollback: unset `TRAIL_DATASETS_DIR`. Views carry no status and the records' `features` are inert.
