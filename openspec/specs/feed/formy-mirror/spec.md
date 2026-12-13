# feed/formy-mirror Specification

## Purpose

Publishes each athlete's Public activities as shared for-my.space records (`space.for-my.activity`) in their repo, exactly as public as the activity already is, so other atproto fitness apps can read them, and follows the shared convention of one record per workout.

## Requirements

### Requirement: Sharing setting
An athlete SHALL be able to turn Share public activities with other apps on or off in Settings, on every platform. It SHALL be off until they turn it on. It SHALL be stored in a record in their `self` space so every client they sign in on follows it, and SHALL NOT be in their repo.

#### Scenario: New athlete
- **WHEN** an athlete who never changed the setting publishes a Public activity
- **THEN** no `space.for-my.activity` record is written

#### Scenario: Setting follows the athlete
- **GIVEN** an athlete who turned the setting on on their phone
- **WHEN** they publish a Public activity from the desktop app
- **THEN** a `space.for-my.activity` record is written for it

### Requirement: Which activities are shared
With the setting on, an activity SHALL have a `space.for-my.activity` record of ours exactly when it is Public, is neither a member of a combined activity nor a `recordingOf` recording, and its rkey holds no for-my record another app wrote. The record SHALL be in the athlete's repo at the activity's rkey.

#### Scenario: Public run
- **WHEN** an athlete with the setting on publishes a Public run at rkey R
- **THEN** their repo holds `space.for-my.activity/R` for it

#### Scenario: Followers activity
- **WHEN** an athlete with the setting on publishes a Followers activity
- **THEN** no `space.for-my.activity` record is written for it

#### Scenario: Combined activity
- **WHEN** an athlete combines two Public recordings into a Public combined activity
- **THEN** the combined activity has a for-my record and neither member has one

### Requirement: Publish only what is public
The for-my record SHALL hold only what the activity's public form shows. A Start time category narrower than Public SHALL write `startedAtPrecision: day`, a start of 12:00 UTC on the local date, and no UTC offset. A narrower Map SHALL write no `polyline`, `altitude` or `location`. A narrower heart rate or power category SHALL leave those metrics out. A narrower category's fields SHALL be left out.

#### Scenario: Hidden start time
- **GIVEN** a Public run started 6:12 AM local on 2026-12-08 with Start time set to Followers
- **WHEN** its for-my record is written
- **THEN** it has `startedAt` `2026-12-08T12:00:00.000Z`, `startedAtPrecision` `day` and no `utcOffsetMinutes`

#### Scenario: Hidden map
- **WHEN** a Public ride's Map category is Only me
- **THEN** its for-my record has no polyline, altitude or location

#### Scenario: Hidden heart rate
- **WHEN** a Public run's heart rate category is Mutuals
- **THEN** its for-my record has no `avgHeartRate` or `maxHeartRate`

### Requirement: Never publish source files or external ids
A for-my record SHALL NOT carry a `sources[].file` or a `sources[].id`. An imported activity's record SHALL carry `sources[]` with the import's service and the SHA-256 of the original file, so other apps can recognise the same workout.

#### Scenario: Imported FIT file
- **WHEN** a Public activity imported from a FIT file is shared
- **THEN** its for-my record has a source with service `file` and `originalFileSha256`, and no file blob

### Requirement: Fit the record to the shared lexicon
The record SHALL use the shared lexicon's units and limits: decimal-string metres and metres per second, a route simplified (not cut off) to at most 1000 points, and one altitude per route point. It SHALL name our app in `createdWith`. A sport with no shared value SHALL use the nearest shared sport, else `other`.

#### Scenario: Long route
- **WHEN** a Public activity's route has 6000 points
- **THEN** its for-my record's polyline spans the whole route in at most 1000 points

### Requirement: Keep the record current
Editing, trimming or changing a detail category of a shared activity SHALL rewrite its for-my record through work queued with the change, so it follows offline edits once they upload.

