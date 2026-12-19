# spaces/client-protocol Specification

## Purpose

Defines how the app's clients authenticate to, read from and write to atproto spaces on athletes' PDSes, without an atproto SDK, so later changes can keep private data in spaces.

## Requirements

### Requirement: Space access in the OAuth scope
Every client's OAuth request SHALL ask for a `space:` grant for the `app.activitytracker.space.athlete` space type that covers any authority, owner reads, record create/update/delete and space create/update/delete. Where the deployment uses permission sets, the grant SHALL come from the athlete permission set and the request SHALL hold no `transition:` scope; elsewhere it SHALL be a `space:` scope beside `atproto transition:generic`. The hosted client metadata SHALL declare the same scope.

#### Scenario: Sign-in grants space access
- **WHEN** an athlete signs in on any client against a PDS that resolves the space type's declaration
- **THEN** the granted scope includes the `space:app.activitytracker.space.athlete` permission and Spaces calls with that session aren't refused for a missing scope

#### Scenario: Space grant from the permission set
- **WHEN** an athlete signs in on a deployment that uses permission sets
- **THEN** the request names no separate athlete `space:` scope, and the PDS's granted scope still includes the athlete space permission

#### Scenario: Hosted client metadata matches
- **WHEN** a PDS fetches the AppView's `/oauth/client-metadata.json`
- **THEN** its `scope` equals the scope the native clients request

#### Scenario: Session from before the scope existed
- **WHEN** a session signed in without the `space:` scope makes a Spaces call and the PDS answers `ScopeMissingError`
- **THEN** the call fails with an error that identifies a missing scope, and other features keep working on that session

#### Scenario: Grant without space deletion
- **WHEN** a session signed in before the scope covered space deletion
- **THEN** the Account page reports the sign-in as not current, and offers Sign in again

### Requirement: Credential exchange
To read a space it doesn't own, the client SHALL get a single-use delegation token for that space from the viewer's own PDS, then exchange it for a credential at the PDS of the space's authority. Each exchange SHALL bind the credential to a newly generated P-256 key that no other credential uses.

#### Scenario: Member gets a credential
- **WHEN** a viewer the space's policy admits asks to read the space
- **THEN** the client obtains a delegation token from the viewer's PDS, exchanges it at the authority's PDS, and holds a credential for that space

#### Scenario: Authority's PDS found by DID
- **WHEN** the space's authority is hosted on a different PDS than the viewer
- **THEN** the exchange and reads go to the authority's PDS as resolved from its DID document

#### Scenario: Each credential has its own key
- **WHEN** the viewer obtains credentials for two spaces, or a new credential for a space whose old one expired
- **THEN** each credential request names a different key, and each credential's reads are signed with its own key

### Requirement: Credential reuse
The client SHALL reuse a space's credential until shortly before it expires, SHALL run at most one exchange per space at a time, and SHALL discard a credential the PDS reports as expired or revoked and obtain a new one.

#### Scenario: Repeated reads reuse the credential
- **WHEN** the viewer reads the same space several times within the credential's lifetime
- **THEN** only one delegation token and one exchange are made

#### Scenario: Concurrent reads share one exchange
- **WHEN** several reads of the same space start at once with no credential cached
- **THEN** exactly one exchange runs and every read uses its result

#### Scenario: Credential near expiry is refreshed
- **WHEN** a read starts less than 5 seconds before the cached credential expires
- **THEN** the client obtains a new credential before reading

#### Scenario: Revoked or expired credential
- **WHEN** a read with a cached credential fails with `JwtExpired` or `CredentialRevoked`
- **THEN** the client discards that credential, obtains a new one and retries the read once

#### Scenario: Sign-out clears credentials
- **WHEN** the athlete signs out
- **THEN** no cached credential or signing key from that session is used again

### Requirement: Denied access is a result, not an error
When the authority's PDS refuses a viewer access to a space, the client SHALL report "no access" for that read as a distinct outcome from failures such as network errors.

#### Scenario: Non-member read
- **WHEN** a viewer the space's policy doesn't admit reads a record from it and the PDS answers `AccountNotAuthorized`, `AppNotAuthorized` or `NotAuthorized`
- **THEN** the read returns a no-access outcome, not an exception, and the denial is not cached as a credential

