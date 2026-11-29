# Design

## Context

See proposal.md for why. Today:
- The matcher (`SegmentMatcher`) accepts a track on a segment when it stays within a corridor (`tolerance.corridorM`). It records the effort in `segment_efforts`, or the ride in `segment_candidate_riders` (`candidate_id`, `track_uri`, `author_did`) for a staged candidate. It doesn't keep how far inside the corridor the track ran.
- `deleteEfforts` is the one path that drops efforts and recomputes what depends on them (status, elevation). Candidate riders are dropped with their track.
- Candidates carry `source` (`osm`, `agency`) and `license`, not which dataset they came from. The importer publishes a candidate as a `feed.segment` whose record key is the candidate id (`Refine.kt` relies on this). Restaging a region replaces its `segment_candidates` rows.
- The admin site's Segments page (`admin/SegmentsPage.kt`) already lists importer runs by region, never rider counts.
- Trail details carry their source per detail, and adopted community values live in `segments.trail_community`.

## Goals / Non-Goals

**Goals:**
- Measure fit from data the matcher already computes, with no extra pass over tracks.
- Keep every private input behind the rules efforts already follow: consent, aggregate-only, threshold, recompute on delete.
- Keep the importer-side measures in the importer, where all datasets are in memory at once.

**Non-Goals:**
- Head-to-head fit of two datasets on the same tread. Dedup leaves one candidate per stretch, so fit compares datasets across their own lines. Comparing Draper's and OSM's line on one trail would mean matching tracks against lines nobody publishes; it waits for fit-based precedence.
- Weighting or combining the measures into one score.
- Historical trends. The scorecard shows the current values and the latest report's date.

## Decisions

### Distance is stored on the effort and the ride, aggregated on read
- Add a nullable `fit_m SMALLINT` to `segment_efforts` and `segment_candidate_riders`. The matcher already walks the track's points against the line to test the corridor; it takes their median distance along the matched stretch and rounds it.
- Because the distance lives on the effort row, every existing delete path (`deleteEfforts`, matching off, activity deleted, track re-trimmed) drops it with no new code. That's the main reason to put it there rather than in a separate table.
- Only importer segments (author is `SEGMENT_IMPORTER_DID`) get a value. Athletes' segments leave it null, so nothing new is derived from them.
- Rejected: a per-line running aggregate. It can't remove one athlete's contribution on delete without keeping their values anyway.

### Line and dataset fits are computed by a daily quality job
- A `quality` job on the existing job queue computes, per line, the median of per-athlete medians where distinct athletes ≥ `SEGMENT_ACTIVE_ATHLETES`, then per dataset the median of line fits. It writes `segment_line_fits (line_id, dataset, fit_m)` and `dataset_quality (dataset, fit_m, fitted_lines, unfitted_lines, corrections JSON, computed_at)`.
- Those tables hold no athlete ids or counts, only results above the threshold, so the admin page reads them directly.
- A line dropping below the threshold after a delete loses its row on the next job run. The spec asks for recomputation on delete; the job also runs when `deleteEfforts` touches an importer segment, debounced per segment, so a fit doesn't outlive its athletes by a day.
- Rejected: computing in the admin request. The query spans every effort on every importer segment.

### Candidates name their dataset; the AppView keeps it per key
- Add an optional `dataset` (max 64, the mapping id rule) to `importer.defs#candidate`. `extract` sets it from `rules.kind` (`osm`, `usfs`, `nps`, `blm` or the mapping id).
- The AppView writes it to `segment_datasets (candidate_id PRIMARY KEY, dataset)` when staging, and never deletes those rows on restaging. An importer segment's dataset is the row for its record key. This keeps a published segment counted after its candidate leaves staging.
- Candidates from an older importer have no dataset. Their segments fall back to `osm` when `source` is `osm`, else `agency` (unknown), shown as its own row.

### Correction rate reads adopted values against importer sources
- For each importer segment with a dataset, for each detail, it counts a segment when the importer gave the value (source not `community`), and counts a correction when `trail_community` holds an adopted value for that detail that differs from the importer's.
- That needs the importer's value even after a community value replaces it in views. `segments` already keeps the record's `trailAttributes`, so the job compares the record's value with the adopted one.

### Importer measures go into a quality report file
- `extract` writes `<out>-quality.json` beside the candidates file: per dataset completeness, freshness and suspect counts, and per dataset pair agreement. It's built in the same pass that has every dataset loaded: `AgencyReader` for completeness and sanity, and `TrailAttributeCombiner` for agreement, using change 3's shared-tread test.
- Freshness:
  - ArcGIS: the fetch script saves the layer's `editingInfo.lastEditDate` from `?f=json` to `datasets/<id>.meta.json`, which `extract` reads. A mapping may name `editDate` for per-feature dates.
  - OSM: the way timestamps in the `.osm.pbf`. Geofabrik's public extracts keep timestamps (they drop user ids), so this works without the internal extracts.
- Suspect lines use the thresholds in the spec. Missed junctions use the existing `PointSnapper` cells: an end with no snapped neighbour but a point of another line within 10 m.
- `stage` reads the report if present and sends it as an optional `quality` object on `importer.finishSegmentCandidates`. The AppView stores it in `import_quality (region, revision, report JSON, finished_at)`, replacing the region's earlier row.
- Rejected: computing agreement in the AppView. It has only the winning candidates, not the overlapping source lines.

### The Datasets view is designed with impeccable
- The admin site is operator-facing, but it's still UI. Before building it, run the `impeccable:impeccable` skill against `DESIGN.md` (and the admin site's existing pages) for the table layout: which measures are columns, how a dataset with no fit reads, how agreement between many pairs fits without a matrix nobody reads.
- After building it, run its critique on screenshots of the view with Utah fixture data.

## Risks / Trade-offs

- [A low-fit dataset may just have harder terrain, such as canyons with poor GPS] → The scorecard shows fit with line counts, and the worst-lines list lets an operator see where it comes from. No automatic decision rests on it in this change.
- [Re-identification through small numbers] → Nothing below `SEGMENT_ACTIVE_ATHLETES` is stored in the result tables or shown, and no athlete count is shown at all, only line counts.
- [Riders' GPS is biased the same way, such as watches cutting corners] → Fit measures agreement with riders, not ground truth. The admin view labels it "Fit to riders' tracks", not accuracy.
- [The correction rate is slow to build] → It's shown with the number of segments it's drawn from, so a 0% from 3 segments reads as what it is.
- [A large report on `finishSegmentCandidates`] → The report is per dataset and per pair, not per line, so it's a few kilobytes. It's capped at 256 KB and refused above that, and the run still finishes.

## Migration Plan

- A Flyway migration adds `fit_m` to `segment_efforts` and `segment_candidate_riders`, and creates `segment_datasets`, `segment_line_fits`, `dataset_quality` and `import_quality`. Existing efforts have null `fit_m`.
- Existing efforts gain distances only when rematched. The admin "Rematch segment" action covers spot checks. A one-off backfill job rematches importer segments' efforts in pages, run by an operator.
- The lexicon change is optional fields only (`dataset`, `quality`), so older importers keep working.
- Rollback: the new columns and tables are unused by every served view, so turning off the quality job and hiding the Datasets view is enough.

## Open Questions

- Whether the backfill should rematch every importer segment's efforts or only those in regions with mapped datasets. It changes only how long the backfill runs.
