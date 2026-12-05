# identity/handle-verification Specification

## Purpose

Decides which handle the AppView and the client apps show for an account: a handle a DID document claims counts only when it resolves back to that DID, so no account can pass itself off under someone else's handle.

## Requirements

### Requirement: Handles verified both ways
The AppView SHALL store an account's handle only when the handle its DID document claims (`alsoKnownAs`) resolves, through the standard handle lookups, to that same DID. A claimed handle that resolves to another DID, or that no lookup resolves, SHALL be stored as `handle.invalid`. A DID document that claims no handle SHALL give `handle.invalid`.

#### Scenario: Matching handle
- **WHEN** alice's DID document claims `alice.example.com` and `alice.example.com` resolves to alice's DID
- **THEN** the AppView shows alice as `alice.example.com`

#### Scenario: Impersonating DID
- **WHEN** a DID document claims `alice.example.com` but `alice.example.com` resolves to a different DID
- **THEN** the AppView stores and shows that account's handle as `handle.invalid`

#### Scenario: Handle that resolves to nothing
- **WHEN** a DID document claims a handle for which every lookup answers that it has no DID
- **THEN** the AppView stores `handle.invalid`

### Requirement: When handles are checked
The AppView SHALL verify an account's handle soon after the first time it indexes anything from that account, whenever a Jetstream `#identity` event names that account, and again in the background once the account's last check is more than 24 hours old.

#### Scenario: First record from an account
- **WHEN** the AppView indexes the first record from a DID it has never seen
- **THEN** it stores the account as `handle.invalid` at once, without waiting for any lookup, makes its check due ahead of the rest of what's due, and shows the handle once the background check verifies it

#### Scenario: Burst of new accounts
- **WHEN** records from many accounts the AppView has never seen arrive together
- **THEN** indexing goes on without waiting for any lookup, and their checks run in the background one after another, paced

#### Scenario: Identity event
- **WHEN** a Jetstream `#identity` event arrives for a known account, with or without a handle
- **THEN** the AppView makes the account's check due at once and verifies its claimed handle again from a freshly resolved DID document, rather than trusting the handle in the event

#### Scenario: Burst of identity events
- **WHEN** many `#identity` events arrive together, as when PDSes add a key to every account's DID document
- **THEN** indexing goes on without waiting for any lookup, and the checks run in the background one after another, paced, until none is due

#### Scenario: Stale check
- **WHEN** an account's handle was last checked more than 24 hours ago
- **THEN** the AppView re-verifies it without waiting for any event, and updates the stored handle if the result changed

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

### Requirement: Clients verify a DID sign-in's handle
When a person signs in by typing a DID, the client SHALL show the handle the DID document claims only if that handle resolves back to the same DID, and `handle.invalid` otherwise, including when the lookup can't be reached. Signing in SHALL NOT fail because the handle didn't verify.

#### Scenario: Sign in with a DID that claims a matching handle
- **WHEN** someone signs in with alice's DID and her DID document's handle resolves to that DID
- **THEN** the session shows `alice.example.com`

#### Scenario: Sign in with a DID that claims someone else's handle
- **WHEN** someone signs in with a DID whose document claims a handle that resolves to another DID
- **THEN** sign-in completes and the session shows `handle.invalid`

### Requirement: Conflicting DNS records make a handle unresolvable
When the DNS TXT lookup for `_atproto.<handle>` returns `did=` records naming more than one DID, the handle SHALL resolve to no account, with no fallback to the HTTPS `.well-known` lookup. Several records naming the same DID SHALL resolve to that DID.

#### Scenario: Two records name different DIDs
- **WHEN** `_atproto.alice.example.com` has TXT records `did=did:plc:alice` and `did=did:plc:mallory`
- **THEN** resolving `alice.example.com` finds no account, even if its `.well-known/atproto-did` answers with a DID

#### Scenario: Duplicate records name one DID
- **WHEN** `_atproto.alice.example.com` has two TXT records, both `did=did:plc:alice`
- **THEN** `alice.example.com` resolves to `did:plc:alice`

#### Scenario: Unrelated TXT records
- **WHEN** `_atproto.alice.example.com` has one `did=did:plc:alice` record and other TXT records that don't start with `did=`
- **THEN** `alice.example.com` resolves to `did:plc:alice`

#### Scenario: AppView check of a conflicting handle
- **WHEN** a DID document claims a handle whose DNS records name more than one DID
- **THEN** the AppView stores that account's handle as `handle.invalid`
