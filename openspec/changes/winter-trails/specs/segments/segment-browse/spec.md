# Spec Delta

## MODIFIED Requirements

### Requirement: Browse can be limited to one sport group
The browse screen SHALL offer a Sport menu chip: All, Ride, Run, Hike, Snow, Snowmobile or Paddle. Snow SHALL browse the `alpine`, `ski`, `nordic` and `sled` groups together, and Snowmobile the `snowmobile` group. The choice SHALL apply to the map, the list and name results, showing only paths and segment groups with a segment of a chosen group, and SHALL be kept while the screen is kept.

#### Scenario: Only runs
- **WHEN** an athlete chooses Run from the Sport chip over a park with ride-only and run trails
- **THEN** only the run trails are drawn and listed

#### Scenario: One group, both directions
- **WHEN** an athlete chooses Ride and Ann's has ride segments in 3 segment groups
- **THEN** the list has one "Ann's" row reading Ride · 3 segments

#### Scenario: Snowmobile corridors
- **WHEN** an athlete chooses Snowmobile over a valley with Corridor 7 and a resort
- **THEN** only Corridor 7 and the trails with snowmobile segments are drawn and listed, and the resort's runs aren't

### Requirement: Snow can be narrowed to one kind
Under Snow, a Snow type menu chip beside the Sport chip SHALL narrow the snow groups to Resort (`alpine`), Backcountry (`ski`), Nordic (`nordic`), Sled (`sled`) or All snow; leaving Snow SHALL forget it. The chip SHALL read "Snow type" at All snow and the kind otherwise.

#### Scenario: Every kind of snow
- **WHEN** an athlete chooses Snow over a resort beside nordic loops and a sled run
- **THEN** the resort's runs, the nordic loops and the sled run are listed, and a Snow type chip offering Resort, Backcountry, Nordic and Sled shows beside the Sport chip

#### Scenario: Nordic only
- **WHEN** that athlete then chooses Nordic from the Snow type chip
- **THEN** only the nordic loops are listed, and the Snow type chip reads "Nordic"

#### Scenario: Read aloud
- **WHEN** an athlete chooses Snow and leaves the Snow type chip at All snow
- **THEN** the Sport chip reads "Snow", drawn filled, and the Snow type chip reads "Snow type", not filled, read aloud as "Snow type: All snow"

## ADDED Requirements

### Requirement: A winter-only row says so
A trail or road row, or a segment group row, whose served trail attributes give `winter` as its only season SHALL end its line with "Winter only" behind a snowflake glyph, in the line's own colour. A row with any other season, or none, SHALL NOT. Browse SHALL offer no season filter: winter-only lines show under every sport choice that holds one of their groups.

#### Scenario: Snowmobile corridor
- **WHEN** browse lists Corridor 7, a path whose `trail` holds `seasons: [winter]`
- **THEN** its row ends "Snowmobile · ❄ Winter only"

#### Scenario: Summer trail with a snowmobile segment
- **WHEN** browse lists Beaver Creek Trail, with ride, hike and snowmobile segments and no season on the path
- **THEN** its row lists Snowmobile among its sports and doesn't say Winter only

#### Scenario: A hiker in July
- **WHEN** an athlete with Hike chosen browses a valley holding Moose Meadow, a snowshoe-only loop
- **THEN** Moose Meadow is listed, its row ending "❄ Winter only"
