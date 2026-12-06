## MODIFIED Requirements

### Requirement: Clubs are created with an events space
Creating a club SHALL also create its calendar space (`community.lexicon.calendar.collection`) and its details space (`app.activitytracker.space.clubEvents`), with the policies clubs/club-events gives them, as part of the same create. A failed create SHALL be retried as `A failed create is retried, never duplicated` says.

#### Scenario: Created with events
- **WHEN** Alice creates a club
- **THEN** the club has a calendar space and a details space, and its Events tab shows "No upcoming events" rather than "Turn on events"

#### Scenario: Events space fails
- **WHEN** provisioning succeeds but creating either events space fails
- **THEN** the app reports the failure, and retrying finishes the same club with both spaces

#### Scenario: Moderator signs in as the club
- **WHEN** a moderator signs in to the club's account to create an event
- **THEN** the session lets them write events in the calendar space and event details in the details space

## ADDED Requirements

### Requirement: The club's group session writes events in both spaces
For owners, admins and moderators, the club's group session SHALL be able to create the calendar space and the details space, to write events in the calendar space, and to write event details in the details space.

#### Scenario: Admin turns events on
- **WHEN** an admin acting as a club that has only its details space turns on events
- **THEN** the session creates the calendar space, and the club's events can then be written there
