## ADDED Requirements

### Requirement: The data layer's shared plumbing has a base module
The client's database, its outbox to the PDS, the signed-in session's clients, and the helpers that read and write the athlete's own records and spaces SHALL live in a base data module apart from the domains' repositories.

It SHALL depend on no domain's code: a domain contributes what it adds to the plumbing. The data layer SHALL expose it, and it counts as part of the data layer wherever a rule keeps a module off the data layer.

#### Scenario: The base depends on the data layer
- **WHEN** the base data module's build script adds a dependency on the data layer
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: An API module depends on the base
- **WHEN** an API module, or the shared contracts module, declares a dependency on the base data module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: The design system depends on the base
- **WHEN** a design-system or resources module declares a dependency on the base data module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: A domain adds a kind of queued operation
- **WHEN** a domain adds a kind of queued operation
- **THEN** it contributes that kind from its own code, and the base data module doesn't change

#### Scenario: A queued operation runs after the move
- **WHEN** the outbox drains rows of every existing operation kind, and the athlete retries or discards a refused one
- **THEN** each row is applied, held, retried or discarded as before, and discarding a refused write still restores what it laid over the feed

#### Scenario: The database after the move
- **WHEN** the app starts on a device whose database was written before the move
- **THEN** it opens the same database file at the same schema version, with no migration and no data lost

#### Scenario: A presenter reaches the plumbing
- **WHEN** a presenter, the shared UI or an app shell uses a type that moved to the base data module and depends only on the data layer
- **THEN** it compiles without changes, through the data layer
