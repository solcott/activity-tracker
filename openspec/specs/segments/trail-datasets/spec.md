# segments/trail-datasets Specification

## Purpose

Lets the segment importer read public trail layers from cities, counties and states through a declarative mapping per dataset, so a new local source is a reviewed file rather than code, and only openly licensed data is ever imported.

## Requirements

### Requirement: A mapped dataset is described by a mapping file
Each mapped dataset SHALL have one mapping file in the repository, named by its dataset id (lower-case letters, digits and hyphens, such as `us-ut-draper`). The file SHALL give its title, the service it is fetched from, an optional filter on its features, its licence, its attribution of at most 100 graphemes, its key field, its name field, and the value tables of the following requirements.

#### Scenario: Draper's mapping
- **WHEN** an operator reads `us-ut-draper`'s mapping file
- **THEN** it names Draper City's trails layer, the licence `CC-BY-4.0`, the attribution "Draper City GIS Division", the key field `ID` and the name field `Name`

#### Scenario: Malformed mapping
- **WHEN** a mapping file lacks its licence, attribution, key field or name field
- **THEN** the importer stops naming the file and what it lacks, and writes nothing

### Requirement: Only openly licensed datasets are imported
A mapping's licence SHALL be one of `CC0-1.0`, `PDDL-1.0`, `public-domain`, `CC-BY-4.0` or `ODC-By-1.0`. The fetch script and the importer SHALL refuse a dataset with any other licence, or none, before fetching or reading it.

#### Scenario: Attribution licence
- **WHEN** an operator fetches `us-ut-draper`, licensed `CC-BY-4.0`
- **THEN** its features are fetched

#### Scenario: No licence
- **WHEN** a mapping names a layer published with only a disclaimer, and gives the licence `none`
- **THEN** fetching it stops with an error saying the dataset isn't openly licensed, and nothing is downloaded

#### Scenario: Non-commercial licence
- **WHEN** a mapping gives the licence `CC-BY-NC-4.0`
- **THEN** fetching and extracting it both refuse it

### Requirement: Mapped features qualify by their mapped uses
A mapping SHALL list, for each sport group, the field values that open a feature to it, such as `BikesAllowed = Yes` for `ride`. A feature SHALL be a trail for each group one of its values opens, when it has a name. A feature with no name or no open group SHALL give no candidate, but its line SHALL still close trails by the next requirement.

#### Scenario: Draper multi-use trail
- **WHEN** a Draper feature named "Oak Vista Trail" has `BikesAllowed` `Yes` and `HikingAllowed` `Yes`
- **THEN** it is a trail for `ride`, `run` and `hike`

#### Scenario: Draper foot path
- **WHEN** a Draper feature named "Lone Peak Summit" has `BikesAllowed` `No` and `HikingAllowed` `Yes`
- **THEN** it is a trail for `run` and `hike` only

### Requirement: Mapped features close trails to sport groups
A mapping SHALL list, for each sport group, the field values that close a feature to it, such as `BikesAllowed = No` for `ride`. Those closures SHALL leave out OSM candidates along the feature for that group, as an agency closure does. A value the mapping doesn't list SHALL close nothing.

#### Scenario: Bikes not allowed
- **WHEN** a Draper feature has `BikesAllowed` `No`, and an OSM `ride` candidate follows the same line
- **THEN** the OSM `ride` candidate is left out, and the run reports it under closures

#### Scenario: Unlisted value
- **WHEN** a Draper feature has `BikesAllowed` blank
- **THEN** it closes nothing to `ride`

### Requirement: Mapped fields give trail attributes
A mapping MAY give value tables for the trail attributes `surfaces`, `dog`, `horse`, `wheelchair`, `operator` and `website`, from field values to the attribute's own values, or name a field whose text is the operator or website as written. Values SHALL be matched ignoring case and surrounding spaces. A value the table doesn't list, and a blank, SHALL give no attribute.

#### Scenario: Draper dog rule
- **WHEN** Draper's mapping gives `DogsAllowed`: `On-Leash` as `leashed`, `Off-Leash` as `yes` and `No` as `no`, and a feature has `DogsAllowed` `On-Leash`
- **THEN** it counts as `dog: leashed`

#### Scenario: Draper surface
- **WHEN** Draper's mapping gives `Surface`: `Paved` as `paved` and `Unpaved` as `dirt`, and a feature has `Surface` `Unpaved`
- **THEN** it counts as 100% `dirt`

#### Scenario: Owner as operator
- **WHEN** Draper's mapping names `Owner` as the operator field, and a feature has `Owner` `Draper City`
- **THEN** it counts as operated by "Draper City"

