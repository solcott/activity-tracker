## MODIFIED Requirements

### Requirement: The site screen shows conditions
The site screen SHALL show the conditions in a Conditions strip, in the viewer's units: closed, the water temperature, visibility and typical depth on one line; open, the number of dives they come from and a month-by-month view when more than one month has dives. Without conditions the strip SHALL read "No conditions yet" and not open.

#### Scenario: Imperial viewer
- **WHEN** a viewer using imperial units opens a site with conditions
- **THEN** the strip's summary shows the temperature in °F and depths in feet, and opened, the dive count

#### Scenario: Summary
- **WHEN** a metric viewer opens Blue Hole, 26.5 °C with 25 m visibility and 18 m typical depth
- **THEN** the Conditions strip reads "26.5 °C water · 25 m visibility · 18 m typical depth"
