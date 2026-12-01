# clubs/club-invites Specification

## Purpose

Defines how a club invites athletes: invites written to the invitee's own inbox space, how the invitee sees, accepts and declines them, and how they are revoked and expire.

## ADDED Requirements

### Requirement: Invites go to the invitee's inbox
An owner, admin or moderator SHALL be able to invite an athlete by handle, with an optional message of at most 2000 graphemes. The invite SHALL be an `org.atgrp.invite` written as the club into the invitee's `org.atgrp.inbox` space, which only the invitee can read.

#### Scenario: Invite sent
- **WHEN** Alice invites Bob to her club
- **THEN** Bob's inbox space holds an invite from the club, and no repo holds a record of it

### Requirement: Who can't be invited
The app SHALL NOT offer to invite someone already a member, or someone in a block with the inviter. For someone with no inbox space, it SHALL instead say they need to open Clubs in the app first.

#### Scenario: Already a member
- **WHEN** Alice searches for Bob, who is already in her club, to invite
- **THEN** the app doesn't offer to invite him

#### Scenario: No inbox
- **WHEN** Alice invites an athlete who has never opened Clubs
- **THEN** the app says they need to open Clubs first, and no invite is written

### Requirement: The inbox is created on first use
The first time a signed-in athlete opens Clubs, the app SHALL create their `org.atgrp.inbox` space, writable by anyone and readable only by them, unless it already exists. Failing to create it SHALL NOT block the rest of Clubs.

#### Scenario: First visit
- **WHEN** Bob opens the Clubs tab for the first time
- **THEN** his inbox space exists afterwards

### Requirement: Invitees see and answer their invites
The Clubs tab SHALL show pending invites when there are any. Each invite SHALL show:
- the club
- its message
- its expiry

Accepting SHALL admit the invitee under any join policy and write their confirmation. Declining SHALL delete the invite from their inbox. Expired invites, and invites from clubs the invitee has blocked, SHALL NOT be shown.

#### Scenario: Accept
- **WHEN** Bob accepts an invite to an invite-only club
- **THEN** he is a member, the invite is gone, and the club opens on its page

#### Scenario: Expired
- **WHEN** an invite's `expiresAt` has passed
- **THEN** Bob's invites list doesn't show it

### Requirement: Invites can be revoked
An owner, admin or moderator SHALL be able to see the club's pending invites and revoke one, which deletes it from the invitee's inbox. A revoked invite SHALL NOT admit anyone.

#### Scenario: Revoked before accepting
- **WHEN** Alice revokes Bob's invite and Bob then opens his invites
- **THEN** the invite isn't there, and the invite-only club offers him no way to join
