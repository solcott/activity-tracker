# Spec Delta

## MODIFIED Requirements

### Requirement: Changing visibility never loses the activity
When an athlete changes an activity's visibility, the record SHALL be written to its new place before it is removed from its old one. If the change fails part-way, the activity SHALL still be stored in at least one place, and the device that made the change SHALL finish it on a later run without the athlete saving again.

#### Scenario: Interrupted move
- **WHEN** an athlete changes an activity from Mutuals to Only me and the removal from `mutuals` fails
- **THEN** the activity is still stored, in the `self` space, the `mutuals` space or both, and a later run finishes the move

#### Scenario: Briefly in two places
- **WHEN** an activity is stored in two places mid-move
- **THEN** each viewer sees it at most once, at the narrower of the two visibilities

#### Scenario: App closed mid-move
- **WHEN** the athlete changes an activity from Public to Followers and closes the app before the move finishes
- **THEN** the move finishes the next time the app or a background upload runs on that device

## ADDED Requirements

### Requirement: A visibility change shows at once
Saving a visibility change SHALL return without waiting for the PDS, also offline, and the athlete's own views of the activity SHALL show the new visibility at once. Until every write of the change is sent, the athlete's own activity page and Edit SHALL say the change is waiting to upload.

#### Scenario: Narrowed offline
- **WHEN** the athlete changes a Public ride to Followers while offline
- **THEN** Edit closes, the ride shows as Followers on the athlete's own views, and its page says the change is waiting to upload

#### Scenario: Sent
- **WHEN** the last write of that change is sent
- **THEN** the waiting note goes away
