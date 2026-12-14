## MODIFIED Requirements

### Requirement: Every site has one known kind
A `feed.site` SHALL name exactly one kind, an open enum. The AppView SHALL index only sites of kinds it knows and SHALL drop others, re-indexing them when a later release learns their kind. The known kinds SHALL be `dive`, `summit`, `pass`, `crag`, `surf`, `swim` and `venue` until another change adds one.

#### Scenario: Dive site
- **WHEN** the AppView indexes a `feed.site` of kind `dive` that is otherwise valid
- **THEN** it indexes it as a dive site

#### Scenario: Crag
- **WHEN** the AppView indexes an importer's `feed.site` of kind `crag` that is otherwise valid
- **THEN** it indexes it as a crag

#### Scenario: Swim spot
- **WHEN** the AppView indexes a `feed.site` of kind `swim` that is otherwise valid
- **THEN** it indexes it as a swim spot

#### Scenario: Venue
- **WHEN** the AppView indexes an importer's `feed.site` of kind `venue` that is otherwise valid
- **THEN** it indexes it as a venue

#### Scenario: Kind not yet known
- **WHEN** a `feed.site` of kind `spot` arrives before the AppView knows that kind
- **THEN** the AppView doesn't index or serve it

## ADDED Requirements

### Requirement: Venues take the steel look
A venue's page SHALL take the steel sign with its roof tile and facility chips, Your sessions here, Sports here, Regulars and its activities, and SHALL show no leader cards, Conditions card or dive photos (`sites/venues`).

#### Scenario: Venue page
- **WHEN** a viewer opens a site of kind `venue`
- **THEN** the page shows the steel sign reading "Indoor venue" with its facility chips, and no leader cards or Conditions card
