# data/outbox Specification

## Purpose

Defines how the client applies the athlete's queued writes to their PDS: in order, which failures are retried and which mean the PDS refused the write, what a refused write holds back, and how the athlete sees, retries and discards writes that couldn't be published.

## Requirements

### Requirement: Queued writes are applied in order
The client SHALL apply the athlete's queued writes for one record (its key) to their PDS in the order they were queued. Writes for different records SHALL go in the order they were queued, except that writes queued by a batch import (bulk writes) SHALL go after every other queued write. A write that fails for a reason that may pass, such as no connection, a server error or an expired session, SHALL stop the run and be retried, with every write after it, on the next run.

#### Scenario: Offline publish
- **WHEN** the athlete publishes an activity, then likes another, while the device has no connection, and the connection comes back
- **THEN** the activity is published first and the like second

#### Scenario: Server error
- **WHEN** the PDS answers a queued write with a server error
- **THEN** that write and every write after it stay queued and are sent again on the next run

#### Scenario: Like during an import
- **WHEN** 2,000 imported activities are still queued and the athlete likes a friend's ride
- **THEN** the like is sent before the activities still queued

#### Scenario: Edit of an activity still uploading
- **WHEN** the athlete edits the title of an imported activity whose bulk writes are still queued
- **THEN** the edit is sent after that activity's queued writes, not before them

### Requirement: A write the PDS refuses is rejected, not retried
When the PDS refuses a queued write with a client error, other than an expired session, a timed-out request or being asked to slow down, the client SHALL mark the write as rejected and keep it on the device. A queued write whose record fails its lexicon (data/record-validation) SHALL be rejected the same way before it is sent. It SHALL NOT send a rejected write again until the athlete retries it, except a write its own check refused, once the rules it checks against change.

#### Scenario: Invalid record
- **WHEN** the PDS refuses a queued activity as an invalid record
- **THEN** the write is kept as rejected, and later runs don't send it

#### Scenario: Record that fails its lexicon
- **WHEN** a queued activity's record fails its lexicon
- **THEN** it is never sent, the write is kept as rejected, and later runs don't send it

#### Scenario: Expired session
- **WHEN** the PDS refuses a queued write because the session expired
- **THEN** the write is not rejected, and it is sent again once the athlete is signed in

### Requirement: New record rules retry what the old ones refused
When a session starts with record rules other than those the account's last session had, the client SHALL send again every write its own check refused, and the writes held behind each, in their order. It SHALL do so once for each change of rules. A write refused again SHALL stay rejected. Writes the PDS refused SHALL NOT be sent again this way.

#### Scenario: Tracks stuck by the old rules
- **WHEN** an import's tracks were refused by the app's check and the athlete opens a version whose rules accept them
- **THEN** each track, then its activity's streams, zones, original file and devices, are published without the athlete doing anything

#### Scenario: Same rules
- **WHEN** a write was refused by the app's check and the athlete opens the same version again
- **THEN** the write stays rejected and nothing is uploaded for it

#### Scenario: Still invalid
- **WHEN** the rules changed but a refused write still breaks them
- **THEN** it is refused once more, stays in the upload queue, and isn't tried again until the rules change or the athlete retries it

#### Scenario: Refused by the server
- **WHEN** the rules changed and another write was refused by the PDS
- **THEN** that write stays rejected

### Requirement: A rejected write holds back only its own record's writes
Writes queued after a rejected write SHALL still be applied, except those for the same record (its key), which SHALL wait behind it. An activity's details, streams, track, original file, devices, zones and segment track count as the same record as the activity. A post sharing a name proposal counts as the same record as the proposal while the proposal isn't published yet.

#### Scenario: Unrelated write goes on
- **WHEN** an activity is rejected and a like on another athlete's activity was queued after it
- **THEN** the like is published

#### Scenario: Activity's details wait
- **WHEN** an activity is rejected and its details and streams were queued after it
- **THEN** its details and streams stay queued and are not sent

#### Scenario: A new proposal's post waits
- **WHEN** the PDS refuses a new name proposal the athlete shared to the feed
- **THEN** the post stays queued and is not sent, and retrying or discarding the proposal sends or removes both

### Requirement: The athlete sees what couldn't be published
The feed SHALL show how many changes couldn't be published, apart from what is still uploading, and SHALL open the upload queue, which lists them with its refused items. Each item SHALL name the change, by the activity's name for an activity and by its kind (a like, a comment, a block…) otherwise, and SHALL say the server refused it, or, for a change rejected because its record failed its lexicon, that the app couldn't publish it, without raw error text.

#### Scenario: One refused activity
- **WHEN** the athlete's activity "Morning ride" was rejected
- **THEN** the feed says one change couldn't be published, and the upload queue shows "Morning ride" as refused by the server, with no error code or message from the PDS

#### Scenario: A change that failed its lexicon
- **WHEN** the athlete's comment was rejected because its record failed its lexicon
- **THEN** the feed counts it as a change that couldn't be published, and the upload queue shows the comment as one the app couldn't publish, with no field or rule named

