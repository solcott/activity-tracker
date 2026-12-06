## MODIFIED Requirements

### Requirement: What the AppView keeps from events
From a club's calendar space the AppView SHALL store only:
- its events, from the club's own copy
- members' RSVPs, from their copies

From its details space it SHALL store only:
- event details and the club's labels, from the club's own copy
- members' pace groups, from their copies

Beside them it SHALL store:
- the links it derives between events and attendees' activities
- each member's calendar feed token, as a hash

It SHALL drop a member's feed token when they leave the club.

#### Scenario: Access removed
- **WHEN** an owner removes the AppView's `app` membership
- **THEN** within 24 hours the AppView no longer holds or serves that club's events, RSVPs or activity links

#### Scenario: Member leaves
- **WHEN** a member with a private calendar feed leaves the club
- **THEN** the AppView no longer holds their feed token

#### Scenario: Event details without an event
- **WHEN** the details space holds event details whose key names no event in the calendar space
- **THEN** the AppView serves nothing for them

## ADDED Requirements

### Requirement: The AppView reads events from both spaces during the move
Until a club's events have moved (clubs/club-events), the AppView SHALL also read events and RSVPs from the club's details space. Where the calendar space holds a copy with the same key as an original in the details space, it SHALL serve the copy in place of the original.

#### Scenario: Event in both spaces
- **WHEN** a club's details space and calendar space both hold an event with the same key
- **THEN** the AppView serves the calendar space's event, once

### Requirement: The AppView drops an events space it can no longer read
When the AppView stops being able to read a club's calendar space or details space, for any reason, it SHALL keep serving that space's records for at most 24 hours, then drop them. An event whose calendar-space record is dropped SHALL be dropped with its RSVPs and links.

#### Scenario: Calendar space no longer readable
- **WHEN** the AppView can still read a club's details space but not its calendar space
- **THEN** within 24 hours it no longer serves that club's events, their RSVPs or their activity links
