# sites/site-import Specification

## Purpose

How the segment importer seeds dive sites from OpenStreetMap: which features qualify, how they are keyed, and how they are published without doubling existing sites.

## Requirements

### Requirement: Named OSM dive sites are extracted
`extract-sites` SHALL read an OSM extract and write a sites file with one entry per named node, way or relation tagged `sport=scuba_diving` or `sport=free_diving` that isn't a shop, amenity, club, building or healthcare facility, and whose name has none of the words center, centre, platform, training, school or chamber (facilities mapped with the sport tag alone; a site named for a resort or a jetty is kept). Each entry SHALL have kind `dive`, `source` `osm` and `license` `ODbL-1.0`.

#### Scenario: Dive shop
- **WHEN** a node is tagged `shop=scuba_diving`
- **THEN** it gives no site

#### Scenario: Facility named as such
- **WHEN** a node tagged only `sport=free_diving` is named "Free diving platform", 32 m from a node named "Blue Hole"
- **THEN** the platform gives no site, and Blue Hole does

### Requirement: Extracted sites are placed and sized
`extract-sites` SHALL place a way or relation at its centroid, and give each entry a radius from what the element is, the first that applies: for a way or relation, its farthest known point from the centroid plus 50 m, between 100 m and 500 m; for a wreck (`historic`, `seamark:type` or `scuba_diving:type` `wreck`), 100 m; for a reef or wall (`natural=reef`, `scuba_diving:type` `reef` or `wall`), 200 m; otherwise 150 m.

#### Scenario: Wreck site node
- **WHEN** an extract has a node tagged `sport=scuba_diving` named "SS Thistlegorm"
- **THEN** the sites file holds it at the node's position with a 100 m radius, as a wreck

#### Scenario: Mapped reef outline
- **WHEN** a reef is mapped as a way whose farthest node is 222 m from its centroid
- **THEN** its site has a 272 m radius

### Requirement: Site ids are stable
An extracted site's id SHALL be derived only from its OSM element type and id, so re-extracting gives the same id while the element exists.

#### Scenario: Re-extract
- **WHEN** an operator extracts the same region from a newer extract
- **THEN** each unchanged site keeps its id

### Requirement: Only sites that duplicate nothing are published
`publish-sites` SHALL check the file's sites against live sites of their kind through `importer.checkSites`, in pages of up to 500, and publish as the importer account each one that duplicates nothing and has no record under its id, as a `feed.site` of its kind. It SHALL never change or delete a published site. Only the importer SHALL be able to make the check. A published site is `active` from indexing (`sites/site-records`), so search lists it before anyone dives it.

#### Scenario: Site already placed by divers
- **WHEN** an OSM site is 30 m from an athlete's active site
- **THEN** `publish-sites` doesn't publish it, and reports it as a duplicate

#### Scenario: Published site is searchable
- **WHEN** `publish-sites` publishes a site no diver has visited
- **THEN** `feed.searchSites` and `feed.searchSiteNames` list it to every viewer

#### Scenario: Run twice
- **WHEN** `publish-sites` runs again on the same file
- **THEN** it writes nothing new and changes no published site

### Requirement: A dive site not yet moved counts as published
`publish-sites` SHALL treat a `feed.diveSite` in the importer's repo under a site's id as a record under that id, so a site is never published twice across the move (`sites/site-moves`).

#### Scenario: Publish before move-sites
- **WHEN** the operator runs `publish-sites` before `move-sites`, for a file holding a site already published as a `feed.diveSite`
- **THEN** that site is reported as already published and nothing is written for it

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
