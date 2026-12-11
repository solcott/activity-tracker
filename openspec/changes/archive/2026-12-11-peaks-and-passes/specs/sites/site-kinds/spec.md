# Spec Delta

## MODIFIED Requirements

### Requirement: Every site has one known kind
A `feed.site` SHALL name exactly one kind, an open enum. The AppView SHALL index only sites of kinds it knows and SHALL drop others, re-indexing them when a later release learns their kind. The known kinds SHALL be `dive`, `summit` and `pass` until another change adds one.

#### Scenario: Dive site
- **WHEN** the AppView indexes a `feed.site` of kind `dive` that is otherwise valid
- **THEN** it indexes it as a dive site

#### Scenario: Kind not yet known
- **WHEN** a `feed.site` of kind `crag` arrives before the AppView knows that kind
- **THEN** the AppView doesn't index or serve it

### Requirement: The site page and browse take their look from the kind
The shared site page SHALL take its sign's look and kicker, its figures and which cards it shows from the site's kind. Browse SHALL list only sites of the kinds it was opened for. A dive site SHALL keep the dive sign, its Conditions card, its photos, its leader cards and its dives. A summit or pass SHALL take the granite sign with its elevation tile (`sites/summits`).

#### Scenario: Dive site page
- **WHEN** a viewer opens a site of kind `dive`
- **THEN** the page shows the dive sign reading "Dive site", the Conditions card, the photos, the leader cards and the dives, as before sites had kinds

#### Scenario: Summit page
- **WHEN** a viewer opens a site of kind `summit`
- **THEN** the page shows the granite sign reading "Summit" with its elevation tile, and no Conditions card or photos

## ADDED Requirements

### Requirement: A site may carry its elevation
The `feed.site` schema SHALL accept an optional elevation in whole metres, from -500 to 9000. The AppView SHALL serve it on a site of a kind that shows it (`summit`, `pass`) and ignore it on others.

#### Scenario: Summit with elevation
- **WHEN** the importer publishes a summit with elevation 3582
- **THEN** `feed.getSite` serves its record with elevation 3582

#### Scenario: Dive site with elevation
- **WHEN** a dive site's record carries an elevation
- **THEN** the dive site page shows no elevation
