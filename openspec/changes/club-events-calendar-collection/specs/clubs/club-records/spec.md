## MODIFIED Requirements

### Requirement: What the AppView keeps from events
From a club's calendar space the AppView SHALL store only its events, from the club's own copy, and members' RSVPs, from their copies. From its details space it SHALL store only event details and the club's labels, from the club's own copy, and members' pace groups, from their copies. Until a club's events have moved (clubs/club-events), it SHALL also read events and RSVPs from the details space, serving a calendar-space copy in place of an original with the same key.

Beside them it SHALL store:
- the links it derives between events and attendees' activities
- each member's calendar feed token, as a hash

It SHALL drop a member's feed token when they leave the club. When it stops being able to read either space, for any reason, it SHALL keep serving that space's records for at most 24 hours, then drop them; an event whose calendar-space record is dropped SHALL be dropped with its RSVPs and links.

#### Scenario: Access removed
- **WHEN** an owner removes the AppView's `app` membership
- **THEN** within 24 hours the AppView no longer holds or serves that club's events, RSVPs or activity links

#### Scenario: Member leaves
- **WHEN** a member with a private calendar feed leaves the club
- **THEN** the AppView no longer holds their feed token

#### Scenario: Event details without an event
- **WHEN** the details space holds event details whose key names no event in the calendar space
- **THEN** the AppView serves nothing for them
