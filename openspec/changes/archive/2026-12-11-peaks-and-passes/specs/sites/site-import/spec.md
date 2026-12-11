# Spec Delta

## ADDED Requirements

### Requirement: Named OSM peaks are extracted as summits
`extract-sites` SHALL write a `summit` entry for each named node tagged `natural=peak` or `natural=volcano`, at the node's position with a 30 m radius, `source` `osm` and `license` `ODbL-1.0`. An unnamed peak SHALL give no entry.

#### Scenario: Named peak
- **WHEN** an extract has a node tagged `natural=peak` named "Mount Timpanogos"
- **THEN** the sites file holds a `summit` at the node with a 30 m radius

#### Scenario: Unnamed peak
- **WHEN** a node is tagged `natural=peak` with no name
- **THEN** it gives no entry

### Requirement: Named OSM passes are extracted
`extract-sites` SHALL write a `pass` entry, with a 30 m radius, for each named node tagged `mountain_pass=yes`, and for each named node tagged `natural=saddle` that lies on a way tagged `highway`. Other saddles SHALL give no entry.

#### Scenario: Road pass
- **WHEN** a node on a road is tagged `mountain_pass=yes` and named "Guardsman Pass"
- **THEN** the sites file holds a `pass` there

#### Scenario: Saddle on a trail
- **WHEN** a named `natural=saddle` node lies on a way tagged `highway=path`
- **THEN** it gives a `pass`

#### Scenario: Saddle off every path
- **WHEN** a named `natural=saddle` node lies on no `highway` way
- **THEN** it gives no entry

### Requirement: Summits and passes keep their elevation
An extracted summit or pass SHALL carry its elevation in whole metres when the source gives one (OSM `ele`, read as metres, rounded; a value that isn't a number is left out), and `publish-sites` SHALL write it on the `feed.site`. A site of another kind SHALL carry none.

#### Scenario: Decimal elevation
- **WHEN** a peak is tagged `ele=3582.4`
- **THEN** its summit has elevation 3582

#### Scenario: Elevation in feet
- **WHEN** a peak is tagged `ele=11749 ft`
- **THEN** its summit has no elevation

### Requirement: USGS GNIS summits fill in US peaks
`extract-sites` SHALL, when given a USGS GNIS Domestic Names file, add a `summit` entry for each named feature of class Summit that no OSM summit in the same file lies within 100 m of, with `source` `agency`, `license` `CC0-1.0` (US public domain) and attribution "U.S. Geological Survey, Geographic Names Information System", its elevation when GNIS gives one. A region preset SHALL name the GNIS file when its region is in the US.

#### Scenario: Peak OSM lacks
- **WHEN** GNIS lists a summit 2 km from any OSM peak
- **THEN** the sites file holds it as an `agency` summit credited to the USGS

#### Scenario: Peak OSM has
- **WHEN** GNIS lists a summit 40 m from an OSM peak of the same name
- **THEN** only the OSM summit is in the file

### Requirement: GNIS ids are stable
A GNIS summit's id SHALL be derived only from its GNIS feature id, so re-extracting gives the same id while the feature exists.

#### Scenario: Re-extract with a newer GNIS file
- **WHEN** an operator extracts a region again from a newer GNIS file
- **THEN** each unchanged GNIS summit keeps its id
