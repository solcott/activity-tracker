## MODIFIED Requirements

### Requirement: The enlarged map credits the segment's data
The enlarged map SHALL show the segment's data credit, as `segments/segment-records` defines it, in the card under the map, after its figures, where it stays while the viewer pans and zooms. An athlete's segment SHALL show no data credit.

#### Scenario: OpenStreetMap segment
- **WHEN** a viewer opens the enlarged map of a segment whose record has `source` `osm` and `license` `ODbL-1.0`
- **THEN** the card under the map shows "© OpenStreetMap contributors" and the ODbL, and tapping the credit opens OpenStreetMap's copyright page

#### Scenario: Agency segment
- **WHEN** a viewer opens the enlarged map of a segment whose record has `source` `agency` and the attribution "USDA Forest Service"
- **THEN** the card credits trail data from the USDA Forest Service

#### Scenario: Athlete segment
- **WHEN** a viewer opens the enlarged map of a segment an athlete created from their ride
- **THEN** the card shows its figures and no data credit

#### Scenario: Line starting under the credit
- **WHEN** a viewer opens the enlarged map of an agency segment whose line starts in its top-left corner
- **THEN** the whole line, start marker included, shows on the map with nothing over it, and the credit shows in the card under the map

#### Scenario: Credit while zoomed
- **WHEN** a viewer zooms into an OpenStreetMap segment's enlarged map
- **THEN** the OpenStreetMap credit is still shown

### Requirement: The enlarged segment map is native on iOS
On iOS the enlarged segment map SHALL be drawn natively under the system's navigation bar titled with the segment's current name: the segment's line on the native route map over the page's card, panned and zoomed north-up with Recenter, the card holding its figures and its data credit, and the shared load failure with Retry and refresh status.

#### Scenario: Opening it
- **WHEN** alice opens the enlarged map of an OpenStreetMap segment on iOS
- **THEN** the native page shows the line under the segment's name, and under the map its Length, Climb and Grade over "© OpenStreetMap contributors" and its licence

#### Scenario: Recentering
- **WHEN** alice pans the native enlarged map away and taps Recenter
- **THEN** the whole segment is framed again

## ADDED Requirements

### Requirement: The enlarged segment map shows its figures
Under the map the enlarged segment map SHALL show a card with the first three of the figures the segment page shows (Length, Climb with its descent, and Grade, any it lacks left out), as value over label in equal thirds.

#### Scenario: A climbing segment
- **WHEN** a viewer using kilometres opens the enlarged map of a 2.10 km segment that climbs 86 m
- **THEN** the card under the map reads 2.10 km Length and 86 m Climb, with its grade
