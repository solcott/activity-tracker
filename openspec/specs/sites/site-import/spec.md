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
`extract-sites` SHALL place a way or relation at its centroid. A dive site entry's radius SHALL follow the first rule that applies:
- a way or relation: its farthest known point from the centroid plus 50 m, within 100–500 m;
- a wreck (`historic`, `seamark:type` or `scuba_diving:type` `wreck`): 100 m;
- a cave or cavern: 100 m;
- a reef or wall (`natural=reef`, or `scuba_diving:type` `reef` or `wall`): 200 m;
- otherwise 150 m.

#### Scenario: Wreck site node
- **WHEN** an extract has a node tagged `sport=scuba_diving` named "SS Thistlegorm"
- **THEN** the sites file holds it at the node's position with a 100 m radius, as a wreck

#### Scenario: Mapped reef outline
- **WHEN** a reef is mapped as a way whose farthest node is 222 m from its centroid
- **THEN** its site has a 272 m radius

#### Scenario: Cave entrance node
- **WHEN** a node tagged `natural=cave_entrance` and `sport=scuba_diving` is named "Devil's Eye"
- **THEN** its site has a 100 m radius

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

### Requirement: NOAA charted wrecks fill in US dive sites
`extract-sites` SHALL, when given NOAA's charted wreck points (ENC Direct), add a dive site of kind `dive` for each named wreck that the filters keep, with `source` `agency`, `license` `CC0-1.0` (US public domain) and attribution "NOAA Office of Coast Survey, Electronic Navigational Charts".

#### Scenario: Named wreck OSM lacks
- **WHEN** NOAA charts a wreck named "Papoose" 3 km from any OSM dive site
- **THEN** the sites file holds a `dive` site named "Papoose" at its charted position, `agency`, credited to NOAA

### Requirement: A NOAA wreck is named by its chart name or a vessel in its note
A NOAA wreck SHALL take its chart name, or, when it has none, the vessel its chart note names first: a vessel prefix (F/V, M/V, S/V, S/S, R/V, T/V, USS, USCGC) followed by capitalised words, within the note's first 40 characters. A name in capitals SHALL be written in title case, its prefix kept. A wreck SHALL be dropped when its name is generic (unknown, wreck, obstruction, unidentified) or has fewer than three letters or digits (so "U-352" is kept and "P/C" dropped).

#### Scenario: Vessel in the note
- **WHEN** an unnamed wreck's note reads "The F/V BAILEY BAY was a 33' fiberglass fishing vessel"
- **THEN** its site is named "F/V Bailey Bay"

#### Scenario: Note names no vessel
- **WHEN** an unnamed wreck's note reads "Reported 1998"
- **THEN** it gives no site

#### Scenario: Generic chart name
- **WHEN** a wreck's chart name is "Unknown wreck"
- **THEN** it gives no site

### Requirement: Obstructions, dry wrecks and deep wrecks are dropped
`extract-sites` SHALL drop a NOAA feature that isn't a wreck (an obstruction), a wreck that stands always dry, and a wreck whose charted least depth is deeper than the region's depth limit: 60 m unless the region sets its own. A wreck with no charted depth SHALL be kept.

#### Scenario: Deeper than the default limit
- **WHEN** a named wreck's charted depth is 72 m and its region sets no limit
- **THEN** it gives no site

#### Scenario: Region with a deeper limit
- **WHEN** the same wreck is extracted for a region whose limit is 100 m
- **THEN** it gives a site

#### Scenario: Obstruction
- **WHEN** a named feature is an obstruction rather than a wreck
- **THEN** it gives no site

#### Scenario: No charted depth
- **WHEN** a named wreck has no charted depth
- **THEN** it gives a site

### Requirement: A NOAA wreck's radius follows its chart's scale
A NOAA wreck's radius SHALL widen as the most detailed chart that shows it grows coarser: 100 m on a harbour chart, 150 m on an approach chart, 300 m on a coastal chart and 500 m on a general chart. A wreck charted at several scales SHALL give one site, from its most detailed chart.

#### Scenario: Coastal chart only
- **WHEN** a named wreck is charted only on a coastal chart
- **THEN** its site has a 300 m radius

