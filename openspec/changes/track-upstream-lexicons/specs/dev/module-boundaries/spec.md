# Spec Delta

## ADDED Requirements

### Requirement: Upstream lexicon code has a module of its own
The Kotlin mirror of the vendored upstream lexicons, the shared atproto base types (identifiers, TIDs, the JSON format, the XRPC descriptor types) and the upstream lexicons' record helpers SHALL live in an upstream lexicon module beneath the app's lexicon module. They SHALL keep their packages, so no code that uses them changes an import, and the app's lexicon module SHALL expose the upstream module to its dependents.

#### Scenario: Code using a base type after the move
- **WHEN** a module uses `Did`, `AtUri` or `AtJson` and depends only on the app's lexicon module
- **THEN** it compiles without changes

#### Scenario: Swift after the move
- **WHEN** the iOS app reads a type that moved to the upstream lexicon module
- **THEN** the iOS build passes and no exported declaration that names it is generated as a stub

#### Scenario: Each namespace in its module
- **WHEN** the lexicon generator runs
- **THEN** it writes `community.lexicon`, `org.atgrp` and `space.for-my` into the upstream module and `app.activitytracker` into the app's lexicon module

### Requirement: Upstream modules import nothing of the app's
The upstream lexicon module and the atproto client module SHALL depend on no project module except each other, and the atproto client only on the upstream lexicon module. Neither SHALL name an `app.activitytracker` NSID, type, error or OAuth scope: what the app needs of them it SHALL pass in or build on its side. `./gradlew check` SHALL fail, naming both modules, when either declares a dependency on any other project module.

#### Scenario: The atproto client depends on the app's lexicons
- **WHEN** the atproto client's build script adds a dependency on the app's lexicon module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: The upstream lexicons depend on the app
- **WHEN** the upstream lexicon module's build script adds a dependency on any other project module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: Space scopes after the change
- **WHEN** the athlete signs in, and when they sign in to a club
- **THEN** the app asks for the same OAuth scopes as before, built on the app's side, and the client reads and writes the same spaces

#### Scenario: A query the AppView doesn't serve to this viewer
- **WHEN** the AppView answers a query with its not-found error
- **THEN** the app treats it as before, as nothing served to this viewer

#### Scenario: An upstream type that used an app type
- **WHEN** the AppView sends a club label with a reason the app knows, and one with a reason it doesn't
- **THEN** the app reads the known reason as before and the unknown one without failing

### Requirement: NSIDs are split along the same line
The constants naming upstream NSIDs SHALL live in the upstream lexicon module and the app's in the app's lexicon module, and the declared departures from the lexicons SHALL be split the same way, one file per module. Code that names an upstream NSID through the app's constants SHALL keep compiling.

#### Scenario: An app constant for an upstream NSID
- **WHEN** app code names the community calendar event's NSID through the app's NSID constants
- **THEN** it compiles without changes and gives the same NSID

#### Scenario: A departure in the wrong file
- **WHEN** the app's departures file declares a departure for a `community.lexicon` def
- **THEN** the drift check fails and names the def and the file it belongs in
