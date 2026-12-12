## MODIFIED Requirements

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

## ADDED Requirements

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
