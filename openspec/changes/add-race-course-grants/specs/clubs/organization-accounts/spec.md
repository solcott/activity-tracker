## MODIFIED Requirements

### Requirement: Grants need a club
An organization SHALL hold a stewardship, land-manager or course grant only when it is a club or has a counted link to one. An individual organization without a link SHALL be offered linking a club in place of applying.

#### Scenario: Unlinked account applies
- **WHEN** @slco.gov has no linked club and opens its organization settings
- **THEN** Apply isn't offered, and "Link a club to post trail updates" is

#### Scenario: Unlinked race organizer
- **WHEN** @wasatchtrails.org, a race organizer, stops naming its club
- **THEN** its course grants count as none at once, and its club's race closures no longer apply

## ADDED Requirements

### Requirement: Course grants need a verified race organizer
A course grant SHALL be asked for and SHALL count only while its organization is a verified race organizer: its domain handle verifies, or it has an operator's class or a counted outside verification. While it isn't, Edit event's Course closures row SHALL say to verify the organization first and SHALL NOT offer asking.

#### Scenario: Not verified
- **WHEN** an admin of an unverified race organizer's club opens a race's Course closures row
- **THEN** it says to verify the organization first, and Ask for a course grant isn't offered

#### Scenario: Domain stops verifying
- **WHEN** wasatchtrails.org stops resolving back to @wasatchtrails.org during an approved grant's window
- **THEN** the grant stops counting, its closures no longer apply, and race-day efforts are back on the everyday boards
