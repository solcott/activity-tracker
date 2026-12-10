# dive-sites/site-records Specification

## Purpose

Dive sites as public places: the `feed.diveSite` record, how the AppView validates and indexes it, the status it derives, how duplicates are caught, how many an athlete may create, and how sites are found by area.

## Requirements

### Requirement: A dive site is a public record
A dive site SHALL be a `feed.diveSite` record in its creator's repo, never in a space. It SHALL hold a name, a centre position, a radius in whole metres, its source (`athlete`, `osm` or `agency`) and the licence of its data. It MAY name who to credit for its data and the dive it was placed from.

#### Scenario: Site written
- **WHEN** an athlete publishes a site named "Blue Hole" from their dive
- **THEN** their repo gains a `feed.diveSite` with that name, a centre, a radius, `source` `athlete` and `license` `CC0-1.0`

#### Scenario: Site in a space
- **WHEN** a `feed.diveSite` appears in an athlete's tier space
- **THEN** the AppView ignores it

### Requirement: Only valid sites are indexed
The AppView SHALL index a site only if its name is non-empty after trimming and at most 100 graphemes, its centre is a valid position, its radius is between 25 m and 500 m, and its source is known. It SHALL drop any other site record.

#### Scenario: Radius too large
- **WHEN** a `feed.diveSite` has a radius of 2000 m
- **THEN** the AppView doesn't index it

#### Scenario: Blank name
- **WHEN** a site's name is only spaces
- **THEN** the AppView doesn't index it

### Requirement: Every site has a status
The AppView SHALL give each indexed site one status, `proposed`, `active`, `duplicate` or `archived`, derived by the AppView and never read from the record. A new site that duplicates nothing SHALL be `proposed`, except the segment importer's, which SHALL be `active` from indexing, as its segments are (`segments/segment-records`), so imported sites are listed before anyone dives them.

#### Scenario: Imported site
- **WHEN** the AppView indexes a site from the segment importer's repo that duplicates nothing
- **THEN** it is `active` at once, and search lists it to every viewer

#### Scenario: Earlier imports
- **WHEN** the AppView starts with importer sites indexed `proposed` before this rule
- **THEN** it makes them `active` before any status pass can archive them

### Requirement: A proposed site becomes active or archived
A `proposed` site SHALL become `active` once visits come from at least a configured number of distinct athletes, 3 by default, counting visits of every visibility but revealing only the status. A site still `proposed` 180 days after first indexed SHALL become `archived`.

#### Scenario: Third diver
- **WHEN** a proposed site gets a visit from a third distinct athlete, whose dive is Only me
- **THEN** the site becomes `active`, and no view reveals who counted

#### Scenario: Never dived
- **WHEN** a proposed site has had visits from only its creator for 180 days
- **THEN** it becomes `archived`

