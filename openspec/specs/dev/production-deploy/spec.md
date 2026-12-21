# dev/production-deploy Specification

## Purpose
Says how the AppView reaches production and stays there: only builds that passed CI deploy, a deploy never takes `checkAccess` down, nothing host-specific or secret lives in the public repository, only the API is reachable from the internet, and the database is backed up off the hosting provider.

## Requirements

### Requirement: Only tested builds deploy
Production SHALL run only an AppView image that CI built and published from a commit on main whose checks passed, identified by its commit SHA. Each such image SHALL deploy automatically once published, and an operator SHALL be able to deploy any earlier published SHA on demand (a rollback). Until the repository is configured with a production target, no deploy SHALL run and no workflow SHALL fail for its absence.

#### Scenario: A main commit passes CI
- **WHEN** a commit on main passes CI and its image is published
- **THEN** production is deployed with the image tagged with that commit's SHA, never `latest`

#### Scenario: A commit fails CI
- **WHEN** a commit on main fails CI
- **THEN** no image is published for it and production keeps running the last deployed SHA

#### Scenario: Rolling back
- **WHEN** an operator starts a deploy naming an earlier published SHA
- **THEN** production runs that image

#### Scenario: Not configured yet
- **WHEN** an image is published and no production target is configured for the repository
- **THEN** the deploy is skipped and the workflow succeeds

### Requirement: A deploy keeps the AppView answering
A deploy SHALL start the new version beside the running one and move traffic to it only once it reports ready (its database answers), so `checkAccess`, the `did:web` document and queries keep answering throughout. A new version that never becomes ready SHALL leave the old one serving. At no moment SHALL two workers index at once.

#### Scenario: A healthy deploy
- **WHEN** a new image is deployed and becomes ready
- **THEN** traffic moves to it and the old machine stops, with no window in which `checkAccess` goes unanswered

#### Scenario: A broken deploy
- **WHEN** a new image never passes its readiness check
- **THEN** the deploy fails and the old version keeps serving

#### Scenario: The worker hands over
- **WHEN** the new machine starts while the old one still runs its worker
- **THEN** the new machine serves the API at once and starts its worker only after the old one has stopped

### Requirement: The API outlives one machine
Production SHALL run two machines, each with both roles, so `checkAccess`, the `did:web` document and queries keep answering when one machine or its host fails; the machine without the worker lock SHALL take it over once the holder's lock connection ends.

#### Scenario: A machine fails
- **WHEN** the machine running the workers stops
- **THEN** the other keeps answering the API throughout and starts the workers once the lock is released

### Requirement: Host-specific values stay out of the repository
The public hostname, the app and database names, the signing key, database credentials, admin DIDs and storage keys SHALL be supplied when production is set up, as secrets or repository settings, never committed. The committed configuration SHALL hold only values that are the same for any deployment, and the public-safety check SHALL keep passing.

#### Scenario: Setting up production
- **WHEN** an operator sets production up
- **THEN** they pass the hostname and app name as arguments, the signing key is generated on the spot into the host's secret store, and nothing they entered is written to a tracked file

### Requirement: Only the API is public
Production SHALL accept public traffic only over HTTPS to the AppView's API port, at its configured hostname. Metrics SHALL be reachable only on the host's private network. Rate limits SHALL key each request by the client address the host's proxy reports, trusting only that one hop of forwarded headers.

#### Scenario: Metrics from the internet
- **WHEN** anyone on the internet asks for the metrics port
- **THEN** it isn't reachable; only the host's own metrics collector reads it

#### Scenario: A forged forwarded header
- **WHEN** a client sends its own `X-Forwarded-For` addresses
- **THEN** its rate limit is still keyed by the address the proxy saw

### Requirement: An encrypted copy of the database lives off the host
Besides the host's own backups, a dump of the AppView database SHALL be taken daily, encrypted to the operators' public key before it leaves the host's network, and stored with another provider under write-once retention: 14 daily dumps and the first of each month for 3 months, deleted after. A day without a stored dump SHALL alert the operators.

#### Scenario: The daily dump
- **WHEN** the daily dump runs
- **THEN** one encrypted dump is stored at the other provider, and nothing unencrypted leaves the host's network

#### Scenario: A missed dump
- **WHEN** a day passes with no dump stored
- **THEN** the operators are alerted

#### Scenario: Ageing out
- **WHEN** a daily dump is older than 14 days and isn't the first of its month, or a monthly one is older than 3 months
- **THEN** it is deleted

### Requirement: Moderation is staffed before launch
The production checklist SHALL NOT be complete until the app's labeler is configured, Bluesky's moderation labeler is trusted, the triage account is set, and the moderation runbook names an owner and a backup who have the moderator role and have each handled a test report end to end on production.

#### Scenario: No named owner
- **WHEN** everything else on the checklist is done but the runbook names no moderation owner
- **THEN** the checklist is not complete and the app doesn't launch

#### Scenario: A test report
- **WHEN** the owner checks the launch item
- **THEN** they have sent a report from a test account, seen it in the labeler's queue, taken it down, seen it gone from the app, and reversed it
