## MODIFIED Requirements

### Requirement: The dive sign names the site
The dive sign SHALL read "Dive site" in its kicker, then the site's current name with its status as a status badge unless it is active, and Stat Blocks of its Deepest, Dives and Water temperature, each left out when unknown.

#### Scenario: Blue Hole's sign
- **WHEN** a viewer opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C
- **THEN** the sign reads "Dive site" over Blue Hole with no status badge, 31 m Deepest, 42 Dives and 26° Water

#### Scenario: A proposed site's sign
- **WHEN** a viewer opens a proposed dive site
- **THEN** the sign shows a Proposed status badge
