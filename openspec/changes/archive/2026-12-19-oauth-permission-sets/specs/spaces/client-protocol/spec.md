# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Club sessions keep the spelled-out club scopes
Signing in as a club and provisioning a club SHALL ask for `atproto`, the Atmosphere Groups admin set and the club's grants as `space:` and `rpc:` scopes spelled out, whether or not the deployment uses permission sets, and no `transition:` scope: group hosts resolve a permission set only through `_lexicon.` DNS, so a club's host can't be relied on to resolve the app's club set. The club set stays published, and the hosted client metadata declares it, so club sessions can move to it once hosts resolve it.

#### Scenario: Signing in as a club
- **WHEN** a club owner signs in to their club on a deployment that uses permission sets
- **THEN** the request holds the spelled-out club scopes and not the club set, and the owner can edit the club's profile and pin threads

#### Scenario: Provisioning a club
- **WHEN** an athlete provisions a new club on a group host
- **THEN** the club's session is granted the same spelled-out club scopes
