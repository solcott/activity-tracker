# data/upload-queue Specification

## Purpose

Shows the athlete what they've saved that is still uploading to their PDS and what has finished, one item per activity, with imports grouped, and lets them cancel what hasn't started and pause imports.

## Requirements

### Requirement: Saved and edited activities are listed
Each activity the athlete saves, imports or edits SHALL be listed in the upload queue from when it's saved until it's cleared. Deleting an activity, liking, commenting, blocking, muting and changing an activity's visibility SHALL NOT add an item.

#### Scenario: Recording saved
- **WHEN** the athlete saves a recorded run
- **THEN** the upload queue lists the run

#### Scenario: Like
- **WHEN** the athlete likes a friend's ride
- **THEN** the upload queue lists no item for the like

### Requirement: An activity is one item
An activity SHALL be listed once while it uploads, however many writes it takes. An edit to an activity that is still waiting or uploading SHALL update that item's title and type, not add another. An edit to an activity already uploaded SHALL be listed as a new item that says it updates the activity.

#### Scenario: Edit while waiting
- **WHEN** the athlete renames an imported activity that is still waiting to upload
- **THEN** the queue lists it once, under its new name

#### Scenario: Edit after upload
- **WHEN** the athlete renames "Morning Ride" after it uploaded
- **THEN** the queue lists "Morning Ride" as uploaded and a second item updating "Morning Ride"

### Requirement: Item states
Each item SHALL show one state:
- **Waiting**: none of its writes is sent.
- **Uploading**: some are sent, or one is being sent.
- **Uploaded**: all are sent.
- **Refused**: one was refused by the server.
- **Skipped**: an imported activity couldn't be read again at save.

#### Scenario: Upload finishes
- **WHEN** the last write of a waiting activity is sent
- **THEN** its item shows as uploaded

#### Scenario: Server refuses
- **WHEN** the server refuses an imported activity's record
- **THEN** its item shows as refused, and the import's other activities keep uploading

### Requirement: Uploading progress
An uploading item SHALL show how many of its writes are sent out of all its writes sent or still queued.

#### Scenario: Activity part way
- **WHEN** an activity has had 2 of its 5 writes sent
- **THEN** its item shows 2 of 5

### Requirement: Imports are grouped
The activities of one saved import SHALL be listed together under it, with:
- what was imported
- when it was saved
- how many of its activities are uploaded out of all it saved
- how many are refused and skipped

The athlete's other items SHALL be listed apart from imports.

#### Scenario: Import part way
- **WHEN** 412 of an import's 1,362 saved activities are uploaded and 3 were skipped at save
- **THEN** its group shows 412 of 1,362 uploaded and 3 skipped

#### Scenario: Import still saving
- **WHEN** an import of 1,362 activities has saved 500 so far
- **THEN** its group shows it saving, 500 of 1,362

#### Scenario: Import stopped while saving
- **WHEN** an import of 400 selected activities stopped saving after 120 and can't resume
- **THEN** its group says it stopped after 120 of 400 and to pick the files again to import the rest

### Requirement: Order of the queue
The item uploading now SHALL be listed first. Then come the athlete's own waiting items, then each import's waiting items, each in the order they'll be sent, and then finished items, newest first.

#### Scenario: Recording during an import
- **WHEN** an import is uploading and the athlete saves a recording
- **THEN** the recording is listed ahead of the import's waiting activities

### Requirement: Finished items stay for 7 days
Uploaded and skipped items SHALL stay listed for 7 days after they finished, and SHALL then be removed. The athlete SHALL be able to clear finished items sooner. An import SHALL stay listed while any of its items is.

#### Scenario: Import done overnight
- **WHEN** an import finishes uploading at 2 AM and the athlete opens the queue at 8 AM
- **THEN** the import is listed with every activity uploaded and its skipped ones

#### Scenario: Week later
- **WHEN** 7 days have passed since an item uploaded
- **THEN** the queue no longer lists it

### Requirement: Cancelling a waiting item
The athlete SHALL be able to cancel a waiting or refused item. Cancelling SHALL drop all its queued writes from the device, so none is sent. A new activity cancelled SHALL disappear from the athlete's lists. A cancelled edit SHALL leave the activity as last uploaded. An uploading or uploaded item SHALL NOT be cancellable.

#### Scenario: Wrong activity imported
- **WHEN** the athlete cancels a waiting imported activity
- **THEN** none of its writes is sent, and it no longer appears in the feed or on their profile

