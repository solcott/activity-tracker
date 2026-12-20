## ADDED Requirements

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
