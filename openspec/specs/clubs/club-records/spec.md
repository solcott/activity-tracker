# clubs/club-records Specification

## Purpose

Defines a club's records: which `org.atgrp` records and which of the app's own records describe a club, where each one lives, how the AppView discovers and syncs clubs, and what it stores and serves from them.

## Requirements

### Requirement: A club is a standard Atmosphere group
A club SHALL be an Atmosphere group. Its name, description, avatar and website SHALL be its `org.atgrp.about`, its join policy its `org.atgrp.config`, and its rules its `org.atgrp.rule` records. The app SHALL write these records only in the form the `org.atgrp` lexicons define, and SHALL NOT add fields to them. A club the app creates SHALL be readable and joinable by any app that follows the Atmosphere Groups spec.

#### Scenario: Read by another app
- **WHEN** another Atmosphere Groups app opens a club made here
- **THEN** it shows the club's name, description, avatar and join policy

### Requirement: The club profile holds the app's own details
A club's sports, home location, home area, cover photo, kind and whether it shows its members SHALL be one `app.activitytracker.club.profile` record, keyed `self`, in the club's `app.activitytracker.space.club` space:
- `sports`: one or more sport groups, an open enum.
- `homeLocation`: a point rounded to about 1 km, plus a place name.
- `homeArea`: an optional bounding box.
- `cover`: an optional image of at most 2 MB.
- `kind`: `club` or `organization`, an open enum.

#### Scenario: Profile follows meta's audience
- **WHEN** a Private club's profile is read by someone who isn't a member
- **THEN** the host refuses the read, as it refuses that reader the club's `meta`

### Requirement: The club profile says whether members are shown
The club profile's `membersShown` SHALL say whether non-members may see the members who chose to be listed (clubs/club-membership); absent means not shown.

#### Scenario: Members shown is the profile's
- **WHEN** an owner turns on Show members to anyone
- **THEN** the club's profile record carries `membersShown`, and the club's `members` space policy is unchanged

### Requirement: A club without a profile still shows
A club without the club profile record SHALL show with no sports, place or cover.

#### Scenario: Club from another app
- **WHEN** a club created by another app has no club profile
- **THEN** its page shows its about with no sports, place or cover, and search doesn't list it by sport or place

### Requirement: A missing or unknown kind reads as a club
A club profile with no `kind`, or with a value the reader doesn't know, SHALL read as `club`.

#### Scenario: Unknown kind
- **WHEN** a club profile's `kind` is a value this client doesn't know
- **THEN** the club shows as an ordinary club

### Requirement: The AppView discovers clubs
- The AppView SHALL treat an `org.atgrp.declaration` seen in any repo on Jetstream as a club to sync.
- It SHALL also accept `app.activitytracker.club.notifyClub`, called with the caller's service auth and naming a club, and SHALL then try to sync that club.
- Repeated notices SHALL be harmless. A notice naming an account with no group spaces SHALL be ignored.

#### Scenario: Created here
- **WHEN** a club is created and the client calls `notifyClub`
- **THEN** the AppView syncs the club, and its page loads from the AppView

#### Scenario: Not a group
- **WHEN** `notifyClub` names an ordinary athlete's DID
- **THEN** nothing is synced

### Requirement: The AppView syncs a club's meta and members spaces
The AppView SHALL sync a club's `meta`, `members`, club, discussion and events spaces as it syncs athletes' spaces (spaces/appview-syncer). It SHALL read with the `app` role where it holds it, and otherwise only what the space's policy lets anyone read. A club whose `meta` can't be read SHALL be served as unavailable.

#### Scenario: Limited club
- **WHEN** a club on another host gives the AppView no role but its `meta` is publicly readable
- **THEN** its page shows its about and join controls, says its members aren't shared with Activity Tracker, and search doesn't list it

#### Scenario: Unavailable club
- **WHEN** neither space of a club can be read
- **THEN** opening its link shows that the club is unavailable in Activity Tracker

#### Scenario: Discussion space synced
- **WHEN** a member writes a thread into their copy of a club's discussion space
- **THEN** the AppView indexes it once notified, as it does for athletes' spaces

#### Scenario: Events space synced
- **WHEN** a member writes an RSVP into their copy of a club's events space
- **THEN** the AppView indexes it once notified, as it does for athletes' spaces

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

### Requirement: What the AppView keeps and drops
The AppView SHALL store a club's about, config, profile, rules, roles and memberships, and its discussions and events as below, and nothing else from its spaces. A lone membership or confirmation is kept only to pair them, and only confirmed members are served. It SHALL NOT store join requests or invites. When it stops being able to read a club's `members` space, for any reason, it SHALL keep serving the last synced club for at most 24 hours, then drop its members.

