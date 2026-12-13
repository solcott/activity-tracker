## MODIFIED Requirements

### Requirement: Every site has one known kind
A `feed.site` SHALL name exactly one kind, an open enum. The AppView SHALL index only sites of kinds it knows and SHALL drop others, re-indexing them when a later release learns their kind. The known kinds SHALL be `dive`, `summit`, `pass`, `crag`, `surf` and `swim` until another change adds one.

#### Scenario: Dive site
- **WHEN** the AppView indexes a `feed.site` of kind `dive` that is otherwise valid
- **THEN** it indexes it as a dive site

#### Scenario: Crag
- **WHEN** the AppView indexes an importer's `feed.site` of kind `crag` that is otherwise valid
- **THEN** it indexes it as a crag

#### Scenario: Swim spot
- **WHEN** the AppView indexes a `feed.site` of kind `swim` that is otherwise valid
- **THEN** it indexes it as a swim spot

#### Scenario: Kind not yet known
- **WHEN** a `feed.site` of kind `spot` arrives before the AppView knows that kind
- **THEN** the AppView doesn't index or serve it

### Requirement: The apps share the kinds' creation bounds
The apps SHALL read each kind's radius bounds and default from shared code that agrees with the AppView's settings, and SHALL offer creation only for kinds athletes may create, from an activity of a sport the kind admits.

#### Scenario: Creating from a dive
- **WHEN** an athlete creates a site from their dive
- **THEN** the form offers kind `dive`'s radius of 25 m to 500 m, starting at 100 m

#### Scenario: Creating from a kite session
- **WHEN** an athlete adds a spot from their Kiteboard session
- **THEN** the form offers kind `surf`'s radius of 50 m to 3000 m, starting at 300 m

## ADDED Requirements

### Requirement: Water spots take the sea-glass look
A surf or swim spot's page SHALL take the sea-glass sign with its glyph tile and its Conditions strip, and SHALL show no dive photos (`sites/water-spots`).

#### Scenario: Surf spot page
- **WHEN** a viewer opens a site of kind `surf`
- **THEN** the page shows the sea-glass sign with its glyph tile and the Conditions strip, and no dive photos
