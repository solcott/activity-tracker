## MODIFIED Requirements

### Requirement: A Clubs tab
The app SHALL have a Clubs top-level destination between Search and You on every platform, switching two views, Your clubs and Discover, with a segmented control. Your clubs SHALL show, in order:
1. the invite row, while invites are pending (`clubs/club-invites`)
2. Coming up, when there is any (`clubs/club-events`)
3. the athlete's clubs with their role, then those asked to join, marked Pending
4. Create club

Discover SHALL be club search (`clubs/club-search`), then Create club.

#### Scenario: New athlete
- **WHEN** an athlete with no clubs opens the Clubs tab
- **THEN** they see a line on what clubs are, club search and Create club

#### Scenario: Pending request
- **WHEN** Bob has asked to join an approval club
- **THEN** that club is in his list marked Pending

#### Scenario: Member opens the tab
- **WHEN** Alice, owner of one club and admin of another, opens the Clubs tab
- **THEN** it shows Your clubs, with both clubs badged Owner and Admin, and Discover one tap away

## ADDED Requirements

### Requirement: The Clubs tab opens on the right view
The Clubs tab SHALL open on Your clubs when the athlete has any club, request or invite, and on Discover otherwise, and SHALL keep the view chosen while the session lasts. Its bar SHALL offer search on both views, switching to Discover with the field focused.

#### Scenario: Search from Your clubs
- **WHEN** Alice taps search on the bar while Your clubs shows
- **THEN** the tab switches to Discover with the search field focused

#### Scenario: Back to the tab
- **WHEN** Alice chooses Discover, opens another tab, and comes back
- **THEN** the Clubs tab still shows Discover