#### Scenario: Unmapped value
- **WHEN** a feature has `EquestriansAllowed` `Seasonal`, which Draper's table doesn't list
- **THEN** it gives no `horse` attribute

### Requirement: Mapped fields give a difficulty
A mapping MAY give a difficulty table from field values to `easy`, `moderate`, `difficult` or `very_difficult`, read from one field for every sport group or from a field named per sport group. Values SHALL be matched ignoring case and surrounding spaces. A value the table doesn't list, and a blank, SHALL give no difficulty.

#### Scenario: One field for every group
- **WHEN** Draper's mapping reads `Difficulty` for every group, with `Easy`, `Moderate`, `Difficult` and `Very Difficult` as the four values, and a feature has `Difficulty` `Moderate`
- **THEN** its `ride`, `run` and `hike` candidates all count as `moderate`

#### Scenario: A field per group
- **WHEN** a mapping reads `BikeDifficulty` for `ride` and `HikeDifficulty` for `run` and `hike`, and a feature has `BikeDifficulty` `Expert` and `HikeDifficulty` `Intermediate`
- **THEN** its `ride` candidate counts as `very_difficult` and its `run` and `hike` candidates as `moderate`

#### Scenario: Misspelt value in the table
- **WHEN** a mapping's table lists `Beginer` as well as `Beginner` for `easy`, and a feature has `HikeDifficulty` `Beginer`
- **THEN** its `hike` candidate counts as `easy`

#### Scenario: No field for the group
- **WHEN** a mapping reads difficulty only for `ride`, and a feature gives a `hike` candidate
- **THEN** the `hike` candidate has no difficulty

### Requirement: A mapped feature's id is its key field
A mapped feature's stable id SHALL be its key field's value, and the features a candidate follows SHALL be named `<dataset id>:<key>`. A feature whose key field is blank SHALL be skipped and counted in the run's report.

#### Scenario: Draper key
- **WHEN** a candidate follows the Draper feature with `ID` `TC_7`
- **THEN** it names the feature `us-ut-draper:TC_7`

#### Scenario: No key
- **WHEN** a Draper feature has no `ID`
- **THEN** it gives no candidate, and the run reports it as skipped

### Requirement: Mapped datasets are fetched by the region's box
Fetching a region SHALL download each mapped dataset its preset names, keeping only features that pass the mapping's filter and touch the region's box, in WGS 84, paging through the service until every feature is read. A failed or partial download SHALL leave no dataset where the import reads it.

#### Scenario: More features than a page
- **WHEN** a layer holds 2,500 features in the box and serves at most 2,000 per request
- **THEN** the fetched dataset holds all 2,500

#### Scenario: Filtered rows
- **WHEN** a mapping's filter keeps only rows whose `Status` is `EXISTING`
- **THEN** the fetched dataset holds no row with another status

### Requirement: A probe describes a layer for a new mapping
The repository SHALL have a probe that, given a layer's URL, prints its fields with their types and coded values, its feature count, its geometry type, and its published licence and credit text, without writing anything into the repository.

#### Scenario: Probe Draper's layer
- **WHEN** an operator probes Draper City's trails layer
- **THEN** it prints `Difficulty` with its four coded values, the count of 180 features, polyline geometry, and the CC BY 4.0 licence text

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

### Requirement: A mapping may require values before any group opens
A mapping MAY list field values a feature SHALL hold before any of its open tables apply, such as `Status = EXISTING`. A feature without them SHALL be a trail for no group. Its closures SHALL still apply.

#### Scenario: Proposed trail
- **WHEN** UGRC's mapping requires `Status` `EXISTING`, and a feature has `Status` `PROPOSED` and `DesignatedUses` `Multiuse`
- **THEN** it gives no candidate

#### Scenario: Closed trail still closes
- **WHEN** a UGRC feature has `Status` `CLOSED`, which the mapping lists as closing every group, and an OSM `hike` candidate follows its line
- **THEN** it gives no candidate, and the OSM `hike` candidate is left out

### Requirement: A mapping may leave out features by a field's value
A mapping MAY list, per field, text that leaves a feature out when the field contains any of it, ignoring case, and whether a blank or missing field leaves it out. A left-out feature SHALL give no candidate, path, closure or unmatched value, and extract SHALL report how many features each dataset left out.

#### Scenario: Source copied from OpenStreetMap
- **WHEN** UGRC's mapping leaves out `DataSource` containing `OSM`, and a feature has `DataSource` `OSM [MMP]`, `Status` `CLOSED`
- **THEN** it gives no candidate and closes nothing, and extract reports "Left out 1 us-ut-ugrc features by their mapping"

#### Scenario: Blank source
- **WHEN** UGRC's mapping leaves out a blank `DataSource`, and a feature has `DataSource` ` `
- **THEN** it gives no candidate
