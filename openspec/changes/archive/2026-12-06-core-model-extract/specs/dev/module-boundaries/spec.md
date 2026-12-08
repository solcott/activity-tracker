## ADDED Requirements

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
