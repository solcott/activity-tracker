# Spec Delta

## MODIFIED Requirements

### Requirement: Who sees a club's members
- The member count SHALL be served to anyone who may see the club.
- All member rows SHALL be served to the club's confirmed members.
- To a signed-in non-member who may see a club that shows its members (`membersShown`), only the rows of members who chose to be listed in that club SHALL be served; no one else's membership SHALL be revealed to them. Anyone else SHALL get no member rows.
- The club's `members` space SHALL stay members-only: on Atmosphere Groups `member` always reads and writes it and nobody else reads it (`MembersSpaceFixed`). The app SHALL NOT try to open it, and SHALL say so, not just that a save failed, if the host ever refuses such a change.
- A block between a viewer and a member SHALL leave that member out of the viewer's list.
- Each member row SHALL carry the member's roles, shown only as Owner, Admin or Moderator labels.

#### Scenario: Private member list
- **WHEN** a non-member opens a club that doesn't show its members
- **THEN** they see the member count and no member rows

#### Scenario: Listed members only
- **WHEN** a signed-in non-member opens a club that shows its members, where Alice chose to be listed and Bob didn't
- **THEN** they see the member count and Alice's row, and not Bob's

#### Scenario: Members see everyone
- **WHEN** a member opens a club that shows its members
- **THEN** they see every confirmed member, listed or not

#### Scenario: Private club
- **WHEN** a club whose profile shows its members is made Private
- **THEN** non-members see no member rows, since they can't see the club

#### Scenario: Block
- **WHEN** Alice has blocked Bob and opens a club they're both in
- **THEN** Bob isn't in her member list, and the count still includes him

## ADDED Requirements

### Requirement: A member chooses whether non-members see them
Each athlete SHALL choose, per club, whether non-members may see them in that club's member list. The choice SHALL be stored only in their `self` space (`actor.clubPrefs` `listedClubs`), never in a public record, and SHALL default to not listed. The AppView SHALL use it only to decide whom it lists to non-members.

#### Scenario: Default
- **WHEN** an athlete in a club that shows its members has never chosen
- **THEN** non-members don't see them in its member list

#### Scenario: Choice kept private
- **WHEN** an athlete chooses not to be listed
- **THEN** nothing public records that choice or their membership

### Requirement: Joining a club that shows members asks once
When the app admits the athlete to a club that shows its members (joining, an approved request, an accepted invite), it SHALL ask once whether non-members may see them in its member list, with not listed as the default answer. Dismissing the question SHALL leave them not listed.

#### Scenario: Join and decline
- **WHEN** Bob joins an open club that shows its members and answers Not now
- **THEN** he is a member and non-members don't see him in its list

#### Scenario: Shown later
- **WHEN** an owner turns on Show members to anyone after Bob joined
- **THEN** Bob isn't listed to non-members until he chooses to be

### Requirement: Listing ends with membership or the club's switch
A member's listing SHALL apply only while they are a confirmed member and the club shows its members. Leaving or being removed, the owner turning off Show members to anyone, or the club becoming Private SHALL stop non-members seeing them at once, without the athlete's stored choice being changed.

#### Scenario: Owner turns it off
- **WHEN** an owner turns off Show members to anyone
- **THEN** non-members see no member rows, and members who chose to be listed are listed again if it's turned back on

#### Scenario: Member leaves
- **WHEN** a listed member leaves the club
- **THEN** non-members no longer see them in its list
