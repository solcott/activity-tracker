# Spec Delta

## ADDED Requirements

### Requirement: Every athlete write is queued
Every write the athlete makes to their own repo or tier spaces SHALL be queued on the device and applied by the outbox, not sent while the screen waits. This SHALL include visibility changes, profile and units saves, follows, follow approvals and declines, gear, activity invites, and settings records. Saving privacy zones and the grouping choice, writes made as a club account, and deleting the account SHALL NOT be queued.

#### Scenario: Follow while offline
- **WHEN** the athlete follows another athlete while the device has no connection
- **THEN** the profile shows Following at once, and the follow is published when the connection comes back

#### Scenario: Zones stay immediate
- **WHEN** the athlete saves privacy zones while the device has no connection
- **THEN** the save fails on the screen and nothing is queued

### Requirement: A change of several writes finishes on its own
A queued change that takes several writes, such as a visibility change or a profile save with hidden details, SHALL be applied by the device that queued it until every write is done, even if the app closes, the device restarts, or the system ends a background run between writes. The athlete SHALL NOT need to save again.

#### Scenario: App killed mid-move
- **WHEN** the athlete changes a Public activity to Followers and the app is killed after the activity was written to the followers space but before it left the repo
- **THEN** the next run on that device removes it from the repo, without the athlete doing anything

#### Scenario: Background run ends early
- **WHEN** Android ends a background upload while a profile save has written one of its two hidden details
- **THEN** the next run writes the other one and finishes the save

### Requirement: A queued change applies to the record as it is when sent
When a queued change is applied, it SHALL change only what the athlete changed, on the record as the PDS holds it at that moment. A change SHALL NOT restore values that another device or an earlier queued change set meanwhile, unless the athlete changed those same values.

#### Scenario: Two devices change different settings
- **WHEN** the athlete sets the default activity visibility to Followers on their phone and, before that is sent, sets the Heart rate default to Only me on their laptop
- **THEN** both defaults are in force once both are sent, whichever is sent first

#### Scenario: Same setting on two devices
- **WHEN** both devices change the default activity visibility to different values
- **THEN** the value sent last is in force

### Requirement: Profile saves keep another device's edits
A profile save SHALL be applied only to the version of the public profile it was edited from. When another device changed the public profile meanwhile, the save SHALL keep that device's changes to fields this save didn't change, and apply its own changes on top.

#### Scenario: Bio and name from two devices
- **WHEN** the athlete opens edit profile on their phone, changes their bio on their laptop and saves, then changes their display name on the phone and saves
- **THEN** the profile has the laptop's bio and the phone's display name

### Requirement: A refused setting holds back only its own record
A refused write SHALL hold back later writes to the same record only. Two settings records SHALL NOT hold each other back because they share a record key.

#### Scenario: Refused defaults, club choice still sent
- **WHEN** a change to the athlete's activity defaults is refused and a club choice was queued after it
- **THEN** the club choice is published, and the defaults change stays refused

### Requirement: Retry and discard act on the whole change
Retrying a refused change of several writes SHALL apply it again from what the PDS holds now, finishing what is left. Discarding it SHALL remove what is still queued, and the app SHALL show what the PDS holds. Discarding a partly applied visibility change SHALL NOT leave any field visible to more people than it was before the change.

#### Scenario: Retry a refused move
- **WHEN** a visibility change was refused after its first write and the athlete retries it once the PDS accepts writes again
- **THEN** the remaining writes are applied and the activity ends at the chosen visibility

#### Scenario: Discard a partly applied narrowing
- **WHEN** the athlete discards a refused change from Public to Followers whose followers copy was already written
- **THEN** the activity shows as the PDS holds it, and no field of it becomes visible to anyone who couldn't see it before
