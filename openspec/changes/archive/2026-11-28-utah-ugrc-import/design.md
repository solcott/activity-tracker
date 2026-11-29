# Design

## Context

Mapped datasets (`segments/trail-datasets`) are JSON mapping files read by `DatasetMapping` and applied by `MappedRules`: per sport group, field-equals-value tables open or close a feature, and attribute tables give `WayFacts`. `AgencyReader` reads every agency and mapped dataset of a run into ways and closure lines, in the order the command line gives them; `scripts/segment-import.sh` passes a preset's `AGENCIES` first and then its `DATASETS`, in the order the preset lists them. `CandidateDedup` keeps an agency candidate over an OSM one, then prefers relations, whole trails, single-name trails and the lower id, so two agency candidates that duplicate each other are settled by those rules alone. `TrailPaths.folded` drops an agency path that one OSM path covers by `PathOverlap.IMPORTED_SHARE` (90%), but leaves two agency paths along one tread both standing.

Probing UGRC's Trails and Pathways layer (`scripts/segment-dataset-probe.sh`, November 2026): 48,116 polylines, item licence CC BY 4.0, credit "UGRC, WFRC", no coded-value domains, so values were read with `groupByFieldsForStatistics`:

- `Unique_ID` is a GUID on every row; `PrimaryName` is the name.
- `Status`: `EXISTING` 45,599, `PROPOSED` 989, `UNCERTAIN` 838, `UNOFFICIAL` 510, `CLOSED` 122, null 56, `Active` 2.
- `DesignatedUses`: `Multiuse`, `Pedestrian`, `Bike`, blank or null.
- `SurfaceType`: `Paved`, `Unpaved`, null. `HorseAllowed`: `Yes` 8,951, `No` 3, `es` 1, blank or null.
- `BikeDifficulty`: `Beginner`, `Beginer`, `Easy`, `Intermediate`, `Intermediata`, `Intermedaite`, `Advanced`, `Expert`, `nner`, blank or null. `HikeDifficulty`: the same less the misspellings of Intermediate and `nner`.
- `DataSource`: `OrbitalView` 17,564, null 9,833, `BLM` 3,495, `OSM [MMP]` 3,474, `TrailNFS_Centerline` 2,013, `USFS` 881, then counties, cities, resorts and foundations, many as comma lists (`OrbitalView, USFS`, `BLM, San Juan County`). Forest Service rows also appear as `USFS GIS`, `Forest Service`, `Forest Service [MMP]` and `Manti-La Sal National Forest`; a few rows name `Trailforks`, whose data isn't openly licensed.

Leaving out OSM, BLM, Forest Service, Trailforks and blank sources keeps 26,192 rows (24,513 `EXISTING`).

A parallel session (official-trail-status) edits `DatasetMapping`, the candidate and path entries and the format versions, so this change keeps its edits there small and touches neither entry format nor `IMPORTER_VERSION`/`PATHS_VERSION`: what's written per line doesn't change.

## Goals / Non-Goals

**Goals:**
- UGRC's local trails in `us-utah`, under CC BY 4.0, without any row that came from OSM (ODbL) or duplicates the federal agencies we already import.
- Mapping-file features that any dataset can use: values required before a group opens, and features left out by source.
- One precedence rule between datasets, in candidates and in paths: earlier in the preset wins.

**Non-Goals:**
- Leaving out Park Service rows (`NPS`, 127): our NPS candidates already win over UGRC's by precedence, and the proposal names only OSM, BLM and the Forest Service.
- `ADAAccessible`, `MotorizedAllowed`, `Class` and `OtherRestrictions`; they could map later.
- Changing how agency candidates beat OSM's, or how OSM paths absorb agency paths.

## Decisions

### Features left out by source: `exclude`, applied by the importer and by the fetch
A mapping gains `exclude`: per field, `blank: true` leaves out features whose field is missing or blank, and `containing` leaves out features whose field contains any listed text, ignoring case. UGRC's lists `OSM`, `BLM`, `USFS`, `TrailNFS`, `Forest Service`, `National Forest` and `Trailforks`, with `blank: true`. `AgencyReader` drops an excluded feature before anything else reads it, so it gives no candidate, path, closure or unmatched value, and counts it per dataset; extract reports "Left out N us-ut-ugrc features by their mapping". Substring matching because `DataSource` is free text with comma lists and suffixes (`OSM [MMP]`, `BLM Henry Mtns TMP`, `USFS GIS`); exact values would miss most. The probe found no false positive for these terms.

