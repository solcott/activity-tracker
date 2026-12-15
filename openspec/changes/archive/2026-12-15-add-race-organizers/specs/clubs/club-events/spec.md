## ADDED Requirements

### Requirement: An event may be a race
An event's details MAY carry a race: a course and a window (`clubs/race-events`). Only an event of a race organizer's club SHALL count as a race. A race SHALL keep every rule of club events, including who may see it, RSVPs, the cap, series and linking recorded activities.

#### Scenario: Race RSVPs
- **WHEN** a member answers Going to a race
- **THEN** the answer is an ordinary RSVP, and the race board still lists them only once they choose to be shown