#### Scenario: Charted at two scales
- **WHEN** the same named wreck is on a general chart and, 120 m away, on a harbour chart
- **THEN** the sites file holds one site for it, at the harbour chart's position with a 100 m radius

### Requirement: NOAA wreck ids are stable
A NOAA wreck's id SHALL be derived only from its charted position, so re-extracting gives the same id while its chart position is unchanged.

#### Scenario: Renamed in a newer chart
- **WHEN** an operator extracts again after a newer chart renames a wreck at the same position
- **THEN** its site keeps its id

### Requirement: OSM dive sites take precedence over NOAA wrecks
`extract-sites` SHALL leave out a NOAA wreck within 50 m of an OSM dive site in the same extract, so only the OSM site is kept. Published NOAA wrecks SHALL pass the same publish check as any other site.

#### Scenario: Wreck OSM has
- **WHEN** NOAA charts a wreck 30 m from an OSM dive site
- **THEN** only the OSM site is in the file

### Requirement: A NOAA wreck near an OSM site of the same name is reported
`extract-sites` SHALL leave out, and list in a review report beside the sites file, a NOAA wreck more than 50 m and at most 2 km from an OSM dive site whose name agrees with it once vessel prefixes and words such as "wreck" are set aside. The report SHALL give both sites' ids, names and the distance between them.

#### Scenario: Same vessel, charted elsewhere
- **WHEN** NOAA charts "U-352" 400 m from an OSM dive site named "U-352 Wreck"
- **THEN** the NOAA wreck is not in the sites file, and the review report lists it with the OSM site and 400 m

#### Scenario: Different name nearby
- **WHEN** NOAA charts "Papoose" 400 m from an OSM dive site named "Aeolus"
- **THEN** the NOAA wreck is in the sites file and the report doesn't list it

### Requirement: Region presets opt in to NOAA wrecks
`scripts/segment-import.sh` SHALL fetch NOAA's charted wrecks in a preset region's sites box and pass them to `extract-sites` only when run with `--wrecks` alongside `--sites` or `--sites-only`, using the preset's depth limit when it sets one.

#### Scenario: Sites without wrecks
- **WHEN** an operator runs `scripts/segment-import.sh us-florida --sites`
- **THEN** no NOAA data is fetched and the sites file holds no NOAA wrecks

#### Scenario: Wrecks without sites
- **WHEN** an operator runs `scripts/segment-import.sh us-florida --wrecks` without `--sites` or `--sites-only`
- **THEN** the script stops with a usage error before fetching anything

### Requirement: Diving springs, cave entrances and sinkholes are extracted
`extract-sites` SHALL also write a `dive` entry for each named node, way or relation tagged `natural=spring`, `natural=cave_entrance` or `natural=sinkhole` that carries a diving signal: `sport=scuba_diving` or `sport=free_diving`, or any tag whose key starts with `scuba_diving:`. Each such entry SHALL have `source` `osm` and `license` `ODbL-1.0`. The facility rules SHALL apply as they do to any dive site. An element with no diving signal SHALL give no entry, so dry caves are never imported.

#### Scenario: Spring tagged for diving
- **WHEN** a node is tagged `natural=spring`, `scuba_diving:type=cavern` and named "Blue Grotto", with no `sport` tag
- **THEN** the sites file holds a dive site named Blue Grotto

#### Scenario: Dry cave
- **WHEN** a named node is tagged `natural=cave_entrance` with no diving tag
- **THEN** it gives no entry

### Requirement: Extracted dive sites carry their overhead type
`extract-sites` SHALL give a dive entry the type `cave` or `cavern`, using the first rule that applies:
- `scuba_diving:type` is `cave` or `cavern`: that type;
- the element is a `natural=cave_entrance`: `cave`;
- the element is tagged `cave=yes`: `cave`;
- otherwise: no type.

`publish-sites` SHALL write the type as the record's `diveType`.

#### Scenario: Cave entrance without a type tag
- **WHEN** a diving `natural=cave_entrance` node has no `scuba_diving:type`
- **THEN** its entry's type is `cave`

