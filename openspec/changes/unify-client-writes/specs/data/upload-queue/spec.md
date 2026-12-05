# Spec Delta

## MODIFIED Requirements

### Requirement: Other changes are counted
Changes that aren't activities (likes, comments, blocks, follows, visibility changes, profile saves, gear and settings changes…), and activity deletes, SHALL be counted in the queue while they upload but not listed. Those the server refused SHALL be listed with the refused items, named by what they change: a visibility change by its activity's name ("Visibility of Morning ride"), a profile save as the profile, a settings change by its settings page, and other changes by their kind.

#### Scenario: Refused like
- **WHEN** the server refuses a like
- **THEN** the queue lists a refused like, which the athlete can retry or discard

#### Scenario: Refused visibility change
- **WHEN** the server refuses the athlete's change of "Morning ride" from Public to Followers
- **THEN** the queue lists "Visibility of Morning ride" as refused, which the athlete can retry or discard

#### Scenario: Profile save uploading
- **WHEN** the athlete saves their profile while offline
- **THEN** the queue counts one other change uploading and lists no item for it
