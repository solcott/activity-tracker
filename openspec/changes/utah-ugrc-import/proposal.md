# Proposal

## Why

UGRC's Utah Trails and Pathways layer (CC BY 4.0, credit "UGRC, WFRC") maps 48,116 trails statewide. Thousands are digitised by counties, cities and OrbitalView, and many carry separate bike and hike difficulty, a designated use and horse access that OpenStreetMap lacks. About 3,500 of its rows are copied from OSM, and others from BLM and the Forest Service, so taking it whole would relicense OSM data and duplicate agency trails we already import.

## What Changes

- A mapped dataset `us-ut-ugrc` (`segments/trail-datasets`) for UGRC's layer:
  - key `Unique_ID`, name `PrimaryName`, licence `CC-BY-4.0`, attribution "UGRC, WFRC"
  - groups from `DesignatedUses`, surface from `SurfaceType`, horses from `HorseAllowed`, operator from `OwnerSteward`
  - difficulty from `BikeDifficulty` for `ride` and `HikeDifficulty` for `run` and `hike`.
- Rows whose `DataSource` names OpenStreetMap, BLM or the Forest Service, or is blank, are left out before extraction.
- Only `EXISTING` rows become trails. `CLOSED` rows close OSM trails along them. Proposed, uncertain and unofficial rows do neither.
- A mapping may require field values before any group opens (here `Status = EXISTING`).
- A region preset lists its datasets most specific first. Where two datasets' candidates or paths duplicate each other, the earlier one is kept, so Draper City's trails win over UGRC's in Draper.
- `us-utah` adds `us-ut-ugrc` after `us-ut-draper`.
- Depends on `segment-dataset-mappings` and `trail-difficulty`.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `segments/trail-datasets` (added by `segment-dataset-mappings`): a mapping may require values before any group opens.
- `segments/trail-candidates`: UGRC's rules, and dataset precedence when agency candidates duplicate each other.
- `segments/path-import`: dataset precedence between agency paths.
- `segments/segment-import`: the `us-utah` preset includes UGRC's trails, and presets order their datasets.

## Impact

- New `scripts/segment-datasets/us-ut-ugrc.json` and an updated `scripts/segment-regions/us-utah.conf`.
- `server/segment-importer`: the mapping's required values, dataset precedence in `CandidateDedup` and in path conflation.
- No lexicon, AppView or UI change beyond what changes 1 and 2 add. UGRC segments show the existing agency credit ("UGRC, WFRC", CC BY 4.0) and the `local` detail source.