#### Scenario: Open spring basin
- **WHEN** a diving `natural=spring` node has no `scuba_diving:type` and no `cave` tag
- **THEN** its entry has no type

#### Scenario: Cavern tagged on a cave entrance
- **WHEN** a diving `natural=cave_entrance` node is tagged `scuba_diving:type=cavern`
- **THEN** its entry's type is `cavern`

### Requirement: Extracted sites carry how to get in
`extract-sites` SHALL read an entry's access from its element's tags:
- a fee when `fee=yes`, or when `fee` holds an amount;
- a permit when `access` is `permit`, `private` or `customers`;
- the operator from `operator`, trimmed, when it is 100 graphemes or fewer.

An entry with none of these SHALL have no access. `publish-sites` SHALL write it as the record's `access`.

#### Scenario: Paid spring park
- **WHEN** a diving spring is tagged `fee=yes`, `access=customers` and `operator=Ginnie Springs Outdoors`
- **THEN** its entry's access has a fee, a permit and that operator

#### Scenario: No access tags
- **WHEN** a dive site has no `fee`, `access` or `operator` tag
- **THEN** its entry has no access

### Requirement: Florida's springs data fills in when its licence allows
When Florida's public springs dataset carries an open licence that permits republishing, a mapping file in `scripts/segment-datasets/` SHALL import its named springs that are marked for diving, through the same duplicate check as every other site, with `source` `agency`, that licence and the publisher's attribution. When it does not, the change SHALL record that in the mapping folder's README and add no mapping.

#### Scenario: Spring OSM already has
- **WHEN** a dataset spring lies within 50 m of a live dive site
- **THEN** it isn't published

### Requirement: Named OSM crags are extracted
`extract-sites` SHALL write a `crag` entry for each named node, way or relation that is:
- tagged `climbing=crag`;
- or a `natural=cliff`, `rock`, `bare_rock` or `stone` tagged `sport=climbing` with no `climbing` tag.

Each entry SHALL have `source` `osm` and `license` `ODbL-1.0`. Elements tagged `climbing=route` or `climbing=route_bottom` SHALL give no site.

#### Scenario: Mapped crag
- **WHEN** an extract has a way tagged `climbing=crag` named "Left Flank"
- **THEN** the sites file holds a `crag` entry for Left Flank

#### Scenario: Climbing cliff
- **WHEN** a named `natural=cliff` is tagged `sport=climbing` and no `climbing` tag
- **THEN** it gives a `crag` entry

#### Scenario: A route
- **WHEN** a named node is tagged `climbing=route_bottom`
- **THEN** it gives no site

### Requirement: A boulder field is one site
A named `climbing=area` SHALL become one boulder-style `crag` entry when it is a boulder field: every child a `climbing=boulder` (at least one), or `climbing:boulder=yes` with no crag children. Children are a relation's members and the elements inside a way's or relation's outline. Its children SHALL be counted into it and give no entry. A named boulder outside every area SHALL give an entry of its own.

#### Scenario: Horse Pens 40
- **WHEN** a named `climbing=area` outline holds 214 boulder nodes and no crags
- **THEN** the sites file holds one boulder-style `crag` entry for it, and none for the boulders

#### Scenario: Lone boulder
- **WHEN** a named `climbing=boulder` node lies in no area
- **THEN** it gives a boulder-style `crag` entry

### Requirement: Other areas only name their crags
Any other named `climbing=area` SHALL give no entry. The smallest named area holding a crag SHALL be that crag's area name.

#### Scenario: Red River Gorge
- **WHEN** a named `climbing=area` relation "Red River Gorge" holds the crags Left Flank and Military Wall
- **THEN** it gives no entry, and both crags' area is "Red River Gorge"

### Requirement: Extracted crags carry their climbing details
A crag entry SHALL carry, when tagged:
- styles, from `climbing:sport`, `climbing:trad`, `climbing:toprope` and `climbing:boulder` being `yes` or above 0;
- routes, from `climbing:routes`, else the count of its route or boulder children;
- rock, from `climbing:rock`, and its area's name.

