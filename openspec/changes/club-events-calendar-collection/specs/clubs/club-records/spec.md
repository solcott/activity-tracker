## MODIFIED Requirements

### Requirement: What the AppView keeps from events
From a club's events space, a `community.lexicon.calendar.collection` space, the AppView SHALL store only:
- its events, event details and the club's labels, from the club's own copy
- members' RSVPs with their pace groups, from their copies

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

#### Scenario: Another app's records in the space
- **WHEN** a member's other app writes a collection into the club's events space that the AppView doesn't index
- **THEN** the AppView ignores it

## ADDED Requirements

### Requirement: The AppView drops an events space it can no longer read
When the AppView stops being able to read a club's events space, for any reason, it SHALL keep serving its events for at most 24 hours, then drop the events, RSVPs and links. A club's retired `app.activitytracker.space.clubEvents` space counts as one it can no longer read.

#### Scenario: Old events space after the switch
- **WHEN** a club still has an `app.activitytracker.space.clubEvents` space from before the switch
- **THEN** within 24 hours the AppView no longer serves the events, RSVPs or links it read from there