#### Scenario: Refusal answered as not found
- **WHEN** a viewer the space's policy doesn't admit reads a record from it and the PDS answers `SpaceNotFound`, as the reference authority does for a refused account
- **THEN** the read returns a not-found outcome, not an exception, and the client draws no conclusion about whether the space exists

#### Scenario: Network failure stays an error
- **WHEN** the authority's PDS can't be reached during a read
- **THEN** the read fails with an error, distinguishable from no access

### Requirement: Owner reads without a credential
The client SHALL read the signed-in athlete's own spaces with the athlete's session, without a delegation token or credential.

#### Scenario: Owner reads their own record
- **WHEN** the signed-in athlete reads a record from a space they are the authority of
- **THEN** the read uses their session on their own PDS and makes no credential exchange

### Requirement: Member reads
With a credential, the client SHALL fetch a single record, list a collection's records with paging, and fetch a blob from a space on the repo owner's PDS.

#### Scenario: Fetch a record
- **WHEN** a member fetches a record by collection and rkey
- **THEN** the client returns its value, or a not-found outcome if there is no such record

#### Scenario: List records
- **WHEN** a member lists a collection with a limit
- **THEN** the client returns at most that many records and a cursor to continue

#### Scenario: Fetch a blob
- **WHEN** a member fetches a blob a space record references
- **THEN** the client returns the blob's bytes

### Requirement: Owner writes
The signed-in athlete SHALL be able to create one of their spaces, look it up, update its policy, and put and delete records in it, all authenticated with their session. A space is created and updated with a single `policy` (`com.atproto.space.createSpace`, `getSpace`, `updateSpace`); an update replaces the whole policy.

#### Scenario: Create a space
- **WHEN** the athlete creates a space of type `app.activitytracker.space.athlete` with a given key and a `com.atproto.managedspace.policy` naming the AppView as managing app
- **THEN** the space exists at `at:space/{did}/app.activitytracker.space.athlete/{key}`

#### Scenario: Create an existing space
- **WHEN** the athlete creates a space that already exists
- **THEN** the client reports that it exists rather than failing, so callers can create spaces lazily

#### Scenario: Update a space's policies
- **WHEN** the athlete's existing space has a policy other than a `managedspace` policy naming the current AppView (another managing app, another policy type, or published records turned on)
- **THEN** the client replaces it with that policy, and a later lookup of the space returns exactly it

#### Scenario: Matching policy left alone
- **WHEN** the athlete's existing space's policy, with the PDS's defaults filled in, already equals the one the client would set
- **THEN** the client sends no update

#### Scenario: Put is idempotent
- **WHEN** the athlete puts the same record at the same collection and rkey twice
- **THEN** both calls succeed and the space holds one record with that value

#### Scenario: Delete a record
- **WHEN** the athlete deletes a record from their space
- **THEN** a later owner read of it returns not found

### Requirement: Credential requests carry their key in the body
A credential request (`com.atproto.space.authorizeSpaceSync`) SHALL be a JSON POST whose body holds the space, the delegation token and the P-256 `did:key` the credential will bind (`credentialKey`), and SHALL carry no `Authorization` header and no signature. A client's request SHALL carry no `notify`, so it registers for no notifications.

#### Scenario: Credential request is unsigned
- **WHEN** the client asks an authority's PDS for a space credential
- **THEN** the request body holds the space, the delegation token and a P-256 `did:key` as `credentialKey`, and the request has no `Authorization`, `Signature-Input` or `Signature` header

#### Scenario: Clients don't register
- **WHEN** an app client asks an authority's PDS for a space credential
- **THEN** the request body has no `notify`

### Requirement: Signed credentialed reads
Each credentialed read SHALL carry an RFC 9421 signature labelled `atproto-space-credential` and tagged `atproto-space-credential`, made with the ECDSA P-256 key its credential is bound to.

#### Scenario: Credentialed read is signed
- **WHEN** the client reads a space record with a credential
- **THEN** the request carries `Authorization: Atproto-Space-Credential <credential>`, `Atproto-Space-Audience: <repo owner DID>` and a signature covering both headers with `tag="atproto-space-credential"`, made with the key that credential binds

#### Scenario: Signature matches the reference implementation
- **WHEN** the client signs a fixed request with a fixed key
- **THEN** the signature base and headers are byte-identical to those the pinned PDS image's `@atproto/space` code produces for the same input, with the signature in padded base64

