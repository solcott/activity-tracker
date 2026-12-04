## MODIFIED Requirements

### Requirement: The AppView syncs a club's meta and members spaces
The AppView SHALL sync a club's `meta`, `members`, club and discussion spaces as it syncs athletes' spaces (spaces/appview-syncer). It SHALL read with the `app` role where it holds it, and otherwise only what the space's policy lets anyone read. A club whose `meta` can't be read SHALL be served as unavailable.

#### Scenario: Limited club
- **WHEN** a club on another host gives the AppView no role but its `meta` is publicly readable
- **THEN** its page shows its about and join controls, says its members aren't shared with Activity Tracker, and search doesn't list it

#### Scenario: Unavailable club
- **WHEN** neither space of a club can be read
- **THEN** opening its link shows that the club is unavailable in Activity Tracker

#### Scenario: Discussion space synced
- **WHEN** a member writes a thread into their copy of a club's discussion space
- **THEN** the AppView indexes it once notified, as it does for athletes' spaces

### Requirement: Only club records are indexed
From a club's `meta`, `members` and club spaces, the AppView SHALL index only `org.atgrp.about`, `config`, `rule`, `role`, `membership` and `confirmation`, and `app.activitytracker.club.profile` from the club space. From its discussion space it SHALL index only `club.thread`, `feed.comment` and `feed.like` written by members, and `club.pin` written by the club.

#### Scenario: Other collection
- **WHEN** a club's `meta` space holds a record of another collection
- **THEN** the AppView doesn't index it

#### Scenario: Activity in the discussion space
- **WHEN** a member writes a `feed.activity` into a club's discussion space
- **THEN** the AppView doesn't index or serve it

### Requirement: What the AppView keeps and drops
The AppView SHALL store a club's about, config, profile, rules, roles and memberships, and its discussions as below, and nothing else from its spaces; a lone membership or confirmation is kept only to pair them, and only confirmed members are served. It SHALL NOT store join requests or invites. When it stops being able to read a club's `members` space, for any reason, it SHALL keep serving the last synced club for at most 24 hours, then drop its members.

#### Scenario: Access removed
- **WHEN** an owner removes the AppView's `app` membership
- **THEN** within 24 hours the AppView no longer holds or serves that club's member list

## ADDED Requirements

### Requirement: What the AppView keeps from discussions
From a club's discussion space the AppView SHALL store only its threads, pins, and the comments and likes there. When it stops being able to read that space, for any reason, it SHALL keep serving them for at most 24 hours, then drop them.

#### Scenario: Access removed
- **WHEN** an owner removes the AppView's `app` membership
- **THEN** within 24 hours the AppView no longer holds or serves that club's threads or their comments and likes
