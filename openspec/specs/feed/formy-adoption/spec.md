# feed/formy-adoption Specification

## Purpose

Lets an athlete turn workouts other apps published with for-my.space into activities of their own here. It tells them when another app keeps a public copy of a workout, and removes an activity here when the athlete deletes its shared record in the other app.

## Requirements

### Requirement: Bring a shared activity into the app
On their own shared activity, and only there, an athlete SHALL be offered Bring into the app. It SHALL open the import preview filled from the shared record. Saving SHALL write an activity of theirs at the shared record's rkey, with the visibility and categories they pick, prefilled from their defaults.

#### Scenario: Bringing in a run
- **GIVEN** an athlete's shared run from another app at rkey K
- **WHEN** they choose Bring into the app and save it as Public
- **THEN** their activity `app.activitytracker.feed.activity/K` exists, and the run is listed once, as their activity

#### Scenario: Someone else's shared activity
- **WHEN** a viewer opens another athlete's shared activity
- **THEN** Bring into the app is not offered

### Requirement: Use the attached file when there is one
When the shared record has a source file attached, the preview SHALL read the activity from that file, as an import does, and SHALL keep the shared record's title and description. Without one, the activity SHALL be built from the record's summary figures and route alone.

#### Scenario: Record with a FIT file
- **WHEN** an athlete brings in a shared record with a FIT file attached
- **THEN** the saved activity has the file's streams, laps and devices, the shared record's title, and the file stored as its source

#### Scenario: Summary only
- **WHEN** an athlete brings in a shared record with no file
- **THEN** the saved activity has the record's distance, times, elevation and route, and no streams

### Requirement: Leave the other app's record alone
Bringing a shared activity in SHALL NOT change or delete the other app's for-my record, and SHALL NOT write a for-my record of ours at that rkey.

#### Scenario: Setting on
- **GIVEN** an athlete with Share public activities on
- **WHEN** they bring in a shared activity as Public
- **THEN** the other app's for-my record at that rkey is unchanged and no second for-my record exists

### Requirement: Bring in all
An athlete with shared activities SHALL be offered Bring in all, in Settings and on their own activity list. It SHALL open the batch import flow with every shared activity of theirs not yet brought in. Those that repeat an activity already here SHALL be flagged by its duplicate checks.

#### Scenario: Moving history over
- **GIVEN** an athlete with 120 shared activities, 3 of which repeat activities already here
- **WHEN** they choose Bring in all
- **THEN** the batch import lists 120 activities and flags those 3 as duplicates

### Requirement: Say when another app keeps a public copy
When an activity's rkey holds a public for-my record another app wrote, Edit and every visibility and category picker for it SHALL say that the workout stays public in that app, naming it, whatever is chosen here.

#### Scenario: Narrowing a brought-in activity
- **GIVEN** an activity brought in from Kimbia at rkey K
- **WHEN** the athlete opens its visibility picker
- **THEN** the picker says the workout stays public in Kimbia

#### Scenario: Our own for-my record
- **WHEN** the for-my record at an activity's rkey is one our app wrote
- **THEN** no such notice is shown

### Requirement: Follow deletes in the other app
While the athlete's Delete here when deleted in another app setting is on, which it is by default, when another app's for-my record at an rkey holding an activity of the athlete's is deleted, the athlete's client SHALL delete that activity, as deleting it here would. It SHALL first confirm that the PDS reports the record as not found. A failed or uncertain read SHALL leave the activity.

#### Scenario: Deleted in Kimbia
- **GIVEN** an activity at rkey K that shares K with a Kimbia for-my record
- **WHEN** the athlete deletes the workout in Kimbia and next opens the app
- **THEN** the activity at K is deleted with its streams, track and source

#### Scenario: Setting off
- **GIVEN** an athlete who turned Delete here when deleted in another app off
- **WHEN** they delete a workout in Kimbia that shares its rkey with an activity here
- **THEN** the activity here is kept

#### Scenario: Unknown writer
- **WHEN** a for-my record that names no writing app is deleted at an rkey holding an activity of the athlete's
- **THEN** the activity is kept

#### Scenario: PDS unreachable
- **WHEN** the client can't read the athlete's repo to confirm the delete
- **THEN** the activity is kept, and the check is tried again at the next session start

### Requirement: Tell only the owner about such deletes
The AppView SHALL remember, for each athlete, which rkeys holding their activities lost another app's for-my record. It SHALL serve that list only to that athlete and SHALL forget an entry once the activity is gone or the record reappears.

#### Scenario: Another viewer
- **WHEN** anyone but the athlete asks for that athlete's list
- **THEN** the request is refused
