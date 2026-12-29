# Spec Delta

## MODIFIED Requirements

### Requirement: A Clubs tab
The app SHALL have a Clubs top-level destination between Explore and You on every platform, switching two views, Your clubs and Discover, as `ui/card-pages` says a page's views switch. Your clubs SHALL show, in order:
1. the invite row, while invites are pending (`clubs/club-invites`)
2. Coming up, when there is any (`clubs/club-events`)
3. the athlete's clubs with their role, then those asked to join, marked Pending

Discover SHALL be club search (`clubs/club-search`). Create club SHALL be the bar's add icon in both views.

#### Scenario: New athlete
- **WHEN** an athlete with no clubs opens the Clubs tab
- **THEN** they see a line on what clubs are, club search and Create club

#### Scenario: Pending request
- **WHEN** Bob has asked to join an approval club
- **THEN** that club is in his list marked Pending

#### Scenario: Member opens the tab
- **WHEN** Alice, owner of one club and admin of another, opens the Clubs tab
- **THEN** it shows Your clubs, with both clubs badged Owner and Admin, and Discover one tap away

#### Scenario: Many clubs
- **WHEN** an athlete in twelve clubs opens the Clubs tab
- **THEN** Create club is in the bar, and no Create club button follows the list

### Requirement: Manage club has a People and a Club view
Manage club SHALL switch two views (`ui/card-pages`), opening on People: People holds join requests, pending invites and members with their roles; Club holds the profile, access, rules, features and ownership. A viewer who may manage only people SHALL get People with no control.

#### Scenario: Owner opens Manage club
- **WHEN** an owner opens Manage club with two join requests
- **THEN** it opens on People, with "2 waiting to join" and a card for each request

#### Scenario: Moderator's view
- **WHEN** a moderator opens Manage club
- **THEN** they see People alone, with no view control
