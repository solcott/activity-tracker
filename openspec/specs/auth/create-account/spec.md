# auth/create-account Specification

## Purpose

Lets someone without an ATProto account create one at an existing host from sign-in, and come back signed in, without the app hosting accounts.

## Requirements

### Requirement: Sign-in offers Create an account
The sign-in screen SHALL offer Create an account below Sign in, opening the Create an account page. It SHALL be offered on every platform, and not while sign-in is running or waiting for the browser.

#### Scenario: Opening it
- **WHEN** someone taps Create an account on the sign-in screen
- **THEN** the Create an account page opens

#### Scenario: While signing in
- **WHEN** sign-in is waiting for the browser
- **THEN** Create an account isn't offered

### Requirement: The page lists checked hosts
The Create an account page SHALL list the app's listed hosts and Another host. When the page opens, it SHALL probe each listed host, without auth, for whether it keeps private data (`SpacesSupport`). Each host SHALL say "Keeps private data", "Public only", or that it couldn't be checked. A host that couldn't be checked SHALL stay usable. The page SHALL say that creating an account happens at the host, and that the account can be used with other ATProto apps.

#### Scenario: A host with Spaces
- **WHEN** a listed host refuses the probe's missing `space` parameter
- **THEN** its row says "Keeps private data"

#### Scenario: A public-only host
- **WHEN** a listed host answers the probe `MethodNotImplemented`
- **THEN** its row says "Public only"

#### Scenario: A host that answers only signed-in calls
- **WHEN** a listed host answers the probe `AuthMissing`, as an entryway does
- **THEN** its row says it couldn't be checked, and Sign up is still offered

#### Scenario: Unreachable host
- **WHEN** a listed host doesn't answer the probe
- **THEN** its row says it couldn't be checked, and Sign up is still offered

### Requirement: Another host by address
Another host SHALL take a host's address, check it as a listed host is checked, and offer the same sign-up. An address that isn't a host SHALL be refused with a message, and nothing SHALL be opened.

#### Scenario: A host typed
- **WHEN** someone enters `pds.example.com` and it answers `describeServer`
- **THEN** the page shows whether it keeps private data and offers Sign up

#### Scenario: Not an address
- **WHEN** someone enters "hello"
- **THEN** the page says that isn't a host's address

### Requirement: Sign-up runs OAuth with prompt=create
Sign up SHALL start an authorization at the host's authorization server, found from the host's URL, with `prompt=create` and no `login_hint`, using PAR, PKCE and DPoP as sign-in does.

#### Scenario: Signed up and back
- **WHEN** someone signs up at a host that supports `prompt=create` and approves the app
- **THEN** they come back signed in to their new account

### Requirement: Sign-up checks the new account's server
On completion of sign-up, the new account's DID (the token response's `sub`) SHALL be resolved, and the session SHALL be kept only when that DID's PDS names the same authorization server that issued the tokens. Otherwise, the session SHALL be discarded and the page SHALL say the sign-up couldn't be finished and to sign in with the new handle.

#### Scenario: A DID from another server
- **WHEN** the token response's `sub` resolves to a PDS whose authorization server isn't the one that issued the tokens
- **THEN** no session is kept, and the page says to sign in with the new handle

### Requirement: Hosts without prompt=create open their sign-up page
When a host's authorization-server metadata doesn't list `create` in `prompt_values_supported`, Sign up SHALL open the host's sign-up page in the browser instead, and the page SHALL say to come back and sign in with the new handle.

#### Scenario: No prompt=create
- **WHEN** someone taps Sign up for a host whose metadata lists only `login` and `consent`
- **THEN** the host's sign-up page opens, and the app says to sign in once the account exists

### Requirement: Create an account is native on iOS
On iOS the Create an account page SHALL be drawn with the system's own list, text field and navigation bar, in the shared page's words, checks and choices, and its sign-up SHALL use the same web authentication session as sign-in.

#### Scenario: Hosts on iOS
- **WHEN** someone opens Create an account on iOS
- **THEN** a system list shows each listed host with what its check found, and Another host
