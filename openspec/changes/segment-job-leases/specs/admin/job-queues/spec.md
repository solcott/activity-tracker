# Spec Delta

## MODIFIED Requirements

### Requirement: Queue summary per job kind
The admin site SHALL have a queues page that shows, for every segment job kind, how many jobs are queued, how many are due now, how many are running (held by a live claim), how long the oldest due job has been due, how many are retrying after a failed attempt, and how many gave up. A kind with no jobs SHALL be listed with zeros.

#### Scenario: Jobs of several kinds
- **WHEN** three `track` jobs are queued, two of them due since ten minutes ago, and one `group` job gave up
- **THEN** the page shows `track` with three queued, two due and an oldest due age of about ten minutes, and `group` with one gave up

#### Scenario: Empty queue
- **WHEN** no segment job is queued and none gave up
- **THEN** the page lists every kind with zero queued, zero due, zero running, zero retrying and zero gave up

#### Scenario: Jobs running
- **WHEN** two `elevation` jobs are held by live claims
- **THEN** the page shows `elevation` with two running
