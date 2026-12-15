## ADDED Requirements

### Requirement: An account or club declares itself a race organizer
An account SHALL be able to declare the organization kind `raceOrganizer` in Organization settings, described as "Puts on races or race series", and a club SHALL be able to take the kind `raceOrganizer`. It SHALL be verified, classed and linked like any organization. A race organizer SHALL hold no stewardship or land-manager grant through this kind.

#### Scenario: Declaring
- **WHEN** @wasatchtrails.org picks Race organizer and saves
- **THEN** its `actor.organization` record has kind `raceOrganizer`, and its page reads "Race organizer"

#### Scenario: Older clients
- **WHEN** a client that doesn't know `raceOrganizer` opens the page
- **THEN** it shows it as a trail organization, the existing rule for an unknown kind

### Requirement: The race organizer page lists its races
A race organizer's page SHALL show the organization header with the kind "Race organizer", then Races and Posts tabs, opening on Races. Races SHALL list the races of its club (its own club, or its linked club) that the viewer may see, upcoming first by start, then past ones most recent first, paged, as event cards. With none, it SHALL say "No races yet".

#### Scenario: Races tab
- **WHEN** a signed-in viewer opens @wasatchtrails.org, whose linked club is Public
- **THEN** the page opens on Races, listing Corner Canyon Classic and its other races

#### Scenario: Members-only club
- **WHEN** a non-member opens a race organizer whose linked club is members-only
- **THEN** Races says "No races yet"
