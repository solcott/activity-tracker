# Spec Delta

## ADDED Requirements

### Requirement: Sign-in asks for the permission sets
Where the deployment uses permission sets, every client's sign-in SHALL ask for `atproto`, the app's athlete set, the Atmosphere Groups participation set, and the separate scopes the sets can't hold, and nothing else. The hosted client metadata SHALL declare every scope any of the app's sign-ins asks for, the club's included.

#### Scenario: New sign-in
- **WHEN** an athlete signs in on a deployment that uses permission sets
- **THEN** the authorization request includes the athlete set and no `transition:` scope

#### Scenario: Client metadata
- **WHEN** a PDS fetches the hosted client metadata
- **THEN** its `scope` lists the athlete set and the club set, and no `transition:` scope

### Requirement: A session granted the old scope keeps working
A session granted `transition:generic` SHALL keep working with no prompt, counted as covering what the athlete set and the blob and `space.for-my.activity` scopes cover. It SHALL still lack any space grant the new scope adds, as it does today.

#### Scenario: Existing session after the update
- **WHEN** alice, signed in before the update with `transition:generic`, opens the app afterwards
- **THEN** she stays signed in, her queued saves upload, and nothing asks her to sign in again

### Requirement: A missing scope points to signing in again
When the PDS refuses a call for a scope the session lacks, the app SHALL NOT end the session. A page whose action was refused SHALL show its sign-in-again notice naming the feature, with Sign in again. A queued save refused that way SHALL be held, not discarded, listed with the other refused uploads with Sign in again in place of Retry, and sent on its own after the athlete signs in again.

#### Scenario: Refused action on a page
- **WHEN** bob's session lacks a scope and he likes a Followers activity
- **THEN** the page shows the sign-in-again notice for likes, and bob stays signed in

#### Scenario: Refused queued save
- **WHEN** the outbox's write of bob's activity is refused for a missing scope
- **THEN** the activity stays on his device, the refused uploads list shows it with Sign in again, and it uploads on its own after he signs in again