#### Scenario: Nothing rejected
- **WHEN** no queued write is rejected
- **THEN** the feed shows no "couldn't be published" row

### Requirement: The athlete can retry a rejected change
Retrying an item SHALL send its rejected write, and the writes held behind it, again in their order. If the PDS refuses it again, it SHALL stay in the list as rejected.

#### Scenario: Retry succeeds
- **WHEN** the athlete retries a rejected activity and the PDS now accepts it
- **THEN** the activity, then its held details and streams, are published, and the item leaves the list

#### Scenario: Retry refused again
- **WHEN** the athlete retries a rejected activity and the PDS refuses it again
- **THEN** the item stays in the list as rejected, and its held writes stay queued

### Requirement: The athlete can discard a rejected change
Discarding an item SHALL remove its rejected write and the writes held behind it from the device. The app SHALL then show what the PDS holds for that record: an activity that was never published SHALL disappear, and a refused edit SHALL show the last published version.

#### Scenario: Discard a new activity
- **WHEN** the athlete discards a rejected activity that was never published
- **THEN** the activity and its held writes are removed, and the activity no longer appears in the feed or on the athlete's profile

#### Scenario: Discard a refused edit
- **WHEN** the athlete discards a rejected edit to a published activity
- **THEN** the activity shows the version the PDS holds, not the edit

### Requirement: Being asked to slow down waits for the server
When the PDS answers a queued write that it is rate limited, the client SHALL NOT count it as a failed attempt. It SHALL send nothing more to that PDS from the outbox until the time the PDS gives for the limit to reset, or one minute later when it gives none. It SHALL then go on by itself, without the athlete doing anything.

#### Scenario: Hourly limit reached
- **WHEN** the PDS answers a write at 2:41 PM as rate limited until 3:40 PM
- **THEN** no outbox write is sent before 3:40 PM, and the upload continues after 3:40 PM with the app open

#### Scenario: Like while paused
- **WHEN** the upload is paused by the server and the athlete likes an activity
- **THEN** the like is queued, shown as liked, and sent when the pause ends, ahead of the import's remaining writes

### Requirement: An import leaves room for the athlete's own writes
The client SHALL NOT send a bulk write while the PDS reports less than a tenth of the current limit remaining. It SHALL wait for that limit to reset instead, and other writes SHALL still be sent in that time.

#### Scenario: Comment near the limit
- **WHEN** an import's writes have used all but 400 of an hourly limit of 5,000 and the athlete comments on an activity
- **THEN** the comment is sent at once, and the import's writes wait for the next hour

### Requirement: The outbox drains on its own
While the athlete is signed in and the app is open, the client SHALL send queued writes without the athlete refreshing anything:
- as soon as they're queued,
- when a rate-limit pause ends,
- and again after a failure that may pass, waiting longer after each failure in a row, up to 15 minutes.

Signing out SHALL stop it.

#### Scenario: Connection comes back
- **WHEN** an import's upload stops because the device went offline, and the connection comes back while the app is open on the record screen
- **THEN** the upload continues within 15 minutes without the athlete opening the feed

### Requirement: Uploads continue in the background on phones
On Android and iOS, when the app leaves the foreground with writes still queued that may be sent, the client SHALL ask the system to run the upload in the background with a network connection. A paused upload SHALL ask to run no earlier than the pause ends. Each background run SHALL send writes as the app would, stop when the system asks, and ask for another run while such writes remain. Writes held only by the athlete's pause of imports SHALL NOT ask for a run.

#### Scenario: Android app closed during an import
- **WHEN** the athlete saves an import of 1,000 activities on Android and closes the app
- **THEN** the upload carries on in the background, pausing for each rate limit, until every write is sent

#### Scenario: Signed out
- **WHEN** the athlete signs out with writes still queued
- **THEN** no background upload runs for that account

#### Scenario: Imports paused by the athlete
- **WHEN** the athlete pauses imports and closes the app with only import writes queued
- **THEN** no background upload runs until they resume

### Requirement: Uploads elsewhere run only while the app is open
On desktop and web, uploads SHALL continue only while the app is open. On every platform, only one upload SHALL run at a time per account.

#### Scenario: Desktop app closed
- **WHEN** the athlete closes the desktop app with writes still queued
- **THEN** no upload runs until the app is open again

#### Scenario: Background run while the app uploads
- **WHEN** a background run starts on Android while the open app is already uploading for the same account
- **THEN** only one upload sends that account's writes

### Requirement: One browser tab uploads at a time
With the app open in several tabs of one browser, one tab SHALL upload the account's queue: the one the athlete last looked at, and another when that tab closes. What the athlete does in another tab SHALL still be sent at once from there, apart from what waits behind an import. No write SHALL be sent by two tabs. Every tab SHALL show the same changes still uploading and the same pauses, without being reloaded. An import saved, paused or resumed in one tab SHALL be uploaded, held or sent by whichever tab uploads. A write one tab is sending SHALL NOT be cancelled from another.

