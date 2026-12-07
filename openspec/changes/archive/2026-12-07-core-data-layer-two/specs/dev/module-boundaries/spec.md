## ADDED Requirements

### Requirement: The bottom layer of the data domains has modules of its own
The data layer's feed state, account and sign-in, moderation and recording SHALL each live in a module beneath `:core-data`, and none of those modules SHALL depend on `:core-data` or on another domain module. They SHALL keep their packages, so the modules that use them change no import. `:core-data` SHALL expose them to its dependents as it does the base module. `./gradlew check` SHALL fail when one of them is declared by an API module, the design system or the pure models, or declares `:core-data`.

#### Scenario: A domain module depends on the data layer above it
- **WHEN** a layer-2 module declares `:core-data`, or another domain module
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A presenter after the move
- **WHEN** a presenter, the shared UI or an app shell uses a type that moved to a layer-2 module and depends only on `:core-data`
- **THEN** it compiles without changes, through `:core-data`

#### Scenario: The layers across modules
- **WHEN** a file in any data module imports a declaration from a domain in its own layer or a higher one
- **THEN** `./gradlew check` fails, wherever the file lives

#### Scenario: Behavior after the move
- **WHEN** the athlete signs in, publishes, likes, comments, blocks, reports or records
- **THEN** it behaves as before, and the database opens at the same schema version