### Requirement: Duplicate sites are detected on indexing
When the AppView indexes a new or moved site, it SHALL mark it `duplicate` of the earliest-indexed `proposed` or `active` site whose centre is within 50 m of its own. A duplicate SHALL get no visits and SHALL be re-checked when the site it duplicates is deleted, archived or moved away, becoming `proposed` (or `active`, for the importer's) when it then duplicates nothing.

#### Scenario: Same reef twice
- **WHEN** a second athlete publishes a site 30 m from an active site
- **THEN** the new site is `duplicate` of the existing one

#### Scenario: Neighbouring reefs
- **WHEN** a site is published 200 m from an active site
- **THEN** it isn't a duplicate

### Requirement: Site creation is limited per athlete
The AppView SHALL index at most 10 new sites per creator in any 24 hours and SHALL drop further new sites from that creator in that window. Re-writing an indexed site SHALL NOT count, and the segment importer's account SHALL NOT be limited.

#### Scenario: Eleventh site in a day
- **WHEN** an athlete writes an eleventh new site within 24 hours
- **THEN** the AppView doesn't index it

### Requirement: A site can be checked before publishing
`feed.checkDiveSite` SHALL take a centre position from a signed-in athlete and return every `proposed` or `active` site it would duplicate, and how many more sites the athlete may create in the current 24 hours. A viewer who isn't signed in SHALL be refused.

#### Scenario: Check near an existing site
- **WHEN** an athlete checks a position 20 m from an active site
- **THEN** the AppView returns that site and the athlete's remaining allowance

### Requirement: Sites are looked up and found by area
`feed.getDiveSite` SHALL return a site's view by URI, whatever its status, with its current and original names, centre, radius, source, licence, attribution, status and, for a duplicate, the site it duplicates. `feed.searchDiveSites` SHALL return the sites whose centre lies in a bounding box, at most 100 per page with a cursor: `active` ones to everyone, `proposed` ones only to their creator and athletes with a visit, never `duplicate` or `archived` ones. Handed-off URIs serve their successor.

#### Scenario: Searching a bay
- **WHEN** a viewer searches a bay holding one active and one proposed site they haven't visited
- **THEN** only the active site is returned

#### Scenario: Unknown site
- **WHEN** a viewer asks for a site URI the AppView hasn't indexed
- **THEN** the AppView answers `NotFound`

#### Scenario: Handed-off site
- **WHEN** a viewer asks for the URI of a deleted site the importer has republished
- **THEN** the view is the republished site's, under its own URI

### Requirement: Sites can be found by name
`feed.searchDiveSiteNames` SHALL return the sites whose current name contains a query, ignoring case, at most 100 per page with a cursor, serving exactly the sites `feed.searchDiveSites` would serve the same viewer: `active` ones to everyone, `proposed` ones only to their creator and athletes with a visit, never `duplicate`, `archived`, hidden or taken-down ones. A blank query SHALL return nothing.

#### Scenario: Current name
- **WHEN** a site recorded as "Reef 7" has adopted the name "Shark Alley"
- **THEN** searching "shark" finds it and searching "reef 7" doesn't

#### Scenario: Proposed site
- **WHEN** a proposed site's name matches
- **THEN** its creator and athletes with a visit to it get it, and other viewers don't

### Requirement: Name search ranks and bounds results
`feed.searchDiveSiteNames` SHALL order its results by how well the name matches (the whole name, then its start, then a word's start, then anywhere), then nearest a given centre, else by name. A box, when given, SHALL hold the site's centre and be at most 1 degree a side; a box or centre given in part SHALL be `InvalidRequest`.

#### Scenario: Prefix before anywhere
- **WHEN** a viewer searches "hole" and "Hole in the Wall" and "Blue Hole" match
- **THEN** "Hole in the Wall" comes before "Blue Hole"

### Requirement: Editing or deleting a site updates it everywhere
Re-writing a site record SHALL replace its indexed version and recompute its visits when its centre or radius changed. Deleting it SHALL remove the site, its visits, its name proposals, their votes and its name history, except what a handoff keeps for an `active` site that isn't the importer's (`dive-sites/site-handoffs`).

#### Scenario: Site moved
- **WHEN** a creator moves their site's centre 80 m
- **THEN** its visits are recomputed against the new centre and radius

#### Scenario: Active site deleted
- **WHEN** the creator of an active site deletes its record
- **THEN** the AppView serves neither it nor its visits, and holds a handoff with its centre, radius and names

### Requirement: The dive site page is native on iOS
On iOS a dive site's page SHALL be drawn with the native map filling the page and SwiftUI's own sheet over it, laid out as the shared page is: the dive sign, the Conditions card, the photos, the leader cards, and the Names and About strips as disclosure rows of one grouped section, then the dives, in the shared page's words, its loading and failures as `ui/content-loading` says. Its bar SHALL hold back with no title.

#### Scenario: An active site
- **WHEN** a viewer opens an active site with 31 visits by Bob and conditions from 12 dives
- **THEN** the page shows the map and, in its sheet, the dive sign, the Conditions card, Bob's Top regular card opening the board, and the strips

### Requirement: The native site page explains a site that isn't active
The native page SHALL show OpenStreetMap's credit, opening its copyright page, for an imported site and the data licence, inside About, and for a site that isn't active its status in the status line and what it means in About, opened, with Open the original for a duplicate whose original exists.

#### Scenario: A proposed OpenStreetMap site
- **WHEN** a viewer opens a proposed site imported from OpenStreetMap
- **THEN** the status line reads "Dive site · Proposed", About shows OpenStreetMap's credit, the licence and what Proposed means, and there are no leader cards

#### Scenario: A duplicate
- **WHEN** a viewer opens a duplicate of an earlier site and taps Open the original
- **THEN** the earlier site's page opens over it

### Requirement: The native site page lists its dives as cards
The native page SHALL list the dives at the site the viewer may see as native activity cards, newest first, page by page per `ui/content-loading`, each opening its dive, with no author link and no Like, or say there are none.

#### Scenario: No dives
- **WHEN** the site has no dives the viewer may see
- **THEN** the page reads "No dives here that you can see yet"

### Requirement: The site page opens as the trail page does
On Android, iOS and desktop, a dive site's page SHALL be a sheet over its map (`ui/card-pages`), headed by the dive sign. Under the sign it SHALL show the Conditions card (`dive-sites/site-conditions`), the photos, and for an active site two cards side by side: Top regular, opening the regulars board, and the viewer's own dives.

#### Scenario: An active site
- **WHEN** a viewer with 6 dives opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C, where Bob leads with 31
- **THEN** the sheet shows the dive sign, the Conditions card, then Top regular Bob with 31 dives beside Your dives 6

#### Scenario: No dives of the viewer's
- **WHEN** a viewer who has never dived Blue Hole opens it
- **THEN** the second card reads "None yet"

#### Scenario: A proposed site
- **WHEN** a viewer opens a proposed site with no conditions
- **THEN** the sign shows a Proposed badge and no figures it doesn't have, and the sheet shows no leader cards

### Requirement: The site page folds its details into strips
Under its leader cards the page SHALL show one card of summary strips, Names and About, each with a one-line summary, opening in place one at a time, both closed when the page is first opened and kept as they were when the viewer returns. The dives SHALL follow under "Dives here".

#### Scenario: Opening Names
- **WHEN** a viewer with About open taps Names
- **THEN** Names opens with the proposals and About closes

#### Scenario: Returning from a dive
- **WHEN** a viewer opens Names, then a dive, then goes back
- **THEN** Names is still open

### Requirement: About tells where the site comes from
The About strip SHALL summarise who made the site and its data licence, or OpenStreetMap's credit for an imported site, and SHALL open to how far the site reaches from its centre, the creator, the credit link and the licence.

#### Scenario: An athlete's site
- **WHEN** a viewer reads About on Blue Hole, made by alice
- **THEN** it reads "By @alice.test · Data licence: CC0-1.0", and opened, "Within 100 m of its centre"

### Requirement: The dive sign names the site
The dive sign SHALL read "Dive site" in its kicker, then the site's current name with its status as a status badge unless it is active, and Stat Blocks of its Deepest, Dives and Water temperature, each left out when unknown.

#### Scenario: Blue Hole's sign
- **WHEN** a viewer opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C
- **THEN** the sign reads "Dive site" over Blue Hole with no status badge, 31 m Deepest, 42 Dives and 26° Water

#### Scenario: A proposed site's sign
- **WHEN** a viewer opens a proposed dive site
- **THEN** the sign shows a Proposed status badge

### Requirement: The site page shows photos from its dives
Under its Conditions card the site page SHALL show a strip of the newest photos from the dives at the site the viewer may see, from the dives it has loaded, up to eight, with how many more there are among those, each opening the photos full screen at that photo. With no such photos the strip SHALL be left out.

#### Scenario: Dives with photos
- **WHEN** a viewer opens Blue Hole, whose first page of dives they may see carries 17 photos
- **THEN** the strip shows the newest photos with "+9", and tapping one opens it full screen

#### Scenario: Photos the viewer may not see
- **WHEN** a dive with photos at the site is one the viewer may not see
- **THEN** none of its photos show in the strip

#### Scenario: No photos
- **WHEN** no dive the viewer may see at the site has photos
- **THEN** the page shows no photo strip
