## ADDED Requirements

### Requirement: Club handles are checked off the indexing path
The AppView SHALL verify a club's handle (a group it syncs) soon after it first sees the club, whenever a Jetstream `#identity` event names it, and once its last check is more than 24 hours old. Indexing SHALL never wait on a club's handle check.

#### Scenario: Club seen on Jetstream
- **WHEN** Jetstream carries the declaration of a group the AppView has never seen
- **THEN** the AppView stores the club as `handle.invalid` and starts syncing its spaces at once, without waiting for any lookup, makes its check due ahead of the rest of what's due, and shows its handle once the background check verifies it

#### Scenario: Slow lookups while clubs are seen
- **WHEN** handle lookups or the PLC directory are slow or failing while declarations of new groups arrive
- **THEN** the events after each declaration are indexed without waiting for those lookups

#### Scenario: Club identity event
- **WHEN** a Jetstream `#identity` event names a known club
- **THEN** the AppView makes the club's check due at once and shows its new handle once the check verifies it

#### Scenario: Club notice
- **WHEN** an athlete's client sends `club.notifyClub` for a club
- **THEN** the AppView may verify the club's handle before answering, since that request isn't ingestion


## MODIFIED Requirements

### Requirement: Unreachable lookups keep the last verified handle
When a handle check can't reach the DID document or every handle lookup fails to answer, the AppView SHALL keep the account's last verified handle and retry later. An account with no verified handle yet SHALL show `handle.invalid` until a check succeeds. The same SHALL hold for a club.

#### Scenario: Lookup down for a known account
- **WHEN** re-verifying alice's handle fails because the handle's DNS and well-known lookups can't be reached
- **THEN** alice keeps her last verified handle and is checked again later

#### Scenario: Lookup down for a new account
- **WHEN** the first check for a new account can't reach any handle lookup
- **THEN** the account stays `handle.invalid` and is re-checked later, and shows its handle once a check succeeds

#### Scenario: Lookup down for a known club
- **WHEN** re-verifying a club's handle, after a sighting, a notice or an `#identity` event, can't reach the lookups
- **THEN** the club keeps its last verified handle and is checked again later

### Requirement: Lookups by handle match only verified handles
Every AppView query that takes an actor or a club as a handle SHALL find it only under a handle it verified. A query for `handle.invalid` SHALL find no one.

#### Scenario: Impersonated handle
- **WHEN** a viewer asks for the profile of `alice.example.com` and the only account claiming it failed verification
- **THEN** the AppView answers that the actor isn't found

#### Scenario: Query for handle.invalid
- **WHEN** a viewer asks for the profile of `handle.invalid`
- **THEN** the AppView answers that the actor isn't found

#### Scenario: Lookup by DID
- **WHEN** a viewer asks for an account by its DID while its handle is `handle.invalid`
- **THEN** the AppView returns the account, showing `handle.invalid`

#### Scenario: Club query for handle.invalid
- **WHEN** a viewer asks for the club `handle.invalid` while one or more clubs are stored as `handle.invalid`
- **THEN** the AppView answers that the club isn't found

#### Scenario: Club lookup by DID before its check
- **WHEN** a viewer asks for a club by its DID before its first handle check has run
- **THEN** the AppView returns the club, showing `handle.invalid`
