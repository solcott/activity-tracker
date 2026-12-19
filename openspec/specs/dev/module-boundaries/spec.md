# dev/module-boundaries Specification

## Purpose

Divides the client's UI code into shared modules and per-feature modules with enforced dependency rules. Features stay isolated from each other, presenters and UIs stay apart, and code several features use has one shared home.

## Requirements

### Requirement: Feature module kinds
Every feature SHALL be split into three modules:
- an API module: its screen keys, states and events;
- a presenter module;
- a UI module.

No shared module and no app module SHALL hold a feature's screens, states, events, presenters or UIs. Each module's kind SHALL be recognizable from its name alone.

#### Scenario: Moved feature
- **WHEN** a feature has been moved into feature modules
- **THEN** its screens, states and events are in its API module, its presenters in its presenter module and its UIs in its UI module, and each module's name ends in `-api`, `-presenter` or `-ui`

#### Scenario: A new screen
- **WHEN** a screen is added to the app
- **THEN** it is added to a feature's API, presenter and UI modules, not to a shared module or the app module

### Requirement: Presenters and UIs never depend on each other
The build SHALL fail when a presenter module depends, directly or through another project module, on a UI module, the shared UI modules or the shared resources. The build SHALL also fail when a UI module depends on a presenter module or the shared presenter module.

#### Scenario: Presenter depends on a UI module
- **WHEN** a presenter module's build script adds a dependency on any `-ui` module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: UI depends on a presenter module
- **WHEN** a UI module's build script adds a dependency on any `-presenter` module
- **THEN** `./gradlew check` fails and names both modules

### Requirement: Features meet only through API modules
A feature's modules SHALL depend on another feature only through that feature's API module. An API module, the shared contracts included, SHALL depend only on the shared contracts, other API modules, the pure model module, the lexicon, the location types, the activity file readers and the text field state module, never on the data layer or the atproto client.

#### Scenario: Presenter navigates to another feature
- **WHEN** a feature's presenter opens another feature's screen
- **THEN** it depends only on that feature's API module, and the build passes

#### Scenario: Reaching into another feature's presenter
- **WHEN** a feature's presenter module depends on another feature's presenter or UI module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: API module depends on an implementation
- **WHEN** an API module depends on any presenter or UI module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: A state holds a text field
- **WHEN** a state in an API module holds a text field's state
- **THEN** its type comes from the text field state module, and the build passes

#### Scenario: A state holds a data-layer value
- **WHEN** a state in an API module holds a value the data layer produces, such as an upload queue view, a moderation decision or a sign-up host
- **THEN** its type comes from the pure model module, and the API module declares no dependency on the data layer

#### Scenario: API module depends on the data layer
- **WHEN** an API module, or the shared contracts module, declares a dependency on the data layer or the atproto client
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: A screen is registered for the signed-in session
- **WHEN** an API module registers a screen for the signed-in session's scope
- **THEN** the scope comes from the pure model module, and the build passes

#### Scenario: A feature's UI module sees no repository
- **WHEN** a feature's UI module is compiled
- **THEN** the data layer is not on its compile classpath through its API module or the shared contracts

### Requirement: Shared code has one home
Code used by more than one feature SHALL live in exactly one shared module for its layer:
- contracts in the shared contracts module;
- presenter helpers in the shared presenter module;
- design-system components in the design-system module;
- domain widgets in the shared UI module;
- strings and drawables in the shared resources module.

It SHALL NOT be copied into features.

#### Scenario: Two features use the same widget
- **WHEN** two features' UIs render the same widget
- **THEN** both import it from the shared UI module, and no copy of it exists in either feature

#### Scenario: Strings
- **WHEN** any UI module or the app module reads a localized string
- **THEN** it reads it from the shared resources module

### Requirement: Moved screens stay covered
Moving a screen into feature modules SHALL NOT drop it from the screenshot coverage check or the content-loading conformance test.

#### Scenario: Screen without a screenshot after the move
- **WHEN** a UI in a feature UI module has no screenshot test file
- **THEN** the screenshot coverage check fails and names the UI

#### Scenario: Loading screen in a feature module
- **WHEN** a state in a feature API module holds content that loads
- **THEN** the content-loading conformance test checks its samples

### Requirement: Moving code does not change the app
Moving code between modules SHALL NOT change what any screen shows or how it behaves.

#### Scenario: Screenshots after the move
- **WHEN** the screenshot tests run after a move
- **THEN** every reference screenshot matches without being updated

