## MODIFIED Requirements

### Requirement: Clubs are created with an events space
Creating a club SHALL also create its events space, a `community.lexicon.calendar.collection` space with the policy clubs/club-events gives it, as part of the same create. A failed create SHALL be retried as `A failed create is retried, never duplicated` says. The club's group session SHALL be able to create that space and to write events, event details and labels in it, for owners, admins and moderators.

#### Scenario: Created with events
- **WHEN** Alice creates a club
- **THEN** the club has an events space of the community calendar type, and its Events tab shows "No upcoming events" rather than "Turn on events"

#### Scenario: Events space fails
- **WHEN** provisioning succeeds but creating the events space fails
- **THEN** the app reports the failure, and retrying finishes the same club with its events space

#### Scenario: Moderator signs in as the club
- **WHEN** a moderator signs in to the club's account to create an event
- **THEN** the session lets them write events and event details in the events space
