## MODIFIED Requirements

### Requirement: A verifier manages its vouches
An account or organization club that may vouch SHALL have Verified organizations, from Organization settings or, for a club's owners, Manage club, showing what it may vouch for, a search of organizations that dims those it may not vouch for with the reason, and its vouches with Revoke. Other accounts, and a club's admins and moderators, SHALL NOT be offered it, since a club's host lets only its owners write the club's public repo. Where this device's session as the club doesn't cover its vouches, the page SHALL offer Sign in as the club in place of the search, and SHALL say that only owners can verify when that sign-in still isn't given them.

#### Scenario: Scope line
- **WHEN** the Utah League opens Verified organizations
- **THEN** it reads "NICA lets you verify teams in Utah." above the search and its 48 teams

#### Scenario: Out of scope result
- **WHEN** the Utah League searches for a team whose club is in Idaho
- **THEN** the result is dimmed with "Outside your region"

#### Scenario: Not a verifier
- **WHEN** a trail organization that no trust covers opens Organization settings
- **THEN** there is no Verified organizations row

#### Scenario: An admin of a club that may vouch
- **WHEN** an admin who isn't an owner opens Manage club for a league that may vouch
- **THEN** there is no Verified organizations row

#### Scenario: Signed in as the club before vouches were asked for
- **WHEN** an owner whose session as the club predates the permission opens Verified organizations
- **THEN** the club's vouches show with Sign in as the club and no search, and after signing in the search is offered

#### Scenario: An admin opens the page by its link
- **WHEN** an admin signs in as the club from the page
- **THEN** it says only the club's owners can verify organizations for it, and doesn't ask again