### Requirement: The presenter host sees only contracts
The presenter host module SHALL depend only on the shared contracts, feature API modules, the link module, the data layer and the text field state module, never on a presenter module or a UI module. It receives presenters from the app's dependency graph, not from a module it depends on. The link module SHALL itself depend only on the shared contracts, feature API modules and the lexicon.

#### Scenario: The host opens a screen
- **WHEN** the host names a feature's screen, such as a tab's first screen
- **THEN** it depends only on that feature's API module, and the build passes

#### Scenario: The host depends on a UI module
- **WHEN** the presenter host module depends on any UI module, or on the design-system or resources module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: The host depends on a presenter module
- **WHEN** the presenter host module depends on a feature's presenter module or the shared presenter module
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: The link module depends on a presenter module
- **WHEN** the link module depends on a feature's presenter or UI module
- **THEN** `./gradlew check` fails and names both modules

### Requirement: Pure models live apart from the data layer
Client code that holds no state, storage, network access or dependency injection SHALL live in a pure model module, apart from the data layer.

It SHALL declare no dependency on the data layer, the atproto client, a database, an HTTP client or the dependency injection framework; of project modules, only the lexicon, the activity file readers and the location types.

The data layer SHALL expose the pure model module to its dependents.

#### Scenario: The model module depends on the data layer
- **WHEN** the pure model module's build script adds a dependency on the data layer, the atproto client, or any project module other than the lexicon, the activity file readers and the location types
- **THEN** `./gradlew check` fails and names both modules

#### Scenario: The model module takes a database or network library
- **WHEN** the pure model module's build script adds a database, HTTP client or dependency injection library
- **THEN** `./gradlew check` fails and names the module and the library

#### Scenario: A feature reaches a moved type
- **WHEN** a feature's API, presenter or UI module uses a type that moved to the pure model module and depends only on the data layer
- **THEN** it compiles without changes, through the data layer

#### Scenario: Swift reads a moved type
- **WHEN** the iOS app reads a type that moved to the pure model module, such as a chart axis or a unit system
- **THEN** the iOS build passes and no exported declaration that names it is generated as a stub

### Requirement: The design system uses models, not the data layer
The design-system and resources modules SHALL depend on the pure model module for the models they display, never on the data layer.

#### Scenario: The design system formats a distance
- **WHEN** a design-system component uses a unit system, a unit conversion, a chart axis or a sport category
- **THEN** it gets it from the pure model module, and the design-system module declares no dependency on the data layer

#### Scenario: The design system depends on the data layer
- **WHEN** the design-system or resources module's build script adds a dependency on the data layer
- **THEN** `./gradlew check` fails and names both modules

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

### Requirement: The data layer's domains depend on each other in one direction
The data layer's domains SHALL form layers, and a domain's code SHALL use only the domains in layers below its own. From the bottom, the layers SHALL be:
1. the base module;
2. the session's local feed state, the account, sign-in, moderation and recording;
3. activities;
4. the feed;
5. profiles;
6. every other domain;
7. the test-support graphs, which may use any domain.

A lower domain that must act when something happens in a higher one, or that must reach one, SHALL do it through a hook it declares and the higher domain contributes. The lower domain SHALL NOT name the higher one. A check in `./gradlew check` SHALL hold the layers in every source set of the data layer.

#### Scenario: A lower domain imports a higher one
- **WHEN** a file in a domain imports a declaration from another domain in its own layer or a higher one
- **THEN** `./gradlew check` fails and names the file and the import

#### Scenario: A new domain package
- **WHEN** the data layer gains a domain package that the layer check doesn't list
- **THEN** `./gradlew check` fails and names the package, so its layer is chosen rather than assumed

#### Scenario: Signing out after the change
- **WHEN** the athlete signs out, or their session ends
- **THEN** every domain's per-account data for that account is cleared as before: import saves, data exports, club sessions, recent searches and live segments

#### Scenario: Leaving with work pending
- **WHEN** the athlete signs out while uploads, an import save or a data export are still pending
- **THEN** the sign-out check reports the same pending work as before, and leaving cancels and clears the same jobs

#### Scenario: A club sign-in after the change
- **WHEN** a sign-in redirect returns for a club the athlete is signing in to
- **THEN** it completes the club's sign-in and leaves the account's own sign-in as it was

#### Scenario: Publishing an activity after the change
- **WHEN** the athlete publishes, edits, trims or deletes an activity with segment matching on
- **THEN** its segment track is written, replaced or deleted as before. The activity's club feed defaults, the upload queue's import-save rows, the recently used sports and the narrowing of training zones also behave as before.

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
