# Spec Delta

## MODIFIED Requirements

### Requirement: Action failures leave loaded content in place
On the activity and profile screens, the form screens and the blocked, muted, followers and starred segments lists, a failed action SHALL report its own error and keep the loaded content on screen. Actions include following, blocking or muting, liking, commenting, answering a follow request, combining, splitting, exporting or deleting an activity, and saving a form; any other action on these screens behaves the same. A failed action SHALL NOT be shown as a failed load or offer the load's retry.

#### Scenario: Follow fails offline
- **WHEN** an athlete taps Follow on a loaded profile while the device is offline
- **THEN** the follow doesn't fail: the profile stays on screen and shows Following at once, and the follow is published once the device is back online

#### Scenario: Ungroup fails
- **WHEN** the owner ungroups an activity from its one recording and the write fails
- **THEN** the activity stays on screen, and the page says it couldn't ungroup the activity, with no load retry

#### Scenario: Profile save fails offline
- **WHEN** an athlete edits their profile and saves while the device is offline
- **THEN** the save doesn't fail: the form closes, the profile shows the new values at once, and the save is published once the device is back online

#### Scenario: Profile save can't be queued
- **WHEN** an athlete sets a detail to Followers and saves on a session that can't save hidden details
- **THEN** the form stays with what they typed, and the screen says it couldn't save the profile and offers to sign in again, with no load retry

#### Scenario: Unblock fails
- **WHEN** an athlete taps Unblock in their blocked accounts and the write fails
- **THEN** the account stays listed, the screen says it couldn't update the block, and scrolling to the end still loads the next page

#### Scenario: Unstar fails
- **WHEN** an athlete unstars a segment in their starred segments and the write can't be queued
- **THEN** the segment stays listed, the screen says it couldn't update the star, and scrolling to the end still loads the next page

#### Scenario: Publishing a segment fails offline
- **WHEN** an athlete publishes a new segment and the duplicate check fails because the device is offline
- **THEN** the route, the stretch they chose and the name they typed stay on screen, and the screen says it couldn't check the segment because the server couldn't be reached, with no load retry

## ADDED Requirements

### Requirement: Queued actions don't fail offline
An action that is queued (`data/outbox`), such as following or saving the profile, SHALL fail on these screens only when it can't be queued. Being offline or the server being unreachable SHALL NOT fail it.

#### Scenario: Liking offline
- **WHEN** an athlete likes an activity on its loaded page while the device is offline
- **THEN** the like shows at once with no failure, and is published once the device is back online
