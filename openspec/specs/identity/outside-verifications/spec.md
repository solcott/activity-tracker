# identity/outside-verifications Specification

## Purpose

Honour the public `app.bsky.graph.verification` records of verifiers the operator trusts: index them only from trusted verifiers, count one only while it still describes the account or club it names, show the counted ones as a "Verified by" badge that grants nothing else, and tell only the subject when a verification has stopped counting.

## Requirements

### Requirement: Operators choose the outside verifiers that count
The admin site SHALL keep a list of trusted outside verifiers, each a DID with the name the app shows for it and a position in the operator's order, starting empty. Adding, renaming, reordering and removing a verifier SHALL be operator-only actions recorded with who did it and when. The name shown SHALL be the operator's, never read from the verifier's own profile.

#### Scenario: Trusting Bluesky's verifier
- **WHEN** an operator adds Bluesky's verifier account with the name "Bluesky"
- **THEN** its verifications count from then on, shown as "Verified by Bluesky", and the audit trail names the operator

#### Scenario: Verifier renames itself
- **WHEN** a trusted verifier changes its display name to "Official Verification Service"
- **THEN** the app still shows the name the operator set

#### Scenario: Removing a verifier
- **WHEN** an operator removes a trusted verifier
- **THEN** none of its verifications count any longer, and its stored records are dropped

### Requirement: Verifications are read, never written
The AppView SHALL index `app.bsky.graph.verification` records from Jetstream only when their author is a trusted verifier at the time, idempotently, removing a record when it is deleted and replacing it when updated. Trusting a verifier SHALL reindex that verifier's existing verification records. The app SHALL never write a verification record.

#### Scenario: Untrusted author
- **WHEN** an account that isn't a trusted verifier writes an `app.bsky.graph.verification`
- **THEN** the AppView stores nothing

#### Scenario: Earlier records
- **WHEN** an operator trusts a verifier that verified @mayalindqvist.com a year ago
- **THEN** that earlier verification is indexed and can count

#### Scenario: Subject joins later
- **WHEN** an account a trusted verifier verified signs up here after the record was indexed
- **THEN** the verification counts for it without the verifier writing again

### Requirement: A verification counts only while it still describes the subject
A verification SHALL count only while its verifier is trusted, its `handle` equals the subject's current verified handle (compared lowercased), and its `displayName` equals the name the subject shows here exactly after Unicode NFC normalisation: an account's profile name, or a club's name. A withheld reserved name SHALL never match. Deleting the record SHALL end it.

#### Scenario: Name changed
- **WHEN** Bluesky verified "Maya Lindqvist" at @mayalindqvist.com, and Maya changes her name here to "Maya Lindqvist 🇸🇪"
- **THEN** the verification doesn't count until her name matches again or Bluesky verifies her again

#### Scenario: Handle no longer verifies
- **WHEN** @mayalindqvist.com stops resolving back to Maya's DID
- **THEN** her handle shows as `handle.invalid` and the verification doesn't count

#### Scenario: Different name on Bluesky
- **WHEN** Maya's name on Bluesky differs from the verified one but her name here matches it
- **THEN** the verification counts here

### Requirement: A counted verification shows and grants nothing
Profile, organization and club views SHALL carry each counted verification as its verifier, the verifier's shown name and its date, in the operator's order. A counted verification SHALL NOT set a class, make an account an organization or a reservation's owner, or grant anything.

#### Scenario: No class
- **WHEN** Bluesky's verification of @draper.ut.us counts
- **THEN** its badge still has no class until an operator sets one

### Requirement: The verified badge
Profile, organization and club headers SHALL show a counted verification as a neutral chip reading "Verified by" and the first counted verifier's shown name, after the domain badge in the header's badge row, for athletes and organizations alike. Tapping it SHALL open a sheet listing every counted verifier with the date it verified the account.

#### Scenario: Athlete
- **WHEN** a viewer opens @mayalindqvist.com, verified by Bluesky
- **THEN** her badge row reads "✓ Verified by Bluesky" beside "Follows you"

#### Scenario: Organization
- **WHEN** a viewer opens @slco.gov, verified by Bluesky
- **THEN** its badge row reads "Land manager", "✓ slco.gov · Government", "✓ Verified by Bluesky"

#### Scenario: Two verifiers
- **WHEN** an account is verified by both trusted verifiers, Bluesky first in the operator's order
- **THEN** the chip reads "Verified by Bluesky", and its sheet lists both with their dates

### Requirement: Only the subject sees a paused verification
When a verification would count but for a changed name or handle, the subject's own view SHALL carry it as paused, with the name and handle it was given for, and the subject's own header SHALL show "Bluesky's verification paused" (with the verifier's shown name) in the chip's place, its sheet saying what was verified and that it shows again when they match. No other viewer SHALL see it.

#### Scenario: Own profile
- **WHEN** Maya opens her own profile after changing her name
- **THEN** she sees "Bluesky's verification paused", and its sheet says Bluesky verified her as "Maya Lindqvist"

#### Scenario: Others
- **WHEN** another athlete opens Maya's profile
- **THEN** they see no verification chip at all
