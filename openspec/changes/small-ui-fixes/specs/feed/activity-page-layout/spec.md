## ADDED Requirements

### Requirement: A wide table keeps its first column
A laps, legs, lengths or sets table whose columns don't fit its width SHALL keep its first column in place while its other columns scroll sideways under it, on every platform, so each row still names its lap, leg, length or set once scrolled. A table whose first column is a wide name (a ski day's runs and lifts) SHALL scroll whole. A table that fits its width SHALL NOT scroll.

#### Scenario: Scrolling a ride's laps on a phone
- **WHEN** the viewer scrolls the 7-column laps table on All data sideways on a phone
- **THEN** the Lap column stays at the leading edge and the Power and Ascent columns come into view beside it

#### Scenario: A table that fits
- **WHEN** a run's laps table fits the card's width
- **THEN** it doesn't scroll and nothing fades at its edges
