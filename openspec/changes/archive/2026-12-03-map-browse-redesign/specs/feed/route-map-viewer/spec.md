## ADDED Requirements

### Requirement: The enlarged route map shows its figures
Under the map the enlarged route map SHALL show a card with the activity's three headline figures as its feed card chooses them, value over label in equal thirds, on Compose and on iOS. When the viewer may see none of them, the card SHALL be left out and the map fills the page.

#### Scenario: A ride
- **WHEN** a viewer opens the enlarged map of a 42.3 km ride
- **THEN** the card under the map shows the same three figures the ride's feed card shows, 42.3 km Distance first

#### Scenario: Figures hidden
- **WHEN** the viewer may see the route but none of the ride's figures
- **THEN** no card shows under the map
