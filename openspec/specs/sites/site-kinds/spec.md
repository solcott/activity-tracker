# sites/site-kinds Specification

## Purpose

What a site's kind is and the settings each kind carries, so every kind of place (dive sites now, peaks, crags, spots and venues later) shares one record, one set of rules and one page.

## Requirements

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

### Requirement: Each kind carries its settings
Each kind SHALL have its own settings: radius bounds and default, duplicate distance, the number of distinct visiting athletes that makes a proposed site active, the days after which a proposed site is archived, the sports whose activities may visit it, its visit rule, and whether athletes may create sites of it. Rules that use these SHALL read the site's kind's settings.

#### Scenario: Dive settings
- **WHEN** the AppView checks a dive site
- **THEN** it applies a radius of 25 m to 500 m (100 m by default), a 50 m duplicate distance, 3 athletes to become active, 180 days to archive, sport `dive` except pool sessions (`pool` and `poolApnea`), the entry-position visit rule, and athlete creation allowed

### Requirement: The record allows every kind's radius
The `feed.site` schema SHALL accept a radius of 10 m to 5000 m, so any kind's bounds fit within it. The AppView SHALL enforce each kind's own bounds when indexing, and the apps SHALL offer only the kind's bounds when creating a site.

#### Scenario: Within the schema, outside the kind
- **WHEN** a `feed.site` of kind `dive` has a 1000 m radius
- **THEN** the record is valid to its PDS but the AppView doesn't index it

### Requirement: The site page and browse take their look from the kind
The shared site page SHALL take its sign's look and kicker, its figures and which cards it shows from the site's kind. Explore SHALL list sites of the kinds its chosen chip covers, and every known kind under All (`places/explore`). A dive site SHALL keep the dive sign, its Conditions card, its photos, its leader cards and its dives. A summit or pass SHALL take the granite sign with its elevation tile (`sites/summits`). A crag SHALL take the sandstone sign with its grade tile and its climbers' Conditions card (`sites/crags`).

#### Scenario: Dive site page
- **WHEN** a viewer opens a site of kind `dive`
- **THEN** the page shows the dive sign reading "Dive site", the Conditions card, the photos, the leader cards and the dives, as before sites had kinds

#### Scenario: Summit page
- **WHEN** a viewer opens a site of kind `summit`
- **THEN** the page shows the granite sign reading "Summit" with its elevation tile, and no Conditions card or photos

#### Scenario: Crag page
- **WHEN** a viewer opens a site of kind `crag`
- **THEN** the page shows the sandstone sign with its grade tile and the crag's Conditions card, and no dive photos

### Requirement: The apps share the kinds' creation bounds
The apps SHALL read each kind's radius bounds and default from shared code that agrees with the AppView's settings, and SHALL offer creation only for kinds athletes may create, from an activity of a sport the kind admits.

#### Scenario: Creating from a dive
- **WHEN** an athlete creates a site from their dive
- **THEN** the form offers kind `dive`'s radius of 25 m to 500 m, starting at 100 m

#### Scenario: Creating from a kite session
- **WHEN** an athlete adds a spot from their Kiteboard session
- **THEN** the form offers kind `surf`'s radius of 50 m to 3000 m, starting at 300 m

### Requirement: A site may carry its elevation
The `feed.site` schema SHALL accept an optional elevation in whole metres, from -500 to 9000. The AppView SHALL serve it on a site of a kind that shows it (`summit`, `pass`) and ignore it on others.

#### Scenario: Summit with elevation
- **WHEN** the importer publishes a summit with elevation 3582
- **THEN** `feed.getSite` serves its record with elevation 3582

#### Scenario: Dive site with elevation
- **WHEN** a dive site's record carries an elevation
- **THEN** the dive site page shows no elevation

### Requirement: Water spots take the sea-glass look
A surf or swim spot's page SHALL take the sea-glass sign with its glyph tile and its Conditions strip, and SHALL show no dive photos (`sites/water-spots`).

#### Scenario: Surf spot page
- **WHEN** a viewer opens a site of kind `surf`
- **THEN** the page shows the sea-glass sign with its glyph tile and the Conditions strip, and no dive photos

### Requirement: Venues take the steel look
A venue's page SHALL take the steel sign with its roof tile and facility chips, Your sessions here, Sports here, Regulars and its activities, and SHALL show no leader cards, Conditions card or dive photos (`sites/venues`).

#### Scenario: Venue page
- **WHEN** a viewer opens a site of kind `venue`
- **THEN** the page shows the steel sign reading "Indoor venue" with its facility chips, and no leader cards or Conditions card
