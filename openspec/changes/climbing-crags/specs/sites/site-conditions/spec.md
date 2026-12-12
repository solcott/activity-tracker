## MODIFIED Requirements

### Requirement: The site screen shows conditions
A dive site's screen SHALL show the conditions in a Conditions card first under its sign, in the viewer's units: the water temperature, visibility and typical depth as Stat Blocks, and the number of dives they come from with how recent the newest is, and a month-by-month view when more than one month has dives. Without conditions the card SHALL read "No conditions yet". A crag's Conditions card SHALL show climbers' reports and closures instead (`sites/crags`).

#### Scenario: Imperial viewer
- **WHEN** a viewer using imperial units opens a site with conditions
- **THEN** the card shows the temperature in °F and depths in feet, and the dive count

#### Scenario: Summary
- **WHEN** a metric viewer opens Blue Hole, 26.5 °C with 25 m visibility and 18 m typical depth from 9 dives, the newest yesterday
- **THEN** the Conditions card reads 26.5° Water, 25 m Visibility and 18 m Typical, "From 9 dives · latest yesterday"

#### Scenario: No conditions
- **WHEN** no dive the viewer may see at the site carries conditions
- **THEN** the card reads "No conditions yet"

#### Scenario: Crag
- **WHEN** a viewer opens a crag
- **THEN** its Conditions card shows climbers' reports, with no water, visibility or depth
