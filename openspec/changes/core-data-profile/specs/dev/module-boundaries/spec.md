## ADDED Requirements

### Requirement: The profile domain has a module of its own
The `profile` domain SHALL live in `:core-data-profile`, beneath `:core-data`, and no data module below layer 5 SHALL depend on it. The module SHALL depend only on the layers below it, never on `:core-data`, keep its packages, and be exposed by `:core-data` to its dependents. `./gradlew check` SHALL fail when an API module, the design system or the pure models declare it.

#### Scenario: A lower module depends on profile
- **WHEN** `:core-data-base`, a bottom-layer domain module, `:core-data-activity` or `:core-data-feed` declares `:core-data-profile`, or `:core-data-profile` declares `:core-data`
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A presenter after the move
- **WHEN** a presenter, the shared UI or an app shell uses a profile type and depends only on `:core-data`
- **THEN** it compiles without changes, through `:core-data`

#### Scenario: The layers across modules
- **WHEN** a file in `:core-data-profile` imports a declaration from a domain in `:core-data` (layer 6)
- **THEN** `./gradlew check` fails and names the file and the import

#### Scenario: Behavior after the move
- **WHEN** the athlete edits their profile or training thresholds, follows, approves or declines a follow request, blocks or unblocks, or searches for athletes
- **THEN** it behaves as before, and the database opens at the same schema version
