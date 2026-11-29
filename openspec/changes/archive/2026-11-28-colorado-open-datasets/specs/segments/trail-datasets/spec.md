# Spec Delta

## ADDED Requirements

### Requirement: Mapped datasets can come from a Socrata portal
A mapping's service SHALL be either an ArcGIS feature layer or a dataset on a Socrata open data portal, named by the portal's host and the dataset's id. A Socrata dataset SHALL be fetched as GeoJSON through the portal's resource API, paged in a fixed order until every row is read, and kept only where it passes the mapping's filter and touches the region's box.

#### Scenario: Jefferson County trails fetched
- **WHEN** an operator fetches `us-colorado`, whose preset names `us-co-jeffco-open-space` on `data.colorado.gov` as dataset `3ka2-m6zm`
- **THEN** the fetched dataset holds Jefferson County's open space trail lines in WGS 84

#### Scenario: More rows than a page
- **WHEN** a Socrata dataset holds 7,690 rows in the box and the fetch reads 1,000 per request
- **THEN** the fetched dataset holds all 7,690 rows, none twice

#### Scenario: Filtered rows
- **WHEN** Denver's mapping keeps only named rows whose trail class is Regional, Mountain, Minor, Minor Trail or Neighborhood
- **THEN** the fetched dataset holds no sidewalk, park circulation or ramp row

#### Scenario: Link-only dataset
- **WHEN** a mapping names a Socrata dataset that is only a link to another page, with no rows
- **THEN** fetching it stops with an error saying the dataset has no features, and nothing is left where the import reads it

### Requirement: A mapped field gives a width
A mapping MAY name a field whose number is the trail's width, in metres, centimetres or feet as the mapping states (metres when it states none). A blank or a value that isn't a positive width SHALL give no width. A mapped width SHALL combine and merge with OSM's as every other width does.

#### Scenario: Width in feet
- **WHEN** a mapping reads width from `width_ft` in feet, and a feature has `width_ft` `12.0`
- **THEN** it counts as 366 cm wide

#### Scenario: Unit on another attribute
- **WHEN** a mapping gives a unit for its `surface` attribute
- **THEN** the importer stops naming the file and saying only `width` takes a unit

### Requirement: A Socrata service names its portal and dataset
A Socrata service SHALL name the portal's host and the dataset's four-by-four id (such as `3ka2-m6zm`), and an ArcGIS service its layer's URL. The importer and the fetch script SHALL refuse a mapping whose service lacks these, or names another type.

#### Scenario: Malformed dataset id
- **WHEN** a mapping's Socrata service names the dataset `3ka2m6zm`
- **THEN** the importer stops naming the file and saying the dataset id isn't a Socrata id

### Requirement: The probe describes a Socrata dataset
The probe SHALL also accept a Socrata dataset by portal host and id, and print its columns with their types, its row count, its distinct values for columns with few of them, and its stated licence and attribution.

#### Scenario: Probe Denver's trails
- **WHEN** an operator probes `data.colorado.gov` dataset `hmjx-udkf`
- **THEN** it prints `surface_ty` with values such as Concrete, Crusher Fines and Natural Surface, the count of 7,690 rows, and the Open Data Commons Attribution License with the attribution "City and county of Denver"

### Requirement: Jefferson County's uses come from its user type
`us-co-jeffco-open-space` SHALL open a named trail by its `user_type`: Multi Use to `ride`, `run` and `hike`; Hiker Only and No Bikes to `run` and `hike`, closing it to `ride`; Bikes Only to `ride`, closing it to `run` and `hike`.

#### Scenario: Hikers only
- **WHEN** a Jefferson County trail's `user_type` is Hiker Only, and an OSM `ride` candidate follows it
- **THEN** it gives `run` and `hike` candidates, and the OSM `ride` candidate is left out

#### Scenario: Multi-use
- **WHEN** the Sleepy S Trail in Elk Meadow Park has `user_type` Multi Use
- **THEN** it is a trail for `ride`, `run` and `hike`

### Requirement: Denver's trails open by their class
`us-co-denver-trails` SHALL open named Regional trails to `ride`, `run` and `hike`, and named Mountain, Minor (published as both Minor and Minor Trail) and Neighborhood trails to `run` and `hike`, closing nothing.

#### Scenario: Red Rocks trail
- **WHEN** Denver's Trading Post trail at Red Rocks is a named Mountain trail of Natural Surface
- **THEN** it is a trail for `run` and `hike`, counted as `dirt`

#### Scenario: Unnamed park path
- **WHEN** a Denver row is a Park Circulation path with no trail name
- **THEN** it gives no candidate

### Requirement: Denver's trails give surface, width and operator
`us-co-denver-trails` SHALL give surface from `surface_ty` (Concrete, Asphalt, Porous Concrete and Brick as `paved`; Crusher Fines as `compacted`; Gravel as `gravel`; Natural Surface as `dirt`; Stone as `rock`; Wood Decking and Decking as `wood`), width from `width_ft` in feet, and the operator from `jurisdicti` (City & County of Denver as "City and County of Denver", and the counties as written).

#### Scenario: Greenway width
- **WHEN** a named Denver Minor trail has `width_ft` `10.0` and `surface_ty` Concrete
- **THEN** it is a trail for `run` and `hike`, counted as `paved` and 305 cm wide

#### Scenario: Outside Denver
- **WHEN** a Denver trail's `jurisdicti` is Outside Denver
- **THEN** it gives no operator

### Requirement: COTREX is not imported
The importer SHALL have no mapping for COTREX while Colorado Parks and Wildlife states no licence for it, and the licence gate SHALL refuse one that names its layer without an allowed licence.

#### Scenario: COTREX mapping without a licence
- **WHEN** a mapping names COTREX's trails layer with the licence `none`
- **THEN** fetching it stops with an error saying the dataset isn't openly licensed
