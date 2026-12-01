# Spec Delta

## MODIFIED Requirements

### Requirement: Trail attributes record their sources
`feed.defs#trailAttributes` SHALL accept an optional `sources` object, naming for any attribute it holds where it came from: `osm`, `usfs`, `nps`, `blm`, or `local` for a mapped dataset (`segments/trail-datasets`), whose own name the record's attribution gives. The importer SHALL fill it for each attribute it writes with the source whose ways or features give that attribute along the most of the line. The candidates and paths file formats SHALL carry it, and their versions SHALL go up.

#### Scenario: Mixed sources
- **WHEN** a candidate's surface comes from 1.2 km of Forest Service features and 0.3 km of OSM ways
- **THEN** its `sources` give `usfs` for surface

#### Scenario: Old record
- **WHEN** a segment's `trail` has no `sources`
- **THEN** it is served as before, its details' sources being `imported`

#### Scenario: Mapped dataset source
- **WHEN** a candidate's dog rule comes from Draper City's trails
- **THEN** its `sources` give `local` for dog, and the Segment page names the source "Local trail data"
