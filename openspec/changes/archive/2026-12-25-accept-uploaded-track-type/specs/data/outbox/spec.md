# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
