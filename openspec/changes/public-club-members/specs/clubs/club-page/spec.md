# Spec Delta

## MODIFIED Requirements

### Requirement: Creating a club
Create club SHALL ask for:
- a name
- at least one sport
- optionally a home place and area, an avatar, a cover and a description
- who can find the club: Public, Unlisted or Private, default Public
- who can join: Anyone, Approve requests or Invite only, default Approve requests
- for a Public or Unlisted club, "Show members to anyone", default off, saying that non-members then see only the members who choose to be listed

Create SHALL be disabled until there is a name and a sport. A failed create SHALL keep everything entered and say what failed.

#### Scenario: Missing sport
- **WHEN** an athlete has entered a name and no sport
- **THEN** Create club is disabled

#### Scenario: Private club
- **WHEN** an athlete chooses Private
- **THEN** Show members to anyone is not offered, and the club is created without it

#### Scenario: Creator's own listing
- **WHEN** an athlete creates a club with Show members to anyone on
- **THEN** they are asked once, as any member joining it is, whether non-members may see them in its list

### Requirement: Owners also manage admins and owners
An owner SHALL also be able to make and remove admins and owners, set the access choices (who can find the club, who can join, and for a Public or Unlisted club "Show members to anyone") and "Show this club in Activity Tracker", hand the club over, and delete the club. No one else SHALL be offered these.

#### Scenario: Admin's view
- **WHEN** an admin opens Manage club
- **THEN** they see no access choices, Hand over, Delete club, Make admin or Make owner

#### Scenario: Going Private
- **WHEN** an owner makes a club that shows its members Private
- **THEN** Show members to anyone is turned off and no longer offered, so making the club Public again doesn't show its members until an owner turns it back on
