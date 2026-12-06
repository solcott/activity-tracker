# clubs/club-membership Specification

## Purpose

Defines who is a member of a club and how that changes: the three join policies, join requests and their approval, leaving, removal and role changes, and who may see a club's members.

## Requirements

### Requirement: Membership needs both sides
An athlete SHALL count as a member of a club only while the club's `org.atgrp.membership` for them and their own `org.atgrp.confirmation` in the club's `members` space both exist.
- A confirmation with no membership SHALL be ignored.
- A membership with no confirmation SHALL count only as invited-or-admitted-but-unconfirmed. It SHALL be shown only to the club's admins and moderators.
- Whenever the app admits the signed-in athlete, it SHALL write their confirmation.

#### Scenario: Confirmation alone
- **WHEN** Mallory writes a confirmation into a club's `members` space without a membership
- **THEN** Mallory is not listed or counted as a member

#### Scenario: Join completes both
- **WHEN** Bob joins an open club in the app
- **THEN** the club holds his membership, his confirmation is written, and he is counted

### Requirement: Join policies
A club's join policy SHALL decide how an athlete gets in:
- **`open`:** joining SHALL admit the athlete at once as a `member`.
- **`approval`:** joining SHALL queue a request, which the athlete can cancel and an admin or moderator can approve or deny.
- **`invite`:** only an invite SHALL admit the athlete, and the app SHALL offer no way to join without one.

An unknown policy value SHALL be treated as `invite`.

#### Scenario: Approval club
- **WHEN** Bob asks to join an approval club
- **THEN** the club page shows "Requested" with Cancel, and the club's admins see his request

#### Scenario: Request approved
- **WHEN** an admin approves Bob's request
- **THEN** Bob is admitted as a member, and the next time he opens the club the app writes his confirmation

#### Scenario: Unknown policy
- **WHEN** a club's join policy is a value the app doesn't know
- **THEN** the page shows "Invite only"

### Requirement: An invite admits under any policy
A valid invite SHALL admit its invitee at once, whatever the club's join policy.

#### Scenario: Invite to an approval club
- **WHEN** Bob accepts an invite to an approval club
- **THEN** he is a member at once, with no request to approve

#### Scenario: Invite-only without invite
- **WHEN** Carol opens an invite-only club she has no invite to
- **THEN** the page shows "Invite only" and no way to join

### Requirement: Join requests stay with the host
Join requests SHALL be read live from the club's host, only by members whose roles may manage memberships, and SHALL NOT be stored by the AppView. The host doesn't tell a requester their request was denied, so the app SHALL keep showing it as Requested, with Cancel, until they cancel it or are admitted.

#### Scenario: Denied
- **WHEN** an admin denies Bob's request
- **THEN** Bob's club page still shows Requested with Cancel, and cancelling offers Request to join again

### Requirement: Leaving and removal
- A member SHALL be able to leave a club. The app SHALL leave through the host and delete their confirmation.
- An owner, admin or moderator SHALL be able to remove a member only when every role that member holds is one they may assign. Removal SHALL delete the member's membership.
- The last owner SHALL NOT be able to leave or be removed (clubs/club-hosting).
- A removed or departed athlete SHALL be served as a non-member at once.

#### Scenario: Leave
- **WHEN** Bob leaves a club
- **THEN** he is no longer listed or counted, and the club page offers joining again under its policy

#### Scenario: Removed
- **WHEN** a moderator removes Bob
- **THEN** Bob is no longer a member and the club disappears from his My clubs

### Requirement: Removing owners and unconfirmed members
Another owner SHALL be removed in two steps: made a member, then removed. Someone approved but not yet confirmed SHALL be offered only Remove, not a role or the club.

#### Scenario: Removing an owner
- **WHEN** Alice opens Bob's role menu while Bob is an owner
- **THEN** it offers Make member but not Remove, and once Bob is a member it offers Remove

#### Scenario: Approved, not confirmed
- **WHEN** an admin approves Bob's request and opens his role menu before he confirms
- **THEN** it offers only Remove

### Requirement: Who sees a club's members
- The member count SHALL be served to anyone who may see the club.
- All member rows SHALL be served to the club's confirmed members.
- To a signed-in non-member who may see a club that shows its members (`membersShown`), only the rows of members who chose to be listed in that club SHALL be served; no one else's membership SHALL be revealed to them. Anyone else SHALL get no member rows.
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

### Requirement: Blocks leave members out of the list
A block between a viewer and a member SHALL leave that member out of the viewer's list.

#### Scenario: Block
- **WHEN** Alice has blocked Bob and opens a club they're both in
- **THEN** Bob isn't in her member list, and the count still includes him

### Requirement: The members space stays members-only
The club's `members` space SHALL stay members-only: on Atmosphere Groups `member` always reads and writes it and nobody else reads it (`MembersSpaceFixed`). The app SHALL NOT try to open it, and SHALL say so, not just that a save failed, if the host ever refuses such a change.

#### Scenario: Host refuses opening the members space
- **WHEN** the host refuses a change that would open a club's `members` space
- **THEN** the app says the members space stays members-only, not just that the save failed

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
