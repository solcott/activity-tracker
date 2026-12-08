## ADDED Requirements

### Requirement: The feed domain has a module of its own
The `feed` domain SHALL live in `:core-data-feed`, beneath `:core-data`, which SHALL NOT be depended on by `:core-data-base`, a bottom-layer domain module or `:core-data-activity`. The module SHALL depend on the layers below it and never on `:core-data`, keep its packages, and be exposed by `:core-data` to its dependents. `./gradlew check` SHALL fail when an API module, the design system or the pure models declare it.

#### Scenario: A lower module depends on feed
- **WHEN** `:core-data-base`, a bottom-layer domain module or `:core-data-activity` declares `:core-data-feed`, or `:core-data-feed` declares `:core-data`
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A presenter after the move
- **WHEN** a presenter, the shared UI or an app shell uses a feed type and depends only on `:core-data`
- **THEN** it compiles without changes, through `:core-data`

#### Scenario: The layers across modules
- **WHEN** a file in `:core-data-feed` imports a declaration from a domain in `:core-data` above layer 4
- **THEN** `./gradlew check` fails and names the file and the import

#### Scenario: Behavior after the move
- **WHEN** the athlete reads the timeline, a post or quote, or searches their own activities, or likes, comments or reposts
- **THEN** it behaves as before, and the database opens at the same schema version
