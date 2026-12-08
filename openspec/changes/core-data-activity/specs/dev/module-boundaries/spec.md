## ADDED Requirements

### Requirement: The activity domain has a module of its own
The `activity` domain SHALL live in `:core-data-activity`, beneath `:core-data`, which SHALL NOT be depended on by `:core-data-base` or by any bottom-layer domain module. The module SHALL depend on the layers below it and never on `:core-data`, keep its packages, and be exposed by `:core-data` to its dependents. `./gradlew check` SHALL fail when an API module, the design system or the pure models declare it.

#### Scenario: A lower module depends on activity
- **WHEN** `:core-data-base`, `:core-data-feedstate`, `:core-data-auth`, `:core-data-moderation` or `:core-data-recording` declares `:core-data-activity`, or `:core-data-activity` declares `:core-data`
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A presenter after the move
- **WHEN** a presenter, the shared UI or an app shell uses an activity type and depends only on `:core-data`
- **THEN** it compiles without changes, through `:core-data`

#### Scenario: The layers across modules
- **WHEN** a file in `:core-data-activity` imports a declaration from a domain in `:core-data` above layer 3
- **THEN** `./gradlew check` fails and names the file and the import

#### Scenario: Behavior after the move
- **WHEN** the athlete records, imports, publishes, edits, trims, combines or deletes an activity, or the upload queue drains
- **THEN** it behaves as before, and the database opens at the same schema version
