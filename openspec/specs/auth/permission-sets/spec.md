# auth/permission-sets Specification

## Purpose

Defines the app's own OAuth permission sets: the lexicons that name what the app may do in an athlete's or a club's account, in words the consent screen shows, which scopes stay outside them, and which deployments ask for them instead of `transition:generic`.

## Requirements

### Requirement: An athlete permission set names what the app does for an athlete
The app SHALL publish a permission-set lexicon, `app.activitytracker.authAthlete`, holding every permission a signed-in athlete's session needs that falls under the app's own namespace: writing each of its record collections in the athlete's repo, calling its AppView's methods, and its own space types' grants (the athlete space and clubs' discussion spaces). It SHALL hold nothing the app doesn't use.

#### Scenario: Writing an activity
- **WHEN** an athlete signed in with the athlete set saves a Public activity
- **THEN** their PDS accepts the `feed.activity` write without any `transition:` scope in the session

#### Scenario: Calling the AppView
- **WHEN** that session opens the feed
- **THEN** the PDS mints service auth for the AppView's timeline method, and the feed loads

#### Scenario: A collection the app doesn't write
- **WHEN** that session tries to write a record in a collection the app never writes, such as `app.bsky.feed.post`
- **THEN** the PDS refuses it for a missing scope

### Requirement: A club permission set names what the app does as a club
The app SHALL publish a second permission-set lexicon, `app.activitytracker.authClub`, holding the permissions under the app's namespace that a club's own session needs: the club, discussion and trails spaces' grants for the collections only the club writes, creating, updating and deleting the club's own vouches in its public repo, and the method a club calls to ask the AppView to read it again.

#### Scenario: Pinning a thread as the club
- **WHEN** a club admin pins a thread through the club's session
- **THEN** the club's host accepts the `club.pin` write in the club's discussion space

#### Scenario: Vouching as the club
- **WHEN** the owner of an organization club that may vouch verifies a team through the club's session
- **THEN** the club's host accepts the `actor.vouch` write in the club's repo, and refuses one of any other collection there

### Requirement: The sets read as plain words on the consent screen
Each permission set SHALL carry a title and a description written for the athlete, saying what the app will do in their account in everyday words. Neither SHALL name an NSID, a collection or a scope.

#### Scenario: Consent screen
- **WHEN** an athlete starts signing in on a PDS that shows permission sets
- **THEN** the consent screen shows the athlete set's title and description, with no NSID in them

### Requirement: Permissions outside the app's namespace are asked for apart
A permission set grants only permissions under its own namespace, so every permission the app needs outside it SHALL be asked for as its own scope beside the sets: uploading blobs of the types the app uploads, writing `space.for-my.activity` records for athletes who share activities, the Atmosphere Groups permission sets, and clubs' events spaces, whose space type is the community calendar's.

#### Scenario: Uploading a photo
- **WHEN** an athlete adds a photo to an activity
- **THEN** the upload is allowed by the session's blob scope, not by the athlete set

#### Scenario: Answering an event
- **WHEN** a member answers Going to a club event
- **THEN** their `calendar.rsvp` write in their copy of the club's events space is allowed by the separate events-space scope

### Requirement: Every collection the app writes is covered
A build check SHALL fail when the app writes a record collection, uploads a blob type or calls a method that no scope it asks for covers, and when a deployment that uses the permission sets asks for any `transition:` scope. A record write SHALL count as covered only when the scopes allow its kind of write: creating needs the create permission, deleting the delete permission, and writing a record at a key whether or not it exists needs both create and update. Each write in a batch SHALL be checked as its own kind.

#### Scenario: New collection without a scope
- **WHEN** a change adds a record type the app writes without adding it to the athlete set
- **THEN** the check fails and names the collection

#### Scenario: Generic scope reintroduced
- **WHEN** a change adds `transition:generic` to the scope a deployment with permission sets asks for
- **THEN** the check fails

#### Scenario: A write of a kind the scope leaves out
- **WHEN** the app asks only to create and delete Bluesky posts, and a change writes one with a put
- **THEN** the tests that make the write fail, naming the collection and the missing update permission

#### Scenario: A batch with one write that isn't covered
- **WHEN** a batch holds a delete in a collection the scopes let the app only create in
- **THEN** the whole batch is refused, naming the collection and the missing delete permission

### Requirement: Only deployments whose namespace resolves ask for the sets
A deployment SHALL ask for the permission sets only when the PDSes it signs athletes in on can resolve the app's lexicons. The local stack SHALL publish the sets with its other lexicons and ask for them. A deployment whose namespace isn't published SHALL keep asking for `transition:generic` in their place, and its hosted client metadata SHALL declare the scope it asks for.

#### Scenario: Local stack
- **WHEN** an athlete signs in on the local stack
- **THEN** the request asks for the athlete set and no `transition:` scope, and sign-in succeeds

#### Scenario: Namespace not published
- **WHEN** a deployment's namespace has no published lexicons
- **THEN** its clients ask for `transition:generic` in place of the sets, and its client metadata declares the same

### Requirement: A PDS that can't resolve a set doesn't strand the athlete
When a PDS refuses an authorization request because it can't resolve one of the app's permission sets, the login screen SHALL say the athlete's server couldn't load the app's permissions and to try again later, and SHALL NOT retry with a wider scope.

#### Scenario: Set lookup fails
- **WHEN** an athlete's PDS answers the authorization request with `invalid_scope` for the athlete set
- **THEN** the login screen says their server couldn't load the app's permissions, and no request asks for `transition:generic`

### Requirement: Broad scopes need a reason
A build check SHALL hold the list of scopes each kind of sign-in asks for and fail when a sign-in asks for one that isn't listed. A listed scope that is broad SHALL carry its reason in the list: a `transition:` scope, a wildcard collection, method, audience, space authority or blob type, or every kind of write on a collection outside the app's namespace.

#### Scenario: A new scope
- **WHEN** a change adds a scope to the athlete's sign-in without listing it
- **THEN** the check fails, naming the scope

#### Scenario: A broad scope without a reason
- **WHEN** a change asks for every kind of write on another app's collection and lists it with no reason
- **THEN** the check fails, saying to name the kinds of write it needs or give a reason

#### Scenario: The fallback without permission sets
- **WHEN** a deployment whose namespace doesn't resolve asks for `transition:generic`
- **THEN** the check passes, since the list gives the reason
