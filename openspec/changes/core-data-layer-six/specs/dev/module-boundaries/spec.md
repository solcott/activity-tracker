## ADDED Requirements

### Requirement: Each top-layer data domain has a module of its own
Each of the domains `clubs`, `divesites`, `export`, `gear`, `importsave`, `invites`, `segments`, `sport` and `units` SHALL live in a module of its own, `:core-data-<domain>`, beneath `:core-data`, keeping its packages, with `units` at layer 6 and the other eight at layer 7. Each SHALL depend only on modules of a lower layer, and `:core-data` SHALL hold no domain code while exposing every data module to its dependents.

#### Scenario: A domain module depends on a sibling
- **WHEN** one of the layer-7 modules (such as `:core-data-gear`) declares another layer-7 module (such as `:core-data-clubs`), `:core-data-units` declares a layer-7 module, or any of the nine declares `:core-data`
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A lower module depends on a top-layer domain
- **WHEN** `:core-data-base`, a bottom-layer domain module, `:core-data-activity`, `:core-data-feed` or `:core-data-profile` declares one of the nine
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A contract or design-system module depends on a top-layer domain
- **WHEN** an API module, the design system or the pure models declare one of the nine
- **THEN** `./gradlew check` fails and names the module and the dependency

#### Scenario: A presenter after the move
- **WHEN** a presenter, the shared UI, the presenter host or an app shell uses a clubs, gear, segments, export, import, invite, dive site, sport or units type and depends only on `:core-data`
- **THEN** it compiles without changes, through `:core-data`

#### Scenario: The layers across modules
- **WHEN** a file in `:core-data-units` imports a declaration from `segments`, or a file in `:core-data-invites` imports one from `clubs`
- **THEN** `./gradlew check` fails and names the file and the import

#### Scenario: Behavior after the move
- **WHEN** the athlete browses and joins clubs, edits gear, views segments and their boards, changes units, imports or exports activities, invites someone to an activity, or creates a dive site
- **THEN** it behaves as before, every platform's export and import bindings are the same, and the database opens at the same schema version
