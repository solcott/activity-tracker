# Spec Delta

## MODIFIED Requirements

### Requirement: Who may read club stats
A club's stats SHALL be served only to its confirmed members, whether or not the club shows its members to non-members. They SHALL be refused to anyone else, and for a club taken down, Limited or Unavailable.

#### Scenario: Members only
- **WHEN** a non-member asks for the stats of a club that doesn't show its members
- **THEN** the AppView refuses them

#### Scenario: Open club
- **WHEN** a signed-in non-member asks for the stats of a club that shows its members
- **THEN** the AppView refuses them, though it serves them the club's feed
