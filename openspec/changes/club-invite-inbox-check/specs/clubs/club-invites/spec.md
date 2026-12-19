# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
