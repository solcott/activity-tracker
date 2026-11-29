# Spec Delta

## MODIFIED Requirements

### Requirement: Region presets fetch an import's inputs
The repository SHALL keep a preset for each importable region, naming its OpenStreetMap extract, its bounding box, the agency datasets and mapped datasets (`segments/trail-datasets`) that cover it and its language. Fetching a region SHALL download the extract, filtered to the features the importer reads, each named agency's trails and mapped dataset's features that touch the box, and the terrain tiles covering the box. Importing a region by its id alone SHALL fetch its inputs and then extract (with that terrain), stage, publish and refine it.

#### Scenario: Import Utah by name
- **WHEN** an operator runs the import script with only `us-utah`
- **THEN** it fetches Utah's OpenStreetMap extract, its Forest Service, Park Service and BLM trails, Draper City's trails and the terrain tiles over its box, and then extracts with that terrain, stages, publishes and refines `us-utah`

#### Scenario: Extract unchanged
- **WHEN** an operator fetches a region again and Geofabrik's extract hasn't changed
- **THEN** the extract isn't downloaded again

#### Scenario: Terrain already fetched
- **WHEN** an operator fetches a region again and its terrain tiles are already on disk
- **THEN** no tile is downloaded again

#### Scenario: Failed download
- **WHEN** an agency's download fails partway
- **THEN** the fetch stops with an error, the import doesn't run, and no partial dataset is left where the import reads it

#### Scenario: Unknown region
- **WHEN** an operator runs the import script with only a region id that has no preset
- **THEN** it stops and says the region needs a preset or input files

#### Scenario: Missing tool
- **WHEN** `osmium` or `ogr2ogr` isn't installed
- **THEN** the fetch stops before downloading anything and says which tool to install

### Requirement: A published segment carries its candidate's data
A segment the importer publishes SHALL be a `feed.segment` in the service account's repo, keyed by the candidate's id. It SHALL hold the candidate's sport group, kind, name, line, source and licence, its attribution when it has one, `oneWay: true` when the candidate is one-way, and the candidate's trail attributes, as `importer.checkSegmentCandidates` returns them, in `trail` when it has any. It SHALL be indexed, matched and given a status like any other segment.

#### Scenario: Segment written
- **WHEN** `publish` publishes a ridden Vermont ride candidate named "Hogback Trail"
- **THEN** the service account's repo holds a `feed.segment` under the candidate's id, named "Hogback Trail", with sport `ride`, the candidate's line, `source` `osm` and `license` `ODbL-1.0`

#### Scenario: Agency segment written
- **WHEN** `publish` publishes a ridden candidate from the Forest Service's trails
- **THEN** its `feed.segment` has `source` `agency`, `license` `CC0-1.0` and the attribution "USDA Forest Service"

#### Scenario: Turns active from past rides
- **WHEN** the AppView indexes a segment published from a candidate that three athletes rode
- **THEN** once the matcher has run, those athletes have efforts on it and it is `active`

#### Scenario: Lift written
- **WHEN** `publish` publishes a ridden lift candidate named "Summit Quad"
- **THEN** its `feed.segment` has sport `alpine`, kind `lift` and the name "Summit Quad"

#### Scenario: One-way segment written
- **WHEN** `publish` publishes the one-way `ride` candidate "Clarks"
- **THEN** its `feed.segment` holds `oneWay: true`, and the `run` and `hike` segments published from the trail's two-way candidates don't

#### Scenario: Segment written with trail attributes
- **WHEN** `publish` publishes a candidate whose check returns `surfaces` of 100% `gravel` and `dog: leashed`
- **THEN** its `feed.segment` holds a `trail` with those attributes

#### Scenario: Segment written without trail attributes
- **WHEN** `publish` publishes a candidate whose check returns no trail attributes
- **THEN** its `feed.segment` has no `trail`

#### Scenario: Mapped dataset segment written
- **WHEN** `publish` publishes a ridden candidate from Draper City's trails
- **THEN** its `feed.segment` has `source` `agency`, `license` `CC-BY-4.0` and the attribution "Draper City GIS Division"
