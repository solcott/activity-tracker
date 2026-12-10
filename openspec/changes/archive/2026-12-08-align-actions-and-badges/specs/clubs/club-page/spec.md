## MODIFIED Requirements

### Requirement: A Clubs tab
The app SHALL have a Clubs top-level destination between Search and You on every platform, switching two views, Your clubs and Discover, with a segmented control. Your clubs SHALL show, in order:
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

## ADDED Requirements

### Requirement: Our trails marks status with a status badge
Each Our trails row's status SHALL be a status badge: Closed in the error tint with the closed icon, as the trail page's band shows it, and Open in the notice tint with the check. It SHALL never be drawn in trail-sign black or another trail-rating colour.

#### Scenario: Closed reads as the trail page does
- **WHEN** a rider sees Corner Canyon closed on Our trails and then opens the trail
- **THEN** both show Closed in the error tint with the closed icon

#### Scenario: Open
- **WHEN** a rider sees Round Valley open on Our trails
- **THEN** its status is Open in the notice tint with the check, not an outlined pill
