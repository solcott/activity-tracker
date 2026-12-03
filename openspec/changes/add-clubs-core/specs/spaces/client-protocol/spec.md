## ADDED Requirements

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