#### Scenario: Tagged crag
- **WHEN** Left Flank is tagged `climbing:sport=64` and `climbing:rock=sandstone`
- **THEN** its entry has the sport style, 64 routes and rock sandstone

### Requirement: Extracted crags carry one grade system
A crag entry SHALL carry its lowest and highest grade as written, from the first grade system tagged with a minimum or maximum, in the order YDS, V-scale, Font, French, UIAA, British, Ewbank, Saxon, Nordic, with that system. A grade longer than 16 characters SHALL be dropped.

#### Scenario: YDS crag
- **WHEN** Left Flank's YDS grades are tagged 5.10a minimum and 5.13d maximum
- **THEN** its entry carries YDS grades 5.10a to 5.13d

#### Scenario: Two grade systems
- **WHEN** a crag is tagged with both French and UIAA grades
- **THEN** its entry carries the French ones

### Requirement: Crags are placed and sized
A crag node SHALL take a 75 m radius. A crag or boulder field way or relation SHALL be placed at its centroid, with its farthest known point from the centroid plus 30 m, between 30 m and 1000 m. A crag's id SHALL be derived from its OSM element type and id alone.

#### Scenario: Crag node
- **WHEN** a crag is mapped as a single node
- **THEN** its entry has a 75 m radius at that node

#### Scenario: Boulder field outline
- **WHEN** a boulder field's farthest outline node is 380 m from its centroid
- **THEN** its entry has a 410 m radius

### Requirement: Climbing data comes only from open sources
Crags SHALL be imported only from OpenStreetMap and from agency datasets whose licence allows republishing as public records. Mountain Project, theCrag and OpenBeta SHALL NOT be read.

#### Scenario: No OpenBeta reader
- **WHEN** an operator runs a region's site import
- **THEN** its crags come from the OSM extract and any mapped agency dataset alone

### Requirement: Named OSM surf spots are extracted
`extract-sites` SHALL write a `surf` entry for each named node, way or relation whose `sport` values include `surfing`, `kitesurfing` or `windsurfing`, with those as its sports (surf, kite, windsurf), in that order. Each entry SHALL have `source` `osm` and `license` `ODbL-1.0`. Elements that are pools, water parks, buildings or indoors SHALL give no entry.

#### Scenario: Mapped break
- **WHEN** an extract has a node tagged `sport=surfing` named "Ala Moana Bowls"
- **THEN** the sites file holds a `surf` entry for Ala Moana Bowls with the sport surf

#### Scenario: Kite and windsurf beach
- **WHEN** a named beach way is tagged `sport=kitesurfing;windsurfing`
- **THEN** its `surf` entry has the sports kite and windsurf

#### Scenario: Wave pool
- **WHEN** a named `leisure=water_park` is tagged `sport=surfing`
- **THEN** it gives no entry

### Requirement: Named OSM swim spots are extracted
`extract-sites` SHALL write a `swim` entry for each named `leisure=swimming_area` or `leisure=bathing_place`, and each named `natural=water`, `natural=beach` or `natural=bay` tagged `sport=swimming`. Swimming pools, indoor places and buildings SHALL give no entry; they're left to indoor venues.

#### Scenario: Lake swimming area
- **WHEN** a way tagged `leisure=swimming_area` is named "Sparks Lake Cove"
- **THEN** the sites file holds a `swim` entry for it

#### Scenario: Pool
- **WHEN** a named `leisure=swimming_pool` is tagged `sport=swimming`
- **THEN** it gives no entry

### Requirement: A place that is both a break and a swim area gives two entries
An element that is both a surf and a swim spot by these rules SHALL give one entry of each kind, the swim entry's id ending in `-swim`.

#### Scenario: Surf and swim beach
- **WHEN** a named beach is tagged `sport=surfing;swimming`
- **THEN** the sites file holds a `surf` entry and a `swim` entry for it

### Requirement: Extracted spots carry their water details
A spot entry SHALL carry, when its tags give one, its break (beach, reef, point or rivermouth) and its water (sea, lake, river or reservoir), the water from its own tags or the water area holding it in the extract.

#### Scenario: Lake from its area
- **WHEN** a swimming area node lies inside a way tagged `natural=water` and `water=lake`
- **THEN** its entry's water is lake

