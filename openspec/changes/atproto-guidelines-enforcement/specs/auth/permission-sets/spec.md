# auth/permission-sets Specification

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Broad scopes need a reason
A build check SHALL hold the list of scopes each kind of sign-in asks for and fail when a sign-in asks for one that isn't listed. A listed scope that is broad SHALL carry its reason in the list: a `transition:` scope, a wildcard collection, method or blob type, or every kind of write on a collection outside the app's namespace.

#### Scenario: A new scope
- **WHEN** a change adds a scope to the athlete's sign-in without listing it
- **THEN** the check fails, naming the scope

#### Scenario: A broad scope without a reason
- **WHEN** a change asks for every kind of write on another app's collection and lists it with no reason
- **THEN** the check fails, saying to name the kinds of write it needs or give a reason

#### Scenario: The fallback without permission sets
- **WHEN** a deployment whose namespace doesn't resolve asks for `transition:generic`
- **THEN** the check passes, since the list gives the reason
