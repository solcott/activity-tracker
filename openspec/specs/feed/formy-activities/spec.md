# feed/formy-activities Specification

## Purpose

Shows athletes' workouts that other apps published with the shared for-my.space lexicon (`space.for-my.activity`) as read-only activities, so an athlete's history from other atproto fitness apps appears here without duplicating what they logged with us.

## Requirements

### Requirement: Index shared activities of known athletes
The AppView SHALL index `space.for-my.activity` records from the repo of every account that has an `app.activitytracker.actor.profile`, as they arrive from Jetstream. It SHALL ignore such records in any space, and from accounts with no profile.

#### Scenario: Athlete with a profile logs a run in another app
- **GIVEN** an athlete with an app.activitytracker profile
- **WHEN** another app writes a `space.for-my.activity` record to their repo
- **THEN** the AppView indexes it as a shared activity of that athlete

#### Scenario: Account without a profile
- **WHEN** an account with no app.activitytracker profile writes a `space.for-my.activity` record
- **THEN** the AppView does not index it

### Requirement: Backfill shared activities when a profile appears
When the AppView first indexes an athlete's profile, it SHALL read every `space.for-my.activity` record already in their repo from their PDS and index it as if it had arrived from Jetstream.

#### Scenario: Existing Kimbia user signs up
- **GIVEN** an account whose repo already holds 40 `space.for-my.activity` records
- **WHEN** the AppView indexes their new app.activitytracker profile
- **THEN** all 40 become shared activities of that athlete

### Requirement: Follow edits and deletes
The AppView SHALL replace a shared activity when its record is updated and drop it when the record is deleted or the account's profile is deleted.

#### Scenario: Record deleted in the other app
- **WHEN** a `space.for-my.activity` record is deleted from the repo
- **THEN** the shared activity is no longer served anywhere

### Requirement: Validate shared records as untrusted input
The AppView SHALL drop a shared record that lacks `sport`, `startedAt` or `createdAt`. It SHALL drop an invalid decimal-string field, an `altitude` whose point count differs from the `polyline`'s, and a field over its lexicon bounds, while keeping the rest of the record. It SHALL treat unknown fields and values as absent or open.

#### Scenario: Bad distance string
- **WHEN** a shared record's `distance` is `"1e4"`
- **THEN** the shared activity is indexed without a distance

#### Scenario: Altitude count mismatch
- **WHEN** a shared record's `altitude` decodes to a different number of points than its `polyline`
- **THEN** the shared activity is indexed with its route and without altitude

### Requirement: Map shared sports to the sport catalog
Each shared activity SHALL be shown with the sport from the app's catalog that matches its for-my `sport`, `discipline` and `environment`. A sport the app doesn't know SHALL be shown as a generic activity.

#### Scenario: Trail run
- **WHEN** a shared record has sport `run`, discipline `trail`
- **THEN** it shows as a trail run

#### Scenario: Unknown sport value
- **WHEN** a shared record's sport is a value the catalog has no match for
- **THEN** it shows as a generic activity with its title

### Requirement: Never show our own activity twice
A shared activity SHALL NOT be served while the same athlete has an `app.activitytracker.feed.activity` with the same rkey, at any visibility.

#### Scenario: Our mirror of a public activity
- **GIVEN** an athlete's Public activity at rkey R and a `space.for-my.activity` at rkey R in the same repo
- **WHEN** anyone views the athlete's activities
- **THEN** only the app.activitytracker activity is listed

#### Scenario: Our activity is followers-only
- **GIVEN** an athlete's Followers activity at rkey R and a public `space.for-my.activity` at rkey R
- **WHEN** a viewer who doesn't follow them lists their activities
- **THEN** neither is listed

### Requirement: Hide shared activities that repeat one of ours
A shared activity SHALL NOT be served while the for-my.space same-workout rules pair it with one of the athlete's own activities, compared at that activity's full precision (its exact start and elapsed time from every tier), which is never served. Only a unique match both ways SHALL pair. The rules are: the same original file hash, then the same source service and id, then time overlap and stats by start precision.

#### Scenario: Same race logged in both apps
- **GIVEN** an athlete's activity here from 9:00 AM to 12:30 PM and a shared record from another app starting 9:00 AM with the same elapsed time
- **WHEN** their activities are listed
- **THEN** only the activity here is listed

#### Scenario: Two candidates
- **WHEN** a shared record matches two of the athlete's activities by time and stats
- **THEN** it is not paired, and it is listed as a shared activity

### Requirement: Serve shared activities in feeds
Shared activities SHALL appear, ordered by start with the athlete's other activities, in the athlete's activity list and in timelines of viewers who follow them. They SHALL be hidden wherever the athlete is hidden from the viewer by a block. A mute SHALL hide them as it hides the athlete's activities.

#### Scenario: Follower's timeline
- **GIVEN** a viewer who follows an athlete with a shared ride
- **WHEN** the viewer loads their timeline
- **THEN** the shared ride appears among that athlete's activities by its start

#### Scenario: Blocked viewer
- **WHEN** a viewer the athlete has blocked opens the athlete's activities
- **THEN** no shared activity is listed

### Requirement: Show what a shared record holds and no more
A shared activity's card and page SHALL show its title, description, sport, start, distance, times, elevation, speeds, route and metrics as the record holds them. They SHALL show only the date when `startedAtPrecision` is `day`. They SHALL show no likes, comments, segment efforts, gear, group or photos, and offer no like or comment action.

#### Scenario: Day-precision start
- **WHEN** a shared record has `startedAtPrecision: day`
- **THEN** its card and page show its date without a time of day

#### Scenario: No interactions
- **WHEN** a viewer opens a shared activity
- **THEN** there is no like, comment, segment or gear section

### Requirement: Name the writing app and link back
A shared activity SHALL name the app that wrote it, from the `client_name` in the OAuth client metadata at its `createdWith.clientId`. It SHALL link to the activity in that app when that metadata has a valid `space.for-my.activity_url_template`. With no `createdWith`, or metadata that fails the checks, it SHALL say "Another app" and offer no link.

#### Scenario: App publishes a link template
- **GIVEN** a shared record whose `createdWith.clientId` metadata has a template `https://treeline.world/activity/{did}/{rkey}`
- **WHEN** a viewer opens it
- **THEN** it names Treeline and links to the activity there, with the DID and rkey URL-encoded

#### Scenario: Template on another origin
- **WHEN** the client metadata's template expands to a host that is not the client's origin or registrable domain
- **THEN** no link is shown

### Requirement: Fetch client metadata safely
The AppView SHALL fetch a writing app's client metadata only over https and SHALL refuse loopback, private and link-local addresses and unexpected redirects. It SHALL use the metadata only when its `client_id` equals the record's `createdWith.clientId` exactly. It SHALL cache the result and SHALL NOT fetch once per view.

#### Scenario: client_id mismatch
- **WHEN** the fetched metadata's `client_id` differs from the record's `createdWith.clientId`
- **THEN** the shared activity names "Another app" and shows no link

#### Scenario: Private address
- **WHEN** a `clientId` host resolves to a private IP address
- **THEN** the AppView does not connect to it

### Requirement: A moved activity still hides its shared copy
An activity whose time was corrected (`feed/time-correction`) SHALL be compared with shared activities at both its corrected and its recorded start, so another app's record of the same workout stays hidden after the move. The recorded start SHALL never be served by this.

#### Scenario: Other app kept the wrong time
- **WHEN** another app shared alice's ride at 12:10 AM, hidden here by hers, and she moves hers to 7:10 AM
- **THEN** only her ride is listed
