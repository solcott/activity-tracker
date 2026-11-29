# Proposal

## Why

After changes 1–7 a trail can come from OSM, a federal agency, a city (Draper), a state layer (UGRC) or a county. Today which source wins is a fixed guess: agency candidates win segments, OSM wins paths, and change 3 sets precedence per attribute. Nothing tells an operator whether that guess is right for a given dataset, or when a dataset has gone stale.

A source is rarely better at everything. A city is the authority on its own rules (bikes, dogs, closures) but may have coarse, simplified lines. OSM in a busy area is often traced from riders' GPS but has stale or missing rules. We already hold the evidence to tell the two apart: athletes' segment tracks, riders' corrections through trail-detail suggestions, and the overlap between sources. This change measures quality from that evidence and shows it to operators, so precedence and dataset choices rest on numbers.

## What Changes

- **Line fit.** When the matcher matches a segment track to a segment or candidate, it also records how far the track sits from the line along the matched stretch (a robust typical offset, in whole metres). The AppView keeps only aggregates per line and per dataset: the median of each athlete's median offset, and how many distinct athletes it is drawn from. No single track's offset is stored or served. An aggregate is shown only once it draws on at least `SEGMENT_ACTIVE_ATHLETES` distinct athletes, as with derived elevation.
- **Correction rate.** Per dataset, the share of its served trail details that riders have overturned through an adopted trail-detail suggestion, by detail (dog, horse, surface, difficulty...). It's drawn from adopted values only, never from who voted.
- **Agreement.** The importer reports, per pair of datasets, how often overlapping lines (change 3's shared-tread test) agree on each attribute they both give. It's written to the run's report and sent with the run to the AppView.
- **Completeness and freshness.** The importer reports each dataset's share of features with each mapped attribute, and the layer's last edit date (ArcGIS `editingInfo.lastEditDate`, and per-feature edit dates where a mapping names a field). For OSM it reports the median age of the ways it imported.
- **Line sanity.** The importer counts lines with too few points per km, sharp spikes (a turn back on itself between close points) and endpoints that miss a nearby junction, per dataset.
- **Operator scorecard.** The admin site's Segments page gains a Datasets view: one row per dataset (OSM, USFS, NPS, BLM and each mapped dataset) with line fit, correction rate, agreement, completeness, freshness and sanity counts, and the date of the run they came from. A dataset's row opens its worst lines by fit, linking to each segment.
- **Out of scope:** showing quality to athletes, and letting scores change precedence automatically. Both wait until operators have used the scorecard on real data. A later change can add a quiet line beside the credit ("Line matches riders' tracks"), designed with impeccable, and fit-based precedence for paths.

## Capabilities

### New Capabilities
- `segments/trail-data-quality`: what quality signals are measured for imported trail data (line fit, correction rate, agreement, completeness, freshness, line sanity), how each is computed, what is aggregated and kept, the athlete threshold before line fit is shown, and that no athlete's own track or vote can be read back from it.

### Modified Capabilities
- `segments/segment-track`: the AppView may also use matched segment tracks to compute aggregate line fit, under the same matching consent, and drops a track's contribution when the track goes.
- `segments/segment-import`: an import run reports agreement, completeness, freshness and line sanity per dataset, and sends that summary to the AppView with the run.
- `admin/segment-tools`: the Segments page gains the Datasets scorecard and each dataset's worst-fitting lines, showing only aggregates and segments the AppView would serve signed out.

## Impact

- **AppView:** the matcher records each match's distance on the effort or candidate ride itself, so every existing delete path drops it. A daily quality job (also triggered when efforts on an importer segment are deleted) rolls up line fit and correction rates into result tables that hold no athlete data. Plus a Flyway migration, a table mapping candidate ids to datasets, and an admin route for the scorecard.
- **Importer:** agreement, completeness, freshness and sanity reports in `extract`, and the run summary in `importer.finishSegmentCandidates` (an optional field, so a lexicon change to that procedure's input).
- **Lexicon:** an optional per-dataset quality summary on `importer.finishSegmentCandidates`. Nothing in public records: quality is AppView state, not repo data.
- **Admin site:** the Datasets view, built with impeccable like the rest of these changes' UI.
- **Privacy:** line fit is drawn from private tracks, so it follows the effort and elevation rules: consent-gated, aggregate-only, thresholded, and recomputed on deletion. It must never let someone infer that a given athlete rode a line.
- **Depends on:** `segment-dataset-mappings` (datasets exist) and `trail-attribute-conflation` (shared-tread test for agreement). Correction rate by difficulty needs `trail-difficulty`.
