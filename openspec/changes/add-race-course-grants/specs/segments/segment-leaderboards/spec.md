## ADDED Requirements

### Requirement: Race-day efforts may be kept off everyday boards
While a race's course grant counts and its organizer turned off Count on everyday leaderboards, efforts on its course segments that start inside the race window SHALL be left off those segments' leaderboards, the board type list, activity ranks, trail leaders and Mayors boards, for every viewer. They SHALL still count for Regulars and on the race's own board.

#### Scenario: Race day kept off
- **WHEN** Maya sets the fastest Clark's time during Corner Canyon Classic, whose organizer kept race efforts off
- **THEN** Clark's leaderboard ranks her by her best effort outside the race window, and the race board lists her race time

#### Scenario: Mayors
- **WHEN** an athlete rides Clark's ten times during a two-week challenge whose organizer kept race efforts off
- **THEN** those ten efforts don't count toward Clark's Mayors board

#### Scenario: Counted by default
- **WHEN** an approved race's organizer leaves Count on everyday leaderboards on
- **THEN** its race-day efforts rank on the everyday boards as any effort does

#### Scenario: Grant revoked
- **WHEN** an operator revokes the race's grant
- **THEN** its race-day efforts are back on the everyday boards at once

### Requirement: An athlete sees why a race effort isn't ranked
An athlete's own effort kept off everyday boards for a race SHALL show as not ranked for race day, naming the race when the athlete may see its event. No one else SHALL be told.

#### Scenario: Own activity
- **WHEN** Maya opens her race-day ride
- **THEN** its Clark's effort reads "Not on the leaderboard: race day · Corner Canyon Classic"
