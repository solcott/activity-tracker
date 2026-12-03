## ADDED Requirements

### Requirement: The trim screen leads with what the cut does
On a phone or narrow window the trim screen SHALL show, in order: the map in a card with the totals before and after in a tile inside it; the Time or Distance choice; the profile with its two handles; the start and end readouts side by side; a suggested trim, when there is one, as a banner with Apply; and a bottom bar saying what the cut removes (time, distance, and any segment effort) beside the one filled Trim action.

#### Scenario: Suggestion applied
- **WHEN** alice applies the suggestion on a ride that started 6 min early and drove 3.26 km after she stopped
- **THEN** the map card's tile reads 32.40 → 29.14 km, and the bottom bar says the cut removes 6:00 and 3.26 km and the Hollow Rd climb effort

#### Scenario: Nothing cut
- **WHEN** alice opens Trim on a saved ride and moves nothing
- **THEN** the bottom bar says nothing is cut, and Trim can't be tapped

### Requirement: A trim opened from Edit returns to Edit
A trim opened from Edit activity SHALL go back to Edit when it's saved or left, and Edit SHALL show the activity as trimmed.

#### Scenario: Back to Edit
- **WHEN** alice confirms a trim she opened from Edit
- **THEN** Edit shows again with the trimmed activity

## MODIFIED Requirements

### Requirement: Trim on every client
The trim screen SHALL be available on Android, iOS, desktop and web, each in its platform's idiom. Wide windows SHALL show the map beside the profile, readouts and totals, with the bottom bar's summary and Trim at the top of that panel. The handles SHALL have accessible labels and values, and SHALL be operable without dragging.

#### Scenario: Web
- **WHEN** an athlete opens Trim on the web app in a wide window
- **THEN** the map fills the left and the profile, readouts and totals sit in a panel on the right

#### Scenario: Screen reader
- **WHEN** a screen reader user focuses the start handle
- **THEN** it reads as "Trim start" with its time in and clock time, and the volume or arrow keys move it
