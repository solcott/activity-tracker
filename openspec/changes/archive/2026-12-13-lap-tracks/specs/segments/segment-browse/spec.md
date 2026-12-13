# Spec Delta

## MODIFIED Requirements

### Requirement: Browse can be limited to one sport group
The browse screen SHALL offer a Sport menu chip: All, Ride, Run, Hike, Snow, Snowmobile, Paddle or Motor. Snow SHALL browse the `alpine`, `ski`, `nordic` and `sled` groups together, Snowmobile the `snowmobile` group and Motor the `motor` group. The choice SHALL apply to the map, the list and name results, showing only paths and segment groups with a segment of a chosen group, and SHALL be kept while the screen is kept.

#### Scenario: Only runs
- **WHEN** an athlete chooses Run from the Sport chip over a park with ride-only and run trails
- **THEN** only the run trails are drawn and listed

#### Scenario: One group, both directions
- **WHEN** an athlete chooses Ride and Ann's has ride segments in 3 segment groups
- **THEN** the list has one "Ann's" row reading Ride · 3 segments

#### Scenario: Snowmobile corridors
- **WHEN** an athlete chooses Snowmobile over a valley with Corridor 7 and a resort
- **THEN** only Corridor 7 and the trails with snowmobile segments are drawn and listed, and the resort's runs aren't

#### Scenario: Circuits
- **WHEN** an athlete chooses Motor over a town with a kart circuit, a running track and trails
- **THEN** only the kart circuit is drawn and listed
