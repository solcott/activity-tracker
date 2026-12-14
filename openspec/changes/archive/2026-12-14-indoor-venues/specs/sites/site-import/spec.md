## ADDED Requirements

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
