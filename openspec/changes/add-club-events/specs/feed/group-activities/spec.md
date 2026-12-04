## ADDED Requirements

### Requirement: Grouping consent covers club event links
An activity SHALL be linked to a club event (clubs/club-events) only while its athlete's grouping choice is Connected or Anyone and the activity isn't left out of its group. Turning grouping off, or leaving the group on that activity, SHALL drop its event links as it drops its pairs. An event link SHALL NOT pair the activity with other attendees' activities: partners still come only from matching and accepted invites.

#### Scenario: Grouping turned off
- **WHEN** bob's ride is linked to his club's Saturday event and he turns grouping off
- **THEN** the link is dropped, and "Who went" no longer lists his ride

#### Scenario: Attendees not paired by the event
- **WHEN** bob and carol are both linked to the same event, but their rides never came within about 100 m for most of their overlap
- **THEN** neither ride lists the other as a partner

### Requirement: The activity page names its club event
An activity page SHALL show the club event its activity is linked to, opening the event, to viewers who may see that link in the event's "Who went".

#### Scenario: Member views the ride
- **WHEN** a member of bob's club, who may see his ride's map and start time, opens bob's linked ride
- **THEN** the page shows "Lone Peak Riders · Saturday dawn patrol", opening the event

#### Scenario: Non-member views the ride
- **WHEN** someone outside the club opens bob's public ride
- **THEN** the page doesn't name the event
