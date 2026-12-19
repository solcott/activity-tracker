# clubs/club-invites Specification

## Purpose

Defines how a club invites athletes: invites written to the invitee's own inbox space, how the invitee answers them in the Inbox, and how they are revoked and expire.

## Requirements

### Requirement: Invites go to the invitee's inbox
An owner, admin or moderator SHALL be able to invite an athlete by handle, with an optional message of at most 2000 graphemes. The invite SHALL be an `org.atgrp.invite` written as the club into the invitee's `org.atgrp.inbox` space, which only the invitee can read.

#### Scenario: Invite sent
- **WHEN** Alice invites Bob to her club
- **THEN** Bob's inbox space holds an invite from the club, and no repo holds a record of it

### Requirement: Who can't be invited
The app SHALL NOT offer to invite someone already a member, or someone in a block with the inviter. It SHALL NOT ask the invitee's PDS whether their inbox space exists: a PDS answers anyone its policy refuses `SpaceNotFound` whether or not the space exists, so asking would turn away athletes who have one. When the club's host refuses an invite because there is no inbox, the app SHALL say they need to open Clubs in the app first.

#### Scenario: Already a member
- **WHEN** Alice searches for Bob, who is already in her club, to invite
- **THEN** the app doesn't offer to invite him

#### Scenario: Inbox not looked for
- **WHEN** Alice invites Carol, who has opened Clubs
- **THEN** the app asks Carol's PDS for no credential to her inbox, the invite is written, and the app shows it as sent

#### Scenario: Host refuses for no inbox
- **WHEN** Alice invites an athlete and the club's host refuses the invite with `SpaceNotFound`
- **THEN** the app says they need to open Clubs first, and no invite is remembered

### Requirement: The inbox is created on first use
The first time a signed-in athlete opens Clubs, the app SHALL create their `org.atgrp.inbox` space, writable by anyone and readable only by them, unless it already exists. Each time the athlete opens Clubs and the inbox exists, the app SHALL tell the AppView that it exists, at most once per session, as that athlete. Failing to create it or to tell the AppView SHALL NOT block the rest of Clubs.

#### Scenario: First visit
- **WHEN** Bob opens the Clubs tab for the first time
- **THEN** his inbox space exists afterwards, and the AppView knows he has one

#### Scenario: Inbox made before announcing
- **WHEN** Carol made her inbox before the app announced inboxes, and opens Clubs after updating
- **THEN** the AppView knows she has one, and club managers can invite her

#### Scenario: AppView unreachable
- **WHEN** Bob opens Clubs while the AppView doesn't answer the announcement
- **THEN** Clubs loads as usual, and the app announces again the next session he opens Clubs

### Requirement: Invitees answer their invites in the Inbox
Club invites SHALL be answered in the Inbox (`graph/people-inbox`), not on a page of their own. Each pending invite SHALL be a decision card with the club's row, "Invites you to join", its message, its expiry, Decline and Accept. Accepting SHALL admit the invitee under any join policy, write their confirmation, and leave the invite out of every list on that account. Expired invites, and invites from clubs the AppView doesn't serve the invitee (blocked or gone), SHALL NOT be shown.

#### Scenario: Accept
- **WHEN** Bob accepts an invite to an invite-only club in the Inbox
- **THEN** he is a member, the invite leaves the Inbox, and the club opens on its page

#### Scenario: Expired
- **WHEN** an invite's `expiresAt` has passed
- **THEN** Bob's Inbox doesn't show it

### Requirement: The Clubs tab points to the Inbox
While any club invites are pending, the Clubs tab's Your clubs view SHALL lead with one invite row, in the Inbox's tint, opening the Inbox. With one invite it SHALL name the club with its avatar, sports and member count; with several it SHALL show their count.

#### Scenario: One invite
- **WHEN** Bob has one pending club invite and opens the Clubs tab
- **THEN** the invite row names that club, and tapping it opens the Inbox

#### Scenario: Several invites
- **WHEN** Bob has three pending club invites
- **THEN** the invite row reads "3 club invites" and opens the Inbox

### Requirement: Declined invites can still be accepted
The participation scope can't delete a club's record from the invitee's inbox. So declining SHALL mark the invite declined on that account, and the Inbox's Declined section SHALL list it with Accept until it expires or the club revokes it.

#### Scenario: Decline, then accept
- **WHEN** Bob declines an invite, then opens the Inbox's Declined section
- **THEN** the invite is listed there with Accept, and accepting it admits him

### Requirement: Older sessions can decline but not accept
A session without the participation scope SHALL be able to decline a club invite but not accept one, and the Inbox SHALL ask it once to sign in again.

#### Scenario: A session from before clubs
- **WHEN** Bob's session was signed in before the participation scope was in its grant
- **THEN** the Inbox asks him once to sign in again, and his club invite cards offer Decline but not Accept

### Requirement: Invites can be revoked
An owner, admin or moderator SHALL be able to see the club's pending invites and revoke one, which deletes it from the invitee's inbox. A revoked invite SHALL NOT admit anyone.

#### Scenario: Revoked before accepting
- **WHEN** Alice revokes Bob's invite and Bob then opens his Inbox
- **THEN** the invite isn't there, and the invite-only club offers him no way to join

### Requirement: Invite people searches like the app's other searches
Invite people's search for athletes SHALL be the app's search field, as Add people, Find athletes and Settings use: on Android, desktop and web a field with a search icon, its placeholder and a clear button while it holds text; on iOS the system search field in the navigation bar.

#### Scenario: Clearing a search
- **WHEN** an organizer types "ali" in Invite people on Android and taps the clear button
- **THEN** the field empties and the list goes back to the athletes the organizer follows

#### Scenario: Searching on iOS
- **WHEN** an organizer opens Invite people on iOS
- **THEN** the search field shows in the navigation bar with its prompt, as on Add people

### Requirement: Invite people shows who can't receive an invite yet
Invite people SHALL ask the AppView which of the athletes it lists have announced an inbox. An athlete the AppView says has none SHALL show "Needs to open Clubs first" in place of Invite, and the app SHALL write no invite for them. When the AppView can't answer, Invite people SHALL offer Invite as it did before.

#### Scenario: Never opened Clubs
- **WHEN** Alice searches for Dave, who has never opened Clubs, to invite
- **THEN** Dave's row says "Needs to open Clubs first" with no Invite, and no invite is written

#### Scenario: Opened Clubs
- **WHEN** Alice searches for Carol, whose app announced her inbox
- **THEN** Carol's row offers Invite

#### Scenario: AppView can't answer
- **WHEN** Alice opens Invite people and the AppView fails to say who has an inbox
- **THEN** every athlete who isn't a member or blocked is offered Invite
