## ADDED Requirements

### Requirement: Manage club has a People and a Club view
Manage club SHALL switch two views with a segmented control, opening on People: People holds join requests, pending invites and members with their roles; Club holds the profile, access, rules, features and ownership. A viewer who may manage only people SHALL get People with no control.

#### Scenario: Owner opens Manage club
- **WHEN** an owner opens Manage club with two join requests
- **THEN** it opens on People, with "2 waiting to join" and a card for each request

#### Scenario: Moderator's view
- **WHEN** a moderator opens Manage club
- **THEN** they see People alone, with no view control

### Requirement: Join requests are decided on cards
Each join request SHALL be a card with the person, Decline and Approve, under a count of those waiting. With none waiting the People view SHALL say "No one is waiting to join".

#### Scenario: Approving
- **WHEN** an admin approves Tess's request
- **THEN** her card leaves the requests, and she is listed among the members on the next load

### Requirement: Members carry their role and a menu
Each member SHALL be a person row with their role as a neutral badge and a menu holding only the role changes and removal the viewer may make to them.

#### Scenario: Admin's menu on a moderator
- **WHEN** an admin opens the menu on a moderator's row
- **THEN** it offers Remove role and Remove from club, and no Make admin or Make owner
