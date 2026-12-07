## MODIFIED Requirements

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