The mapping's `service.where` holds the same filter in ArcGIS SQL, so the fetch downloads only kept rows (about half the layer). The importer's `exclude` is the guarantee: a file fetched by hand or with an older where still can't carry OSM's lines. Deriving the where from `exclude` in the fetch script was rejected to keep `segment-fetch.sh` untouched (colorado-open-datasets edits it) and because the ArcGIS SQL dialect differs per service type.

### Required values: `require`, before any open table
A mapping gains `require`: field to the values it must hold, every listed field matching (ignoring case and spaces). `MappedRules.groupsOf` returns no group unless the feature meets them; `closedTo` ignores them, so UGRC's `CLOSED` rows (listed in `closed` for every group) still close OSM trails. Required fields join the unmatched report, so a new status value shows up there. UGRC requires `Status` `EXISTING`. An `open` table per group repeating `Status` was rejected: the tables match any listed field, not all.

### UGRC's tables
`open`: `ride` on `DesignatedUses` `Multiuse` or `Bike`; `run` and `hike` on `Multiuse` or `Pedestrian`. `closed`: every group on `Status` `CLOSED`. Attributes: surface `Paved` → `paved`, `Unpaved` → `dirt`; horse `Yes`/`No`; operator `OwnerSteward` as written; difficulty with `fields` `ride` → `BikeDifficulty`, `run` and `hike` → `HikeDifficulty`, values `Beginner`, `Beginer` and `Easy` → `easy`, `Intermediate`, `Intermediata`, `Intermedaite` → `moderate`, `Advanced` → `difficult`, `Expert` → `very_difficult`. Truncated values (`nner`, `es`) aren't guessed. Key `Unique_ID`, name `PrimaryName`.

### Dataset precedence: the order datasets are given, agencies first
`extract` builds a precedence list from its datasets: the agency kinds (`usfs`, `nps`, `blm`) in the order given, then mapped datasets in the order given. Agencies first holds the spec's "Forest Service over UGRC" whatever the command line order, and matches the preset, whose `AGENCIES` and `DATASETS` are separate lists. A candidate's dataset is the kind prefix of its first `agencyFeatures` entry.

- `CandidateDedup.dedup(candidates, precedence)` sorts by the dataset's rank right after agency-over-OSM, before the existing preferences. OSM candidates and datasets missing from the list rank last, so callers without a list (tests, OSM-only runs) behave as before.
- `TrailPaths.folded(paths, kinds, precedence)` folds into OSM first, as today. Then each surviving agency trail path that a surviving path of an earlier-ranked dataset covers by `IMPORTED_SHARE` is dropped, and its sport groups open the covering path; covers resolve transitively to the earliest path, since ranks strictly fall. The covering path keeps its own name, line, id, credit and attributes. `TrailPaths.of` knows each entry's kind from its trails' rules and passes it along.

Precedence needs each dataset's trails apart: `TrailBuilder.namedTrails` grouped ways by sport group and name alone, so lines of one name from two datasets that `AgencyReader` snaps together (as UGRC's copy of a Draper trail does) chained into one trail with mixed credit. Named trails are now chained per dataset (OSM counting as one), and `TrailPaths.of` groups families by dataset rather than source, so each dataset's trail and path stand on their own and precedence picks between them.

This changes which of two federal candidates survives when they duplicate (Forest Service over BLM now, by order, where before the relation/whole/id rules decided); the fixtures have no such pair, and the land manager listed first is as good a tiebreak as the lower id.

### Preset
`us-utah.conf` lists `DATASETS="us-ut-draper us-ut-ugrc"`, and its comment says datasets go most specific first because the earlier wins.

## Risks / Trade-offs

- [UGRC adds a new OSM-derived or federal source spelling] → the where and `exclude` miss it, since `DataSource` has no value table and so no unmatched report. Accepted: the terms cover every current spelling, and the README tells operators to recount `DataSource` before an import.
- [Substring false positive, e.g. a future source containing "osm"] → a legitimate row is left out. Low cost: it only loses a trail.
- [Precedence by dataset can keep a stretch over a whole trail] → a Draper stretch beats a whole UGRC trail that duplicates it. Accepted: duplicates are near-identical lines, so the choice is mostly the name and credit, where the city's own data is the better source.

## Migration Plan

None: no format version changes. The next `us-utah` import fetches UGRC and stages its candidates; the AppView's duplicate test keeps them from duplicating live segments.
