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
- Member rows SHALL be served only to viewers the club's `members` space admits for reading, which is only its confirmed members: on Atmosphere Groups `member` always reads and writes that space and nobody else reads it, and the host refuses any policy that opens it to anyone (`MembersSpaceFixed`). The app SHALL NOT offer to show a club's members to anyone else, and SHALL say so, not just that a save failed, if the host ever refuses such a change.
- A block between a viewer and a member SHALL leave that member out of the viewer's list.
- Each member row SHALL carry the member's roles, shown only as Owner, Admin or Moderator labels.

#### Scenario: Private member list
- **WHEN** a non-member opens a club
- **THEN** they see the member count and no member rows

#### Scenario: Block
- **WHEN** Alice has blocked Bob and opens a club they're both in
- **THEN** Bob isn't in her member list, and the count still includes him
