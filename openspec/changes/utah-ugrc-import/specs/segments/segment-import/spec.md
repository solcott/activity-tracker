# Spec Delta

## MODIFIED Requirements

### Requirement: Region presets fetch an import's inputs
The repository SHALL keep a preset for each importable region, naming its OpenStreetMap extract, its bounding box, the agency datasets and mapped datasets (`segments/trail-datasets`) that cover it, most specific first, and its language. Fetching a region SHALL download the extract, filtered to the features the importer reads, each named agency's trails and mapped dataset's features that touch the box, and the terrain tiles covering the box. Importing a region by its id alone SHALL fetch its inputs and then extract (with that terrain), stage, publish and refine it.

#### Scenario: Import Utah by name
- **WHEN** an operator runs the import script with only `us-utah`
- **THEN** it fetches Utah's OpenStreetMap extract, its Forest Service, Park Service and BLM trails, Draper City's trails, UGRC's trails and the terrain tiles over its box, and then extracts with that terrain, stages, publishes and refines `us-utah`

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