### Requirement: Member record reads are MAC-verified
A member's record read SHALL ask the repo owner's PDS for a record MAC (`Accept-Signature`, profile `atproto-space-record`) under a key agreed by HPKE secret export with the owner's `#atproto_kem` key, sending a fresh key share as the `keyid` for every request. It SHALL return the record only when the response carries a valid MAC: an RFC 9421 `hmac-sha256` signature covering exactly the `Atproto-Space-Record` header, whose `uri` and `cid` are the URI asked for and the body's CID.

#### Scenario: Valid MAC
- **WHEN** a member fetches a record and the response carries a valid record MAC
- **THEN** the client returns the record

#### Scenario: Signed header disagrees with the body
- **WHEN** the `Atproto-Space-Record` header a valid MAC covers names another URI, or a CID other than the body's
- **THEN** the MAC check fails as if the MAC were wrong

#### Scenario: Signature over other components
- **WHEN** the response's signature tagged `atproto-space-record` covers any components other than exactly `("atproto-space-record";sf)`, or names a `keyid` or `alg` other than the request's key share and `hmac-sha256`
- **THEN** the MAC check fails

#### Scenario: Signature under another label
- **WHEN** the host answers with the MAC under a label other than the one the client asked for
- **THEN** the client finds it by its `atproto-space-record` tag and checks it as usual

#### Scenario: MAC matches the reference implementation
- **WHEN** the client asks for and checks a MAC with a fixed author key and key share
- **THEN** its `Accept-Signature` and shared secret (HPKE base mode, DHKEM P-256, HKDF-SHA256, export only, `info` `atproto-mac`) are byte-identical to those the pinned release's `@atproto/space` produces for the same input, and it accepts the commit and record MAC headers that code makes under that secret

#### Scenario: Retry after a rotated key
- **WHEN** a member's record read gets a MAC that doesn't verify
- **THEN** the client resolves the owner's DID document again and retries once with a new key share, returning the record if that MAC verifies

#### Scenario: MAC still wrong
- **WHEN** the retried read's MAC doesn't verify either, or the response has no MAC
- **THEN** the read fails with an error, not a found or no-access outcome, and the record isn't returned

#### Scenario: Owner reads need no MAC
- **WHEN** the signed-in athlete reads a record from their own space with their session
- **THEN** the request asks for no MAC and the read succeeds as before

### Requirement: Spaces used only where the PDS supports them
A session SHALL use spaces only when its OAuth scope grants space access and the athlete's PDS serves Spaces. At session start, the client SHALL probe the PDS once, as the athlete, by calling `com.atproto.space.getSpace` without its required `space`. When the probe can't tell, the session SHALL decide from the scope alone.

#### Scenario: Supported PDS
- **WHEN** an athlete signs in with the `space:` scope on a PDS that refuses the probe's missing `space` parameter
- **THEN** non-public visibilities are available as before

#### Scenario: PDS without Spaces
- **WHEN** an athlete signs in on a PDS that answers the probe `MethodNotImplemented`
- **THEN** the session writes nothing to spaces, and public features work as before

#### Scenario: Other client errors
- **WHEN** the athlete's PDS answers the probe with a client error other than 401 or 403
- **THEN** the session treats the PDS as without Spaces

#### Scenario: Lookup fails
- **WHEN** the athlete's PDS doesn't answer the probe at session start, or answers it 401, 403 or with a server error
- **THEN** the session's spaces access follows its scope alone

### Requirement: Unsupported PDS refused with its own message
On a PDS without Spaces support, a non-public save SHALL be refused before anything is written, with a message that the athlete's server doesn't support private data yet, and SHALL NOT be shown as a request to sign in again.

#### Scenario: Followers activity on an unsupported PDS
- **WHEN** an athlete whose PDS lacks Spaces support publishes an activity as Followers
- **THEN** nothing is written, and the app shows the unsupported-server message with no sign-in-again action

#### Scenario: Visibility picker on an unsupported PDS
- **WHEN** an athlete whose PDS lacks Spaces support opens a form with a visibility picker
- **THEN** it offers only Public and says their server doesn't support private activities yet, not to sign in again

