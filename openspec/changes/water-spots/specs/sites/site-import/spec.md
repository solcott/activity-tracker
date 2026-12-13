## ADDED Requirements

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
