# Spec Delta

## MODIFIED Requirements

### Requirement: Only club records are indexed
From a club's spaces the AppView SHALL index only:
- `meta`, `members`: `org.atgrp.about`, `config`, `rule`, `role`, `membership`, `confirmation`
- club space: `club.profile`, `club.goal`
- discussions: members' `club.thread`, `feed.comment`, `feed.like`; the club's `club.pin`
- events: the club's `calendar.event`, `club.eventDetails`; members' `calendar.rsvp`, `club.rsvpDetails`

#### Scenario: Other collection
- **WHEN** a club's `meta` space holds a record of another collection
- **THEN** the AppView doesn't index it

#### Scenario: Activity in the discussion space
- **WHEN** a member writes a `feed.activity` into a club's discussion space
- **THEN** the AppView doesn't index or serve it

#### Scenario: Thread in the events space
- **WHEN** a member writes a `club.thread` into a club's events space
- **THEN** the AppView doesn't index or serve it

#### Scenario: Club goal
- **WHEN** the club writes a `club.goal` into its club space
- **THEN** the AppView indexes it as one of the club's goals

#### Scenario: Goal in a member's copy
- **WHEN** a member writes a `club.goal` into their own copy of the club space
- **THEN** the AppView doesn't index or serve it
