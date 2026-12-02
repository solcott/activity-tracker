# Spec Delta

## MODIFIED Requirements

### Requirement: Invitees see their pending invites
The AppView SHALL serve a signed-in athlete the invites naming them that are pending and not lapsed, newest first, with paging, each with the inviter and a summary of the activity. The invitee's Inbox (`graph/people-inbox`) SHALL list those they haven't declined under Activity invites, and its entry on their own profile SHALL count them among what's waiting.

#### Scenario: Inbox
- **WHEN** Alice and Dan each invite Bob to a ride, and Bob's policy is `open`
- **THEN** Bob's profile shows Inbox with 2, and its Activity invites lists both rides, newest first

#### Scenario: Nothing pending
- **WHEN** Bob has no pending invites and his policy is `open`
- **THEN** his profile shows no Inbox entry

### Requirement: Declining is private
Declining SHALL write an `feed.activityInviteDecline` naming the invite to the invitee's `self` space and nowhere else, and the AppView SHALL NOT store it. A declined invite SHALL leave the invitee's pending list and count. The invitee SHALL be able to accept a declined invite later from the Inbox's Declined section while it hasn't lapsed.

#### Scenario: Decline
- **WHEN** Bob declines Alice's invite
- **THEN** his Inbox count drops by one, the invite shows under Declined, and nothing Alice is served says he declined

#### Scenario: Accept after declining
- **WHEN** Bob opens Declined and accepts Alice's invite
- **THEN** his copy is created as for any accept

### Requirement: Accept invite is native on iOS
On iOS Join activity SHALL be a native page under the system's navigation bar drawing the native activity form as the shared page does: the inviter's person row, the map-and-figures card with the route as the line preview, the intro as an explanation, the overlap warning, the copy's title, the native visibility choices, and Join and, when the session can, Decline, held while either runs. An invite that is gone SHALL say so.

#### Scenario: Accepting
- **WHEN** alice opens Bob's invite to his ride on iOS, keeps the title and taps Join
- **THEN** her copy is published with the visibility she chose, and the page goes back

#### Scenario: A gone invite
- **WHEN** alice opens an invite Bob cancelled
- **THEN** the native page says the invite is no longer available

## ADDED Requirements

### Requirement: Join activity uses the shared activity form
Join activity SHALL be drawn as the shared activity form (`record/record-screen-layout`'s Save step form), narrowed to what a copy may hold:
- who added the athlete, as their person row;
- the map-and-figures card from the invite's route and figures;
- Title, prefilled from the original's;
- Who sees it, with the copy's category visibilities prefilled from the athlete's defaults.

It SHALL offer no Photos, Gear, Sport or description. The intro on what's copied and left out SHALL be one line with More. The overlap warning SHALL stay visible. Join SHALL be the page's one filled action, and Decline a quiet text action shown only when the session can decline.

#### Scenario: Opening an invite
- **WHEN** alice opens Bob's invite to "Gravel loop"
- **THEN** the page shows Bob's row, the route and figures, Title reading "Gravel loop", Who sees it, the intro's one line with More, Join and Decline

#### Scenario: No extra strips
- **WHEN** alice opens any invite
- **THEN** the form has no Photos, Gear, Sport or description

## REMOVED Requirements

### Requirement: The invites list is native on iOS
**Reason**: The Activity invites page is replaced by the Inbox's Activity invites and Declined sections.
**Migration**: `graph/people-inbox` ("The Inbox is native on iOS", "The Inbox's Declined section") covers the native list, its notes and its empty states.

### Requirement: Answering invites on iOS
**Reason**: Invites are answered on the Inbox's decision cards.
**Migration**: `graph/people-inbox` ("Requests and invites are decision cards", "Signing in again for declines") keeps View, Decline, the in-flight and the sign-in-again behaviour.