#### Scenario: Activity already uploading
- **WHEN** an activity has had some of its writes sent
- **THEN** the queue offers no way to cancel it

### Requirement: Cancelling the rest of an import
The athlete SHALL be able to cancel an import's waiting and refused items, and its activities not yet saved, at once. Its uploading and uploaded activities SHALL be kept.

#### Scenario: Stop a large import
- **WHEN** the athlete cancels the rest of an import with 412 uploaded, 1 uploading and 949 waiting
- **THEN** the 949 are dropped, and the 413 others are kept and finish uploading

#### Scenario: Stop an import still saving
- **WHEN** the athlete cancels the rest of an import with 500 saved and 400 not yet saved
- **THEN** its waiting items are dropped and the 400 are never saved

### Requirement: Pausing imports
The athlete SHALL be able to pause and resume imports. While paused, no import's writes SHALL be sent. The athlete's own activities, edits and other changes SHALL still be sent. The pause SHALL last until the athlete resumes, also after the app restarts.

#### Scenario: Recording while imports are paused
- **WHEN** imports are paused and the athlete saves a recording
- **THEN** the recording uploads, and the imports' activities stay waiting

#### Scenario: App restarted
- **WHEN** the athlete pauses imports and restarts the app
- **THEN** imports stay paused until the athlete resumes them

### Requirement: Paused states are told apart
The queue SHALL say when imports are paused by the athlete, and when uploads are paused by the server and until what local time. When both apply, it SHALL say both. Resuming SHALL send nothing until the server's pause ends.

#### Scenario: Both pauses
- **WHEN** the athlete paused imports and the server paused uploads until 3:40 PM
- **THEN** the queue says imports are paused by the athlete and uploads by the server until 3:40 PM

### Requirement: Time left for imports
While imports are uploading and not paused by the athlete, the queue SHALL estimate the time left for their waiting activities. It SHALL base the estimate on the limits the server stated and the pace seen so far. It SHALL show no estimate when it has neither.

#### Scenario: Hourly limit known
- **WHEN** the server states an hourly limit and an import's remaining writes need more than a day of that limit
- **THEN** the queue shows a time left of more than a day

#### Scenario: Nothing to estimate from
- **WHEN** the server stated no limit and nothing has been sent yet
- **THEN** the queue shows no time left

### Requirement: Other changes are counted
Changes that aren't activities (likes, comments, blocks, follows, visibility changes, profile saves, gear and settings changes…), and activity deletes, SHALL be counted in the queue while they upload but not listed. The copies of the athlete's routes that segments and groups are found by SHALL be counted on a line of their own, apart from the rest, and the queue SHALL NOT say there is nothing to upload while it counts any change. Those the server refused SHALL be listed with the refused items, named by what they change: a visibility change by its activity's name ("Visibility of Morning ride"), a profile save as the profile, a settings change by its settings page, and other changes by their kind.

#### Scenario: Refused like
- **WHEN** the server refuses a like
- **THEN** the queue lists a refused like, which the athlete can retry or discard

#### Scenario: Refused visibility change
- **WHEN** the server refuses the athlete's change of "Morning ride" from Public to Followers
- **THEN** the queue lists "Visibility of Morning ride" as refused, which the athlete can retry or discard

#### Scenario: Routes for segments
- **WHEN** 40 copies of the athlete's routes are still to upload and nothing else is
- **THEN** the queue says "Uploading 40 routes for segments and groups…", lists no item for them, and doesn't say there is nothing to upload

#### Scenario: Profile save uploading
- **WHEN** the athlete saves their profile while offline
- **THEN** the queue counts one other change uploading and lists no item for it

### Requirement: Where uploads continue
On desktop and web, the queue SHALL say that uploads continue only while the app is open.

#### Scenario: Web import
- **WHEN** the athlete opens the queue in the browser during an import
- **THEN** it says uploads continue only while the app is open

### Requirement: Closing during an import
On desktop and web, closing the app while an import has activities waiting and imports are not paused by the athlete SHALL ask the athlete to confirm.

#### Scenario: Close the tab
- **WHEN** the athlete closes the browser tab while an import uploads
- **THEN** the browser asks before closing

#### Scenario: Paused import
- **WHEN** the athlete paused imports and closes the tab
- **THEN** the tab closes without asking

### Requirement: Progress notification on Android
On Android, while imports upload in the background, the app SHALL show a notification with how many of their activities are uploaded out of all saved. It SHALL do so only when the athlete allows notifications, and SHALL remove it when imports finish or are paused.

