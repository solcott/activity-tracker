## MODIFIED Requirements

### Requirement: A club has one events space
A club's events SHALL live in two spaces, each key `self` and created by the club:
- a `community.lexicon.calendar.collection` space (the calendar space), holding its events and members' RSVPs
- an `app.activitytracker.space.clubEvents` space (the details space), holding event details, RSVP details and the club's labels about events and RSVPs

Only the club's members and the AppView SHALL read either space. A detail record SHALL have the key of the event or RSVP it extends.

#### Scenario: Public club's space
- **WHEN** a Public club has events
- **THEN** its calendar space and its details space are readable by its members and the AppView, and by no one else

#### Scenario: Another calendar app reads a club's events
- **WHEN** a member opens a calendar app that reads `community.lexicon.calendar.collection` spaces, signed in with a grant for that space type
- **THEN** that app finds the club's events and the member's own RSVPs in the club's calendar space, without our details

### Requirement: Admins turn events on for an existing club
A club missing either events space SHALL show its owners and admins a "Turn on events" action on the Events tab. That action SHALL create whichever space is missing, with the policy above, and admit the AppView to read it. Members SHALL see "Events aren't on for this club yet" instead.

#### Scenario: Admin turns them on
- **WHEN** an admin of a club created before events taps "Turn on events"
- **THEN** the club gains its calendar and details spaces, and the tab shows "No upcoming events" with New event

#### Scenario: Club with only the old events space
- **WHEN** an admin of a club that has a details space but no calendar space taps "Turn on events"
- **THEN** only the calendar space is created, and the club's events are copied into it

#### Scenario: Group session lacks the new scope
- **WHEN** the admin's group session was granted before the calendar space existed
- **THEN** the app asks them to sign in as the club again, creates nothing, and turns events on once they have

### Requirement: Members RSVP in their own copy
A confirmed member SHALL answer an event with Going, Maybe or Not going. The answer SHALL be a `community.lexicon.calendar.rsvp` in their own copy of the club's calendar space, naming the event and keyed with its key, so changing an answer replaces the record. Maybe SHALL be written as `interested`. When the event has pace groups, Going or Maybe SHALL carry the chosen group in an `app.activitytracker.club.rsvpDetails` record with the same key in their own copy of the details space.

#### Scenario: Going with a pace group
- **WHEN** bob, a member, answers Going in the Fast group
- **THEN** his copy of the calendar space holds one RSVP keyed like the event with status going, and his copy of the details space holds an RSVP details record with that key naming Fast

#### Scenario: Changing an answer
- **WHEN** bob changes his answer to Not going
- **THEN** his RSVP for that event is replaced, not added to

#### Scenario: Answer from another calendar app
- **WHEN** bob answers Going from another calendar app, which writes no RSVP details
- **THEN** he is counted as Going with no pace group

### Requirement: RSVP writes need the space scope
A client SHALL refuse an RSVP, before writing anything, when the session's `space:` scope doesn't cover the calendar space's RSVP collection and the details space's RSVP details collection. It SHALL report that the member needs to sign in again and keep the answer they chose.

#### Scenario: Session from before events
- **WHEN** a member whose session predates events, or the calendar space grant, taps Going
- **THEN** nothing is written, and the app asks them to sign in again

## ADDED Requirements

### Requirement: The events spaces' policy
Each events space's policy SHALL make every member role a reader and a writer, give `owner`, `admin` and `moderator` the permission to write as the club, and make `app` only a reader.

#### Scenario: Member answers an event
- **WHEN** a member answers an event and picks a pace group
- **THEN** their RSVP is written to their own copy of the calendar space and their pace group to their own copy of the details space

#### Scenario: The AppView only reads
- **WHEN** the AppView syncs a club's events spaces
- **THEN** it reads both, and the policy lets it write to neither

### Requirement: Existing events move to the calendar space once
A club's events and event details written before the calendar space existed SHALL be copied once into the calendar space, with the same keys, by the first organiser's client that opens the club with a grant for it. Each member's RSVPs SHALL be copied by their own client the same way. An old event or RSVP SHALL be deleted from the details space only after the AppView lists its copy. Until then the AppView SHALL serve the copy in place of the old one, never both.

#### Scenario: Organiser opens a club after the update
- **WHEN** an admin opens Lone Peak Riders, whose "Saturday dawn patrol" is in its details space
- **THEN** the event is written to the club's calendar space with the same key, and the old one is deleted once the AppView lists the copy

#### Scenario: Member who hasn't updated
- **WHEN** an event has moved but carol's client hasn't copied her RSVP yet
- **THEN** her old RSVP still counts for the moved event

#### Scenario: Copy and original both indexed
- **WHEN** the AppView holds an event's copy and its original at once
- **THEN** it lists the event once
