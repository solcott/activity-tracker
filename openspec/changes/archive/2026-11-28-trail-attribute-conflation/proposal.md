# Proposal

## Why

Where OpenStreetMap already maps a trail well, as in Draper's Corner Canyon, a land manager's facts about it are lost. `extract` keeps the OSM path, and a segment's attributes come only from the ways or features its own line follows. So OSM-geometry segments never learn Draper's dog rule or owner. When the agency candidate wins dedup instead, it loses OSM's MTB scale and smoothness. Each source knows things the other doesn't, about the same tread.

## What Changes

- Where an agency or mapped-dataset line runs along OSM trail ways, each source's attributes also count along the other's matching stretches before attributes are combined. This works both ways: OSM candidates and paths get the dataset's dog, horse, wheelchair and operator, and agency candidates get OSM's MTB scales, smoothness, SAC scale and width.
- When both say something different about the same stretch, a fixed precedence decides:
  - the land manager's rule wins for dogs, horses, wheelchair access and operator
  - OSM wins for surface detail, smoothness, the MTB and SAC scales, width and visibility
  - for difficulty (once `trail-difficulty` lands) and trail class, the dataset counts only where OSM gives none.
- `sources` names the source whose stretches gave each attribute, so a Draper dog rule on an OSM segment reads `local`.
- Geometry, names, ids and dedup don't change. OSM keeps its line and name, and closures still work as today.
- **BREAKING (file format):** the candidates and paths file versions go up. `refine` and `publish-paths` refresh published segments' and paths' `trail` with the conflated attributes.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `segments/trail-attributes`: attributes combine over the ways a line covers and over agency or OSM lines running along them, with a precedence per attribute.
- `segments/path-import`: an OSM path kept in place of an agency path takes the agency's attributes by that precedence, not only the ones the OSM path lacks.

## Impact

- `server/segment-importer`: `TrailAttributeCombiner` and the stretches fed to it (`FactsAlong`), a shared along-line index (the sampling `ClosureFilter` already does), `Extract`/`Paths`/`CandidateCutter` call sites, and the file version constants.
- Run time: one more pass sampling each candidate and path against a cell index of the other source's lines.
- No lexicon, AppView or UI change. The Trail details rows already show any attribute and its source.
- Depends on `segment-dataset-mappings` (the `local` source and mapped datasets) to matter for Draper. It also works with the USFS, NPS and BLM data we already import.
