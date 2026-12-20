# Spec Delta

## MODIFIED Requirements

### Requirement: A write the PDS refuses is rejected, not retried
When the PDS refuses a queued write with a client error, other than an expired session, a timed-out request or being asked to slow down, the client SHALL mark the write as rejected and keep it on the device. A queued write whose record fails its lexicon (data/record-validation) SHALL be rejected the same way before it is sent. It SHALL NOT send a rejected write again until the athlete retries it.

#### Scenario: Invalid record
- **WHEN** the PDS refuses a queued activity as an invalid record
- **THEN** the write is kept as rejected, and later runs don't send it

#### Scenario: Record that fails its lexicon
- **WHEN** a queued activity's record fails its lexicon
- **THEN** it is never sent, the write is kept as rejected, and later runs don't send it

#### Scenario: Expired session
- **WHEN** the PDS refuses a queued write because the session expired
- **THEN** the write is not rejected, and it is sent again once the athlete is signed in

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