### Requirement: Spots are placed and sized
A surf spot node SHALL take a 300 m radius, or 1000 m when its sports are only kite and windsurf; a swim spot node 150 m. A way or relation SHALL be placed at its centroid with its farthest known point from the centroid plus 50 m, within 50 m to 3000 m for a surf spot and 25 m to 500 m for a swim spot.

#### Scenario: Kite beach node
- **WHEN** a kite spot is mapped as a single node tagged `sport=kitesurfing`
- **THEN** its entry has a 1000 m radius at that node

#### Scenario: Swimming area outline
- **WHEN** a swimming area's farthest outline node is 80 m from its centroid
- **THEN** its entry has a 130 m radius

### Requirement: Named OSM venues are extracted
`extract-sites` SHALL write a `venue` entry for each named `leisure=sports_centre` or `leisure=fitness_centre` that holds or is tagged as a facility, and for each named `leisure=swimming_pool`, `leisure=ice_rink`, or `leisure=track` tagged `indoor=yes` that lies in no such named centre. A centre SHALL take the facilities of the pools, rinks and indoor tracks inside it. A fitness centre with no facility, and an unnamed pool, rink or track outside a named centre, SHALL give no entry.

#### Scenario: Gym without climbing
- **WHEN** a named `leisure=fitness_centre` has no climbing, pool, rink or track
- **THEN** it gives no entry

#### Scenario: Outdoor track
- **WHEN** a named `leisure=track` way isn't tagged `indoor=yes`
- **THEN** it gives no venue

### Requirement: Venue facilities come from their tags
A venue's facilities SHALL be: `climbing` for `sport=climbing` on a centre, plus `bouldering` when it's tagged `climbing:boulder=yes`, or `bouldering` alone when that is its only climbing; `pool` for a `leisure=swimming_pool` in or as the venue, or `sport=swimming` on a centre; `iceRink` for a `leisure=ice_rink`; and `indoorTrack` for a `leisure=track` tagged `indoor=yes`.

#### Scenario: Climbing gym
- **WHEN** an extract has a named closed way tagged `leisure=sports_centre`, `sport=climbing` and `climbing:boulder=yes`
- **THEN** it gives one venue with `climbing` and `bouldering`

#### Scenario: Bouldering gym
- **WHEN** a named fitness centre is tagged `sport=climbing`, `climbing:boulder=yes` and `climbing:toprope=no`
- **THEN** its venue has `bouldering` alone

#### Scenario: Rec centre
- **WHEN** a named sports centre holds an unnamed `leisure=swimming_pool` way and an unnamed `leisure=ice_rink` way
- **THEN** it gives one venue with `pool` and `iceRink`, and the pool and rink give none of their own

### Requirement: Private pools are never imported
A `leisure=swimming_pool` tagged `access=private`, `access=no` or `access=customers`, or, unless tagged `access=yes` or `access=public`, lying in a house, apartment or hotel building, or in a residential landuse outside any named centre, or tagged `swimming_pool` as `wading`, `plunge`, `hot_tub` or `reflecting`, SHALL give no venue and add no facility to a centre.

#### Scenario: Backyard pool
- **WHEN** a named pool is tagged `access=private` inside `landuse=residential`
- **THEN** it gives no entry

#### Scenario: Hotel pool in a centre
- **WHEN** a named sports centre's only pool is tagged `access=customers`
- **THEN** the centre has no `pool` facility, and with no other facility gives no entry

### Requirement: Venues are placed and sized
A venue SHALL be placed at its way's or relation's centroid, or at its node. Its radius SHALL be half its outline's bounding-box diagonal, clamped to 15–500 m, or 60 m for a node. Its id SHALL be its element's (`osm-way-N`, `osm-node-N`, `osm-relation-N`). A pool's `length` in metres SHALL be kept as its length in centimetres.

#### Scenario: Large centre
- **WHEN** a sports centre's outline is 400 m by 300 m
- **THEN** its venue's radius is 250 m

#### Scenario: Pool length
- **WHEN** a venue's pool is tagged `length=50`
- **THEN** its entry carries a pool length of 5000 cm