#### Scenario: Two tabs during an import
- **WHEN** an import of 1,000 activities is uploading and the athlete opens the app in a second tab
- **THEN** the second tab takes over the upload, the first stops after the write it's on, and both count the same activities left

#### Scenario: Back to the first tab
- **WHEN** the athlete switches back to the first tab with activities still to upload
- **THEN** the first tab uploads the rest and the second stops

#### Scenario: Upload finishes
- **WHEN** the last queued write is sent by one tab while the feed is open in another
- **THEN** the other tab's feed stops saying changes are uploading

#### Scenario: Uploading tab closed
- **WHEN** the athlete closes the tab that is uploading and the app is open in another
- **THEN** the other tab uploads the rest, sending again nothing that was sent but a write the closed tab was in the middle of

#### Scenario: Like in the other tab
- **WHEN** one tab is uploading an import and the athlete likes a ride in another
- **THEN** the like is sent at once

#### Scenario: Pause from the other tab
- **WHEN** the athlete pauses imports in a tab that isn't uploading
- **THEN** the tab that is uploading stops sending the import

### Requirement: The athlete sees when uploads are paused
While the upload waits out a rate limit, the feed SHALL say, beside what is still uploading, that the server paused the upload and the local time it will go on. While the athlete has paused imports, it SHALL say so.

#### Scenario: Paused import
- **WHEN** 3,000 imported activities are queued and the server paused the upload until 3:40 PM
- **THEN** the feed says 3,000 imported activities are uploading, paused by the server until 3:40 PM

#### Scenario: Not paused
- **WHEN** changes are uploading and no pause is in effect
- **THEN** the feed shows only what is uploading

#### Scenario: Paused by the athlete
- **WHEN** the athlete paused imports with 900 imported activities waiting
- **THEN** the feed says 900 imported activities are waiting, paused

### Requirement: The feed counts activities uploading
The feed's uploading row SHALL count activities, not writes: the athlete's own activities and edits apart from imported ones, plus how many other changes are uploading. What is uploading and what was refused SHALL share one row, with the warning sign when something was refused and the action it opens in words: Review when something was refused, View otherwise. Tapping it SHALL open the upload queue.

#### Scenario: Recording during an import
- **WHEN** one recorded run and 950 imported activities are still uploading, along with 3 likes
- **THEN** the feed says 1 activity and 950 imported are uploading, and 3 other changes

### Requirement: Cancelled writes are never sent
Writes the athlete cancels SHALL be removed from the device before any of them is sent. Cancelling SHALL be refused for an activity once any of its writes has been sent or is being sent.

#### Scenario: Cancel just before sending
- **WHEN** the athlete cancels a waiting activity at the moment the upload reaches it
- **THEN** either no write of it is sent and it's cancelled, or it's sending and the cancel is refused, never part of it sent

### Requirement: The feed loads without waiting for imports
Before its first load and on each refresh, the feed SHALL send only the athlete's queued writes that aren't held behind an import. It SHALL NOT wait for an import's writes before showing the timeline.

#### Scenario: Open the app mid-import
- **WHEN** the athlete opens the feed with 5,000 import writes queued
- **THEN** the timeline loads without waiting for them to upload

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

### Requirement: Rewriting a record keeps what another version wrote
When the client changes a record it already wrote (an edit, a re-trim, a pause, a setting), it SHALL start from the record as the PDS or the queued write holds it, and the record it sends SHALL keep every field this client doesn't know, unchanged, in the record and in the objects it holds. This SHALL hold through the outbox: a queued rewrite kept on the device and sent later, or retried, still carries those fields.

#### Scenario: A newer app version's field survives an older install's edit
- **WHEN** the athlete's phone, on a newer version, writes an activity with a field the laptop's version doesn't know, and the athlete then renames the activity on the laptop
- **THEN** the activity has the new name and still has the newer version's field

#### Scenario: Another app's field survives
- **WHEN** another app adds a field to the athlete's gear record and the athlete then edits the gear's name here
- **THEN** the gear record has the new name and still has the other app's field

#### Scenario: Queued while offline
- **WHEN** the athlete edits an activity carrying an unknown field while offline, and the edit is sent after the device reconnects
- **THEN** the sent record still has the unknown field

#### Scenario: Retried after a failure
- **WHEN** sending such an edit fails for a transient reason and is retried
- **THEN** the record sent on retry still has the unknown field

### Requirement: Held writes don't slow the others
The time the client takes to send a write that may go SHALL NOT grow with the number of rejected writes and writes held behind them. A run that sends nothing SHALL change nothing in the queue.

#### Scenario: Import with many refused writes
- **WHEN** 3,000 writes are held behind rejected ones and the athlete likes an activity
- **THEN** the like is sent as soon as it is with none held

#### Scenario: Nothing to send
- **WHEN** a run finds only rejected writes and writes held behind them
- **THEN** it ends without sending, removing or changing any of them
