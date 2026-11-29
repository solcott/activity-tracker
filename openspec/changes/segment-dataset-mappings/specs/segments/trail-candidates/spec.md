# Spec Delta

## MODIFIED Requirements

### Requirement: Agency datasets are read as GeoJSON text sequences
The importer SHALL read each agency dataset as a GeoJSON text sequence of features in WGS 84, named with its kind: the Forest Service's National Forest System trails (`usfs`), the National Park Service's public trails (`nps`) or the Bureau of Land Management's public managed trails (`blm`), or a mapped dataset (`segments/trail-datasets`), named by its dataset id.

#### Scenario: Unknown kind
- **WHEN** an operator gives an agency dataset of a kind the importer doesn't know
- **THEN** the importer stops with its usage and writes nothing

#### Scenario: BLM dataset
- **WHEN** an operator extracts `us-utah` from a Geofabrik extract and BLM's managed trails for the same area
- **THEN** the candidates file holds BLM trail candidates with `source` `agency`, `license` `CC0-1.0` and the attribution "Bureau of Land Management"

#### Scenario: Mapped dataset
- **WHEN** an operator extracts `us-utah` with Draper City's trails as the mapped dataset `us-ut-draper`
- **THEN** the candidates file holds Draper trail candidates with `source` `agency`, `license` `CC-BY-4.0` and the attribution "Draper City GIS Division"

### Requirement: A candidate holds what a segment needs
Each candidate SHALL hold its id, region, sport group, kind, name, line, length in metres, source, licence, whether it is one-way, its climb when it has one (`uphill` or `downhill`), and its trail attributes when any are known (`segments/trail-attributes`). An OSM candidate SHALL have `source` `osm`, `license` `ODbL-1.0` and the ids of the OSM ways it follows. An agency candidate SHALL have `source` `agency`, the feature ids it follows, and its dataset's licence and attribution: `CC0-1.0` and its agency's name for the Forest Service, Park Service and BLM, and its mapping's for a mapped dataset. Its line SHALL be encoded as a `feed.segment` line is, stay within 1 m of the trail, and fit a `feed.segment` record.

#### Scenario: Candidate written
- **WHEN** an extract gives a candidate for a 2 km ride trail
- **THEN** its entry holds a line within 1 m of the trail, a length of about 2000 m, kind `run`, `source` `osm`, `license` `ODbL-1.0` and whether it is one-way

#### Scenario: Switchbacks kept
- **WHEN** an extract gives a candidate for a trail mapped with nodes about 2 m apart around switchbacks about 10 m wide
- **THEN** its line follows each switchback around its turn, rather than cutting across it

#### Scenario: Too long for a record at 1 m
- **WHEN** a trail's line within 1 m of it would not fit a `feed.segment` record
- **THEN** its candidate's line is coarser only as far as it needs to be to fit

#### Scenario: Forest Service candidate written
- **WHEN** the Forest Service's trails give a candidate for a 3 km hiking trail
- **THEN** its entry holds `source` `agency`, `license` `CC0-1.0`, the attribution "USDA Forest Service" and the feature ids it follows

#### Scenario: Lift candidate written
- **WHEN** an extract gives a candidate for a named chairlift
- **THEN** its entry holds sport group `alpine`, kind `lift`, `source` `osm` and the id of the chairlift's way

#### Scenario: Candidate with trail attributes
- **WHEN** an extract gives a candidate for a ride trail whose ways are all tagged `surface=gravel` and `mtb:scale=1`
- **THEN** its entry holds trail attributes with `surfaces` of 100% `gravel` and MTB scale 1

#### Scenario: Candidate with no attribute data
- **WHEN** an extract gives a candidate whose ways carry none of the tags trail attributes read
- **THEN** its entry holds no trail attributes

#### Scenario: Mapped dataset candidate written
- **WHEN** Draper City's trails give a candidate for the Oak Vista Trail
- **THEN** its entry holds `source` `agency`, `license` `CC-BY-4.0`, the attribution "Draper City GIS Division" and the feature id `us-ut-draper:TC_7`