#### Scenario: Background import
- **WHEN** an import of 1,362 activities uploads with the app closed and notifications allowed
- **THEN** a notification shows the import's progress, updated as activities upload

### Requirement: The upload queue is native on iOS
On iOS the upload queue SHALL be drawn with the system's own list and navigation bar, and SHALL show what the shared queue shows, in the same order and words: why the last action failed, the pauses, the time left, the changes counted but not listed, the item uploading now, the athlete's own items, each import's group, the finished items, the other refused changes, and the empty queue's message. Its loading SHALL follow `ui/content-loading`.

#### Scenario: Time left
- **WHEN** an import's waiting activities are estimated to take 26 hours
- **THEN** the native queue reads "About 1 day left"

#### Scenario: Nothing to upload
- **WHEN** the queue holds nothing
- **THEN** the native queue reads "Nothing to upload. Everything you saved has uploaded."

### Requirement: Clear and the pauses on iOS
On iOS, Clear SHALL be in the bar once the queue has loaded, unavailable while nothing is finished or finished items are being cleared. The queue SHALL offer Resume while the athlete paused imports, and Pause imports while an import has activities to upload, each unavailable while the pause is being changed. It SHALL say until what local time the server paused uploads, with "tomorrow at" when the pause ends after midnight.

#### Scenario: Both pauses
- **WHEN** the athlete paused imports and the server paused uploads until 3:40 PM today
- **THEN** the native queue reads "Imports paused by you" with Resume, and "Uploads paused by the server until 3:40 PM"

#### Scenario: Nothing finished
- **WHEN** the queue holds only waiting items
- **THEN** Clear can't be tapped

### Requirement: Items on iOS
On iOS each item SHALL show its name (its title, or its sport and day, or "Updating" it for an edit) and its state. It SHALL offer Send again where it is refused and Cancel where it can be cancelled, each unavailable while that item is busy and read to VoiceOver with the item's name. An uploaded item SHALL open its activity when tapped.

#### Scenario: An item uploading
- **WHEN** "Evening Run" has had 2 of its 5 writes sent
- **THEN** it is listed under Uploading now as "Uploading, 2 of 5", with no Cancel

#### Scenario: Opening an uploaded activity
- **WHEN** the athlete taps the uploaded "Hill Repeats"
- **THEN** its activity opens, as from the shared queue

### Requirement: Imports on iOS
On iOS each import SHALL show its source, when it was saved, that it is saving or stopped, how many of its activities are uploaded of those saved, and how many are refused and skipped, with Cancel rest while anything of it can be cancelled. It SHALL list its first 20 waiting activities until Show all, then its finished ones.

#### Scenario: Import part way
- **WHEN** a Strava import has uploaded 412 of 1,362 activities, with 1 refused, 3 skipped and 26 waiting
- **THEN** its group reads "Strava export", "412 of 1,362 uploaded" and "1 refused · 3 skipped", lists 20 of its waiting activities and offers "Show all (26)"

### Requirement: Cancelling asks in the system's alert on iOS
On iOS, Cancel and Cancel rest SHALL ask first in the system's alert, with the shared queue's words: the cancel's question with Cancel upload and Keep, and the cancel-rest question with its message for an import still saving or not. Confirming SHALL cancel; Keep, or closing the alert any other way, SHALL dismiss the question and cancel nothing.

#### Scenario: Cancel rest of an import still saving
- **WHEN** the athlete taps Cancel rest on an import that is still saving
- **THEN** the alert asks "Cancel the rest of this import?" and says activities not saved yet won't be saved

#### Scenario: Keep
- **WHEN** the athlete taps Keep in the cancel alert
- **THEN** the alert closes and the item stays waiting

### Requirement: An import leads with its count
An import group SHALL lead with how many of its activities are uploaded out of all it saved, set larger than its label, and a progress bar. Below them it SHALL list what needs the athlete (refused items, with Send again, and skipped ones with why), then the import's progress by the month its activities started, then the action to cancel the rest.

#### Scenario: Import part way
- **WHEN** 412 of an import's 1,362 activities are uploaded, one was refused and October's are uploading
- **THEN** the group leads with 412 of 1,362, lists the refused ride under what needs the athlete with Send again, and shows October as uploading among its months

#### Scenario: Nothing needs the athlete
- **WHEN** an import has no refused or skipped activities
- **THEN** its group shows no section for what needs the athlete