#### Scenario: Title edited offline
- **WHEN** an athlete edits a shared activity's title while offline
- **THEN** once online, both the activity and its for-my record carry the new title

#### Scenario: Map narrowed
- **WHEN** an athlete narrows a shared activity's Map from Public to Followers
- **THEN** its for-my record is rewritten without route, altitude or location

### Requirement: Remove the record when the activity stops being shared
The for-my record of ours SHALL be deleted when its activity leaves Public, becomes a member of a combined activity, or is deleted, through work queued with that change. Leaving Public SHALL delete it before the activity is written anywhere narrower. Splitting a combined activity SHALL give each Public member its record back.

#### Scenario: Narrowed to Followers
- **WHEN** an athlete changes a shared activity from Public to Followers
- **THEN** its for-my record is deleted along with the move

#### Scenario: Split
- **WHEN** an athlete splits a shared combined activity of two Public members
- **THEN** the combined activity's for-my record is deleted and each member gets one

### Requirement: Turning the setting on or off
Turning the setting on SHALL write for-my records for all of the athlete's activities that qualify. Turning it off SHALL delete every for-my record our app wrote for them and SHALL leave other apps' records alone. Both SHALL be queued work that survives the app closing.

#### Scenario: Turned on with history
- **GIVEN** an athlete with 300 Public activities
- **WHEN** they turn the setting on
- **THEN** each of the 300 that qualifies gets a for-my record

#### Scenario: Turned off
- **WHEN** an athlete turns the setting off
- **THEN** every `space.for-my.activity` in their repo whose `createdWith` names our app is deleted

### Requirement: Reuse another app's record for the same workout
Before a new activity is first saved, the client SHALL look among the athlete's for-my records starting within a day of it for one another app wrote that is the same workout by the shared rules. On a unique match whose rkey holds no activity of ours, the new activity SHALL take that rkey and SHALL NOT write a for-my record.

#### Scenario: Race already synced to another app
- **GIVEN** another app wrote `space.for-my.activity/K` for a marathon
- **WHEN** the athlete imports the same marathon's FIT file here
- **THEN** the new activity is saved at rkey K and the other app's record is unchanged

#### Scenario: Lookup fails
- **WHEN** the athlete's for-my records can't be read before saving
- **THEN** the activity is saved with a new rkey and, with the setting on, writes its own for-my record

### Requirement: Never edit another app's record
The client SHALL NOT create, rewrite or delete a for-my record another app wrote, except when deleting the activity at its rkey.

#### Scenario: Editing an activity sharing another app's rkey
- **GIVEN** an activity at rkey K, where another app wrote the for-my record K
- **WHEN** the athlete edits its title
- **THEN** the for-my record K is not changed

### Requirement: Delete means delete everywhere
Deleting an activity SHALL delete the for-my record at its rkey, whichever app wrote it, queued with the delete. The delete confirmation SHALL say so when another app wrote it.

#### Scenario: Deleting a workout another app also holds
- **GIVEN** an activity at rkey K with a for-my record K another app wrote
- **WHEN** the athlete deletes the activity
- **THEN** the confirmation says it will also disappear from other apps, and both records are deleted

### Requirement: Let other apps link back
Our OAuth client metadata SHALL include `space.for-my.activity_url_template`, an https URL on our app's link host with `{did}` and `{rkey}`, that opens the activity in the app or on the web.

#### Scenario: Another app links back
- **WHEN** another app expands our template for did D and rkey R
- **THEN** the link opens activity `at://D/app.activitytracker.feed.activity/R` here

### Requirement: Every one of our clients names our app
A shared record written from any of our clients, the web app's hosted client included, SHALL name a client id the AppView counts as ours, so editing, withdrawing and adopting treat it as our app's.

#### Scenario: Written from the web
- **WHEN** an athlete with sharing on saves a Public activity from the web app on a non-loopback origin
- **THEN** its `space.for-my.activity` names the web client id, and the AppView counts it as ours