#### Scenario: Old scope on a supported PDS still asks to sign in
- **WHEN** an athlete whose PDS supports Spaces but whose session predates the `space:` scope makes a non-public save
- **THEN** the app asks them to sign in again, as before

### Requirement: Owner deletes a space
A client SHALL be able to delete one of the signed-in athlete's own spaces by its URI. Deleting a space that no longer exists SHALL succeed as already done, so a repeated delete is harmless. A refusal for a missing scope SHALL be reported as such.

#### Scenario: Deleting a tier space
- **WHEN** alice's client deletes her Followers space
- **THEN** the PDS no longer has it, and the AppView, prompted by her PDS's notice and confirmed by its next authorization of the space, drops what it held from it

#### Scenario: Already deleted
- **WHEN** alice's client deletes her `self` space a second time
- **THEN** the call succeeds without error

### Requirement: Space URIs
Clients and the AppView SHALL write and accept space URIs only in the `at:space/` form of the 2026-11-24 Spaces alpha: a space as `at:space/{did}/{type}/{skey}`, a record in it as `at:space/{did}/{type}/{skey}/{repo}/{collection}/{rkey}`. The authority and repo SHALL be DIDs. The earlier `at://{did}/space/...` form, a handle authority and any other number of parts SHALL be refused. A member read SHALL check the record MAC against the record URI in this form.

#### Scenario: Space URI built
- **WHEN** the client names alice's `followers` space
- **THEN** it sends `at:space/did:plc:alice/app.activitytracker.space.athlete/followers`

#### Scenario: Old form refused
- **WHEN** a host or a caller supplies `at://did:plc:alice/space/app.activitytracker.space.athlete/followers`
- **THEN** it isn't accepted as a space URI

#### Scenario: Member read under the new form
- **WHEN** a member reads a record from alice's `followers` space
- **THEN** the read succeeds only if the `Atproto-Space-Record` header's `uri` is `at:space/did:plc:alice/app.activitytracker.space.athlete/followers/{repo}/{collection}/{rkey}` and its MAC verifies

### Requirement: Clients ask for club participation scopes
Every client's OAuth request and the hosted client metadata SHALL also ask for the Atmosphere Groups participation permission set (`include:org.atgrp.authParticipate`). Its scopes cover the athlete's own `org.atgrp.inbox` space (creating and reading it, but not deleting a club's record there) and writing their `org.atgrp.confirmation` into a group's `members` space; no separate `space:` scope is asked for.

#### Scenario: New sign-in
- **WHEN** an athlete signs in
- **THEN** the authorization request includes the participation set, and the client metadata declares it

### Requirement: Sessions without club scopes offer to sign in again
A session without the club scopes SHALL hide Clubs' join, invite and create actions, and SHALL offer to sign in again rather than fail when they are used.

#### Scenario: Older session
- **WHEN** an athlete signed in before clubs existed opens a club
- **THEN** the page offers to sign in again to join, instead of a Join button that fails

### Requirement: Group sessions beside the user session
A client SHALL be able to hold, beside the signed-in athlete's session, at most one session per club account the athlete administers. Each group session SHALL:
- be DPoP-bound
- be kept in secure storage, tied to the athlete's account
- be refreshed like the athlete's own session
- be dropped on sign-out or when the club's host refuses it

Club writes made as the club SHALL use only that club's group session.

#### Scenario: Sign-out
- **WHEN** an athlete who administers two clubs signs out
- **THEN** both group sessions are gone from the device

### Requirement: Club sessions keep the spelled-out club scopes
Signing in as a club and provisioning a club SHALL ask for `atproto`, the Atmosphere Groups admin set and the club's grants as `space:` and `rpc:` scopes spelled out, whether or not the deployment uses permission sets, and no `transition:` scope: group hosts resolve a permission set only through `_lexicon.` DNS, so a club's host can't be relied on to resolve the app's club set. The club set stays published, and the hosted client metadata declares it, so club sessions can move to it once hosts resolve it.

#### Scenario: Signing in as a club
- **WHEN** a club owner signs in to their club on a deployment that uses permission sets
- **THEN** the request holds the spelled-out club scopes and not the club set, and the owner can edit the club's profile and pin threads

#### Scenario: Provisioning a club
- **WHEN** an athlete provisions a new club on a group host
- **THEN** the club's session is granted the same spelled-out club scopes