#### Scenario: Access removed
- **WHEN** an owner removes the AppView's `app` membership
- **THEN** within 24 hours the AppView no longer holds or serves that club's member list

### Requirement: What the AppView keeps from discussions
From a club's discussion space the AppView SHALL store only its threads, pins, and the comments and likes there. When it stops being able to read that space, for any reason, it SHALL keep serving them for at most 24 hours, then drop them.

#### Scenario: Access removed
- **WHEN** an owner removes the AppView's `app` membership
- **THEN** within 24 hours the AppView no longer holds or serves that club's threads or their comments and likes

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

### Requirement: A club's rules to whoever may join it
The AppView SHALL serve a club's rules, each rule's title and text alone, in `getClub` to any signed-in viewer who may see the club page: anyone for a Public or Unlisted club, and its members and invitees for a Private one. It SHALL serve nothing else from the club's `members` space to non-members.

#### Scenario: A non-member reads the rules before joining
- **WHEN** bob, signed in and not a member, opens Lone Peak Riders, a Public club with two rules and a members list shown only to members
- **THEN** `getClub` gives him both rules' titles and texts, and no member rows

#### Scenario: A Private club
- **WHEN** carol, neither a member nor invited, asks for a Private club
- **THEN** she gets no rules

### Requirement: The AppView drops an events space it can no longer read
When the AppView stops being able to read a club's events space, for any reason, it SHALL keep serving its events for at most 24 hours, then drop the events, RSVPs and links. A club's retired `app.activitytracker.space.clubEvents` space counts as one it can no longer read.

#### Scenario: Old events space after the switch
- **WHEN** a club still has an `app.activitytracker.space.clubEvents` space from before the switch
- **THEN** within 24 hours the AppView no longer serves the events, RSVPs or links it read from there

### Requirement: The AppView knows who has an inbox
The AppView SHALL record that an athlete has an `org.atgrp.inbox` only when that athlete announces their own inbox with service auth from its authority. An announcement naming any other athlete's inbox, or any other space type, SHALL be refused. Announcing SHALL be idempotent. The AppView SHALL NOT read, join or sync the inbox, and SHALL keep nothing of it but the fact and when it was last announced.

#### Scenario: Own inbox
- **WHEN** Bob's app announces `at:space/{Bob}/org.atgrp.inbox/self` with Bob's service auth
- **THEN** the AppView records that Bob has an inbox, and holds no record from it

#### Scenario: Someone else's inbox
- **WHEN** Alice's app announces Bob's inbox with Alice's service auth
- **THEN** the AppView refuses it, and records nothing for Bob

### Requirement: The inbox fact follows the account
The AppView SHALL drop an athlete's inbox fact when their account is deleted, and SHALL NOT tell it while the account is taken down, suspended or deactivated.

#### Scenario: Account deleted
- **WHEN** Bob deletes his account
- **THEN** the AppView no longer records that he has an inbox

#### Scenario: Account taken down
- **WHEN** Bob's account is taken down, and later made active again
- **THEN** no one is told he has an inbox while it's down, and club managers are told again once it's active

### Requirement: Only club managers learn who has an inbox
The AppView SHALL tell whether an athlete has an inbox only to a signed-in caller who is an owner, admin or moderator of the club they are inviting to, and only about athletes not in a block with that caller. Every other caller SHALL get no answer about it, with no difference between athletes who have an inbox and those who don't.

#### Scenario: A club moderator inviting
- **WHEN** a moderator of Alice's club lists athletes to invite to it
- **THEN** each athlete listed says whether they have an inbox

#### Scenario: A member who manages nothing
- **WHEN** a member with no role in the club asks the same query for that club
- **THEN** no athlete's inbox is told, for one who has an inbox or one who doesn't

#### Scenario: A blocked athlete
- **WHEN** an admin of Alice's club and Eve are in a block
- **THEN** the admin isn't told whether Eve has an inbox

### Requirement: A description's mentions are kept beside it
The mentions in a club's description SHALL be kept in its club profile, at most 20, together with a fingerprint of the words they belong to, since the description is the group's own record, to which the app adds nothing. They SHALL be served and shown only while the description reads exactly as it did when they were saved. Otherwise it SHALL be served as plain text.

#### Scenario: Another app changes the description
- **WHEN** an app that knows nothing of our club profile rewrites the group's description
- **THEN** the new description is served with no mentions, and Edit club opens it with none

#### Scenario: Changed back
- **WHEN** the description is then put back word for word
- **THEN** its mentions are links again

#### Scenario: Only the name changes
- **WHEN** another app changes the group's name and leaves its description
- **THEN** the mentions stay links

#### Scenario: The records arrive in either order
- **WHEN** the AppView holds the new profile and not yet the new description
- **THEN** it serves the earlier description as plain text until the other arrives
