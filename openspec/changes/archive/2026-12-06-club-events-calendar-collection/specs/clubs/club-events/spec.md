## MODIFIED Requirements

### Requirement: A club has one events space
A club's events SHALL live in one `community.lexicon.calendar.collection` space (the events space), key `self`, created by the club. It SHALL hold:
- the club's events (`community.lexicon.calendar.event`), event details and labels about events and RSVPs, in the club's own copy
- members' RSVPs (`community.lexicon.calendar.rsvp`) and RSVP details, in their own copies

Only the club's members and the AppView SHALL read the space. A detail record SHALL have the key of the event or RSVP it extends.

#### Scenario: Public club's space
- **WHEN** a Public club has an events space
- **THEN** the space is readable by its members and the AppView, and by no one else

#### Scenario: Another calendar app reads a club's events
- **WHEN** a member opens a calendar app that reads `community.lexicon.calendar.collection` spaces, signed in with a grant for that space type
- **THEN** that app finds the club's events and the member's own RSVPs in the club's events space, and our detail records beside them change nothing it shows

### Requirement: Admins turn events on for an existing club
A club with no events space SHALL show its owners and admins a "Turn on events" action on the Events tab. That action SHALL create the space with the policy clubs/club-events gives it and admit the AppView to read it. Members SHALL see "Events aren't on for this club yet" instead.

#### Scenario: Admin turns them on
- **WHEN** an admin of a club created before events taps "Turn on events"
- **THEN** the club gains its events space, and the tab shows "No upcoming events" with New event

#### Scenario: Group session lacks the new scope
- **WHEN** the admin's group session was granted before the calendar space type was used for events
- **THEN** the app asks them to sign in as the club again, creates nothing, and turns events on once they have

### Requirement: Members RSVP in their own copy
A confirmed member SHALL answer an event with Going, Maybe or Not going. The answer SHALL be a `community.lexicon.calendar.rsvp` in their own copy of the events space, naming the event and keyed with its key, so changing an answer replaces the record. Maybe SHALL be written as `interested`. When the event has pace groups, Going or Maybe SHALL carry the chosen group in an `app.activitytracker.club.rsvpDetails` record with the same key, in the same copy.

#### Scenario: Going with a pace group
- **WHEN** bob, a member, answers Going in the Fast group
- **THEN** his copy of the events space holds one RSVP keyed like the event with status going, and an RSVP details record with that key naming Fast

#### Scenario: Changing an answer
- **WHEN** bob changes his answer to Not going
- **THEN** his RSVP for that event is replaced, not added to

#### Scenario: Answer from another calendar app
- **WHEN** bob answers Going from another calendar app, which writes no RSVP details
- **THEN** he is counted as Going with no pace group

### Requirement: RSVP writes need the space scope
A client SHALL refuse an RSVP, before writing anything, when the session's `space:` scope for `community.lexicon.calendar.collection` doesn't name both the RSVP collection and the RSVP details collection. It SHALL report that the member needs to sign in again and keep the answer they chose.

#### Scenario: Session from before events
- **WHEN** a member whose session predates the calendar space grant taps Going
- **THEN** nothing is written, and the app asks them to sign in again

## ADDED Requirements

### Requirement: The events space's policy
The events space's policy SHALL make every member role a reader and a writer, give `owner`, `admin` and `moderator` the permission to write as the club, and make `app` only a reader. Our clients' grants for the space SHALL name each collection they write, since the space type's declaration names only events and RSVPs.

#### Scenario: Member answers an event
- **WHEN** a member answers an event and picks a pace group
- **THEN** their RSVP and their RSVP details are both written to their own copy of the events space

#### Scenario: The AppView only reads
- **WHEN** the AppView syncs a club's events space
- **THEN** it reads it, and the policy lets it write nothing there
