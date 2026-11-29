# Design

## Context

See proposal.md for why. Today a candidate's attributes come from `FactsAlong(facts, meters)` stretches built per edge of the trail it follows (`CandidateCutter.kt`), and a path's come from its ways (`Paths.kt`). `TrailAttributeCombiner.combine` then folds them by the per-attribute rules. A stretch knows only its own way's `WayFacts` (OSM tags, or an agency's fields through `AgencyRules.facts`).

`ClosureFilter` already answers "does this OSM line lie on that agency line". It resamples the line every 5 m (`SAMPLE_M`), keeps agency stretches in a `SegmentCells` cell index, and counts samples within 15 m (`NEAR_M`). Conflation needs the same along-test, in both directions, returning *which* line a sample lies on rather than a yes/no.

## Goals / Non-Goals

**Goals:**
- An OSM-geometry segment or path gets a land manager's access facts, and an agency-geometry one gets OSM's tread facts, wherever the two lines follow one tread.
- The result is deterministic for the same inputs, so `refine` rewrites only real changes.

**Non-Goals:**
- Changing geometry, names, candidate ids, dedup or closures.
- Conflating OSM with OSM, or one agency with another. Agencies rarely overlap, and when they do, dedup keeps one.
- Matching by name.

## Decisions

### Split stretches at the 5 m samples, and attach the other source's facts per sample
For each candidate and path, after its own stretches are built:
- Resample its line every 5 m, as `ClosureFilter` does.
- Look up each sample in a cell index of the *other* source's lines: agency and mapped lines for an OSM line, OSM trail ways for an agency line.
- Take the nearest line within 15 m, ties broken by lower way id.
- Runs of consecutive samples on the same other line that reach 50 m become "shared" sub-stretches. Shorter runs are discarded, which keeps crossings and junction approaches out.
- Each shared sub-stretch becomes a `FactsAlong` whose facts are `merge(own, other)` by precedence. The rest of the stretch keeps its own facts, so the lengths still sum to the line's.

The 15 m tolerance is the one `ClosureFilter` already proved against Utah data. The 50 m run matches `HARDEST_ALONG_M`.

Alternatives:
- *Snap agency features onto OSM ways and merge tags per way*: brittle where segmentation differs. Agency features split at mileposts while OSM splits at junctions.
- *Hausdorff match whole lines*: misses partial overlaps, such as a Draper trail that is half of an OSM route.
- *Replace OSM geometry with the dataset's*: loses OSM's finer switchbacks and its ids, which path and candidate ids depend on.

### Precedence is a static table in the combiner, not data in mappings
`WayFacts.merge(own, other)` picks per field by a fixed table: dataset first for dog, horse, wheelchair, operator; OSM first for surface, smoothness, scales, width, visibility, lit; OSM-else-dataset for trail class, grade, seasons, dates, website, and later difficulty.

The source tag rides along per field, so `sources` stays correct. A per-mapping precedence was rejected: it would let one dataset's file silently override OSM tread facts everywhere.

Settled against the code (`TrailAttributeCombiner`, `OsmFacts`, `MappedRules.facts`, `AgencyRules.facts`):
- "OSM first" and "OSM, else the dataset" behave alike per stretch (OSM's value when it gives one, else the dataset's), so the table has two kinds, `AGENCY_FIRST` and `OSM_FIRST`, kept per `TrailDetail`. The spec's split is wording only.
- `AGENCY_FIRST`: dog, horse, wheelchair, operator. Closures aren't facts: `ClosureFilter` keeps deciding them, unchanged.
- `OSM_FIRST`: everything else, including trail class, grade, season and website. `difficulty` joins as `OSM_FIRST` when `trail-difficulty` lands: one table entry and one line in `merge`.
- The season (seasonal, seasons, open dates) is one attribute, taken whole from one side, as `filledFrom` did, so OSM's `seasonal=yes` never pairs with an agency's dates.
- The merge is by source kind, not by whose line it is: the OSM way's facts and the agency way's facts merge the same way whether the stretch belongs to an OSM or an agency line.
- `WayFacts` gains per-detail sources (`detailSources`), read by `Line.sources` before the stretch's one `source`.
- A stretch's lent way is read for the same sport group as its own (`rules.facts(tags, group)`); a path's for the most open of its groups, as its own ways are.
- OSM lines indexed for agency trails are the ways `TrailTags` doesn't exclude (roads, closed access, steps) and aren't ski lifts, named or not, so an unnamed way under a dataset's trail still lends and a road beside it never does. They're indexed only in the cells agency ways reach, since only agency trails look them up.
- Runs are found once per trail, over its whole line, and each candidate takes its edges' pieces, so a trail's candidates and its path agree.

The combine rules (strictest dog, most-open horse, 25% coverage) then run unchanged over the merged stretches.

### One index per extract, built once
Two cell indexes are built after reading, one of agency and mapped lines and one of OSM trail ways. They're shared by the candidate and path passes. Cells are the `SegmentCells` grid already used for closures and dedup.

### Path-import's fill-in rule becomes this rule
`Paths.kt`'s "OSM path takes only the attributes it lacks from the agency path it replaced" is removed. The along-pass already brings the agency's facts onto the OSM path's ways, by precedence.

## Risks / Trade-offs

- [Parallel trails within 15 m, such as a paved path beside singletrack] → The 50 m run plus nearest-line choice usually picks the right one. Within 15 m for long distances they're usually the same corridor, where access rules agree. The run's report counts shared metres per dataset, so a region where this fires suspiciously often stands out.
- [Switchbacks drawn more coarsely by the agency] → Samples on a switchback's outer bends can fall more than 15 m from a coarse agency chord and break the run. That shortens a shared stretch but never lends wrong facts. A fixture tests a Corner Canyon switchback trail.
- [Stale agency facts override current OSM tags for access] → Deliberate: the land manager sets access rules. Riders can still correct through trail-detail suggestions, which beat imported values.
- [Run time] → One 5 m resample and cell lookup per candidate and path, the same order of work `ClosureFilter` already does for OSM candidates.

## Migration Plan

- Bump the candidates and paths file versions.
- Re-run `extract`, then `refine` (segments' `trail`, per "Refine keeps a segment's trail attributes current") and `publish-paths` (paths' `trail`) for each imported region. Efforts and ids stay.
- Rollback: an older importer re-extracts, and refine writes the old attributes back.
