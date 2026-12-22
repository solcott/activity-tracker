# sites/site-records Specification

## Purpose

Sites as public places of every kind: the `feed.site` record (and the `feed.diveSite` records not yet moved), how the AppView validates and indexes it, the status it derives, how duplicates are caught, how many an athlete may create, and how sites are found by area.

## Requirements

### Requirement: A site is a public record
A site SHALL be a `feed.site` record in its creator's repo, never in a space. It SHALL hold its kind (`sites/site-kinds`), a name, a centre position, a radius in whole metres, its source (`athlete`, `osm` or `agency`) and the licence of its data. It MAY name who to credit for its data and the activity it was placed from. A `feed.diveSite` record SHALL be read as a `feed.site` of kind `dive` until it is moved (`sites/site-moves`).

#### Scenario: Site written
- **WHEN** an athlete publishes a site named "Blue Hole" from their dive
- **THEN** their repo gains a `feed.site` of kind `dive` with that name, a centre, a radius, `source` `athlete` and `license` `CC0-1.0`

#### Scenario: Legacy dive site
- **WHEN** the AppView indexes a `feed.diveSite` that hasn't been moved
- **THEN** it is indexed and served as a site of kind `dive`

#### Scenario: Site in a space
- **WHEN** a `feed.site` appears in an athlete's tier space
- **THEN** the AppView ignores it

### Requirement: Only valid sites are indexed
The AppView SHALL index a site only if its kind is known, its name is non-empty after trimming and at most 100 graphemes, its centre is a valid position, its radius is within its kind's bounds (25 m to 500 m for `dive`), and its source is known. It SHALL drop any other site record.

#### Scenario: Radius too large
- **WHEN** a `feed.site` of kind `dive` has a radius of 2000 m
- **THEN** the AppView doesn't index it

#### Scenario: Unknown kind
- **WHEN** a `feed.site` has kind `volcano`, which the AppView doesn't know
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
A `proposed` site SHALL become `active` once visits come from at least its kind's number of distinct athletes, 3 for `dive`, counting visits of every visibility but revealing only the status. A site still `proposed` its kind's number of days after first indexed, 180 for `dive`, SHALL become `archived`.

#### Scenario: Third diver
- **WHEN** a proposed site gets a visit from a third distinct athlete, whose dive is Only me
- **THEN** the site becomes `active`, and no view reveals who counted

#### Scenario: Never dived
- **WHEN** a proposed site has had visits from only its creator for 180 days
- **THEN** it becomes `archived`

### Requirement: Duplicate sites are detected on indexing
When the AppView indexes a new or moved site, it SHALL mark it `duplicate` of the earliest-indexed `proposed` or `active` site of the same kind whose centre is within its kind's duplicate distance of its own, 50 m for `dive`. A duplicate SHALL get no visits and SHALL be re-checked when the site it duplicates is deleted, archived or moved away, becoming `proposed` (or `active`, for the importer's) when it then duplicates nothing.

#### Scenario: Same reef twice
- **WHEN** a second athlete publishes a site 30 m from an active site
- **THEN** the new site is `duplicate` of the existing one

#### Scenario: Neighbouring reefs
- **WHEN** a site is published 200 m from an active site
- **THEN** it isn't a duplicate

#### Scenario: Different kinds
- **WHEN** a site of another kind is published 20 m from an active dive site
- **THEN** it isn't a duplicate of the dive site

### Requirement: Site creation is limited per athlete
The AppView SHALL index at most 10 new sites per creator in any 24 hours, of every kind together, and SHALL drop further new sites from that creator in that window. Re-writing an indexed site or moving one (`sites/site-moves`) SHALL NOT count, and the segment importer's account SHALL NOT be limited.

#### Scenario: Eleventh site in a day
- **WHEN** an athlete writes an eleventh new site within 24 hours
- **THEN** the AppView doesn't index it

### Requirement: A site can be checked before publishing
`feed.checkSite` SHALL take a kind and a centre position from a signed-in athlete and return every `proposed` or `active` site of that kind it would duplicate, and how many more sites the athlete may create in the current 24 hours. A viewer who isn't signed in SHALL be refused.

#### Scenario: Check near an existing site
- **WHEN** an athlete checks a position 20 m from an active site
- **THEN** the AppView returns that site and the athlete's remaining allowance

### Requirement: Sites are looked up and found by area
`feed.getSite` SHALL return a site's view by URI, whatever its status, with its current and original names, centre, radius, source, licence, attribution, status and, for a duplicate, the site it duplicates. `feed.searchSites` SHALL return the sites whose centre lies in a bounding box, at most 100 per page with a cursor: `active` ones to everyone, `proposed` ones only to their creator and athletes with a visit, never `duplicate` or `archived` ones. Handed-off URIs serve their successor.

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
`feed.searchSiteNames` SHALL return the sites whose current name contains a query, ignoring case, at most 100 per page with a cursor, serving exactly the sites `feed.searchSites` would serve the same viewer: `active` ones to everyone, `proposed` ones only to their creator and athletes with a visit, never `duplicate`, `archived`, hidden or taken-down ones. A blank query SHALL return nothing.

#### Scenario: Current name
- **WHEN** a site recorded as "Reef 7" has adopted the name "Shark Alley"
- **THEN** searching "shark" finds it and searching "reef 7" doesn't

#### Scenario: Proposed site
- **WHEN** a proposed site's name matches
- **THEN** its creator and athletes with a visit to it get it, and other viewers don't

### Requirement: Name search ranks and bounds results
`feed.searchSiteNames` SHALL order its results by how well the name matches (the whole name, then its start, then a word's start, then anywhere), then nearest a given centre, else by name. A box, when given, SHALL hold the site's centre and be at most 1 degree a side; a box or centre given in part SHALL be `InvalidRequest`.

#### Scenario: Prefix before anywhere
- **WHEN** a viewer searches "hole" and "Hole in the Wall" and "Blue Hole" match
- **THEN** "Hole in the Wall" comes before "Blue Hole"

### Requirement: Editing or deleting a site updates it everywhere
Re-writing a site record SHALL replace its indexed version and recompute its visits when its centre or radius changed. Deleting it SHALL remove the site, its visits, its name proposals, their votes and its name history, except what a handoff keeps for an `active` site that isn't the importer's (`sites/site-handoffs`).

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
On Android, iOS and desktop, a dive site's page SHALL be a sheet over its map (`ui/card-pages`), headed by the dive sign. Under the sign it SHALL show the Conditions card (`sites/site-conditions`), the photos, and for an active site two cards side by side: Top regular, opening the regulars board, and the viewer's own dives.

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
The About strip SHALL summarise who made the site and its data licence, or OpenStreetMap's credit for an imported site. Opened, it SHALL show how far the site reaches from its centre, the creator, the credit link and the licence. An imported site (source `osm` or `agency`) with access SHALL also show an Access line naming its fee, its permit and its operator, each only when present. An athlete's site SHALL show no Access line, even when its record carries access.

#### Scenario: An athlete's site
- **WHEN** a viewer reads About on Blue Hole, made by alice
- **THEN** it reads "By @alice.test · Data licence: CC0-1.0", and opened, "Within 100 m of its centre"

#### Scenario: A paid spring park
- **WHEN** a viewer opens About on an imported spring whose access has a fee, a permit and the operator Ginnie Springs Outdoors
- **THEN** it shows "Access: Entry fee · Permit required · Ginnie Springs Outdoors"

#### Scenario: An athlete's record with access
- **WHEN** an athlete's dive site record carries access
- **THEN** About shows no Access line

### Requirement: The dive sign names the site
The dive sign SHALL read a kicker, then the site's current name, with its status as a status badge unless the site is active, then Stat Blocks of its Deepest, Dives and Water temperature, each left out when unknown. The kicker SHALL be "Dive site", or "Cave · Dive site" or "Cavern · Dive site" for a site of that type.

#### Scenario: Blue Hole's sign
- **WHEN** a viewer opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C
- **THEN** the sign reads "Dive site" over Blue Hole with no status badge, 31 m Deepest, 42 Dives and 26° Water

#### Scenario: A proposed site's sign
- **WHEN** a viewer opens a proposed dive site
- **THEN** the sign shows a Proposed status badge

#### Scenario: A cave's kicker
- **WHEN** a viewer opens Devil's Eye, whose `diveType` is `cave`
- **THEN** the sign reads "Cave · Dive site" over its name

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

### Requirement: Search filters by kind
`feed.searchSites` and `feed.searchSiteNames` SHALL take the kinds to search and return only sites of those kinds, or of every kind when none are given. Every site view SHALL carry its kind.

#### Scenario: Dive sites only
- **WHEN** the app searches a bay for kind `dive`
- **THEN** only dive sites are returned

### Requirement: A dive site may be a cave or a cavern
A `feed.site` MAY carry `diveType`, an open enum whose known values are `cave` (beyond the daylight zone) and `cavern` (within sight of daylight). Clients SHALL read it only on a site of kind `dive`, and SHALL treat an unknown value, or the field on another kind, as no type. A dive site of either known type is an overhead site. The AppView SHALL index and serve the record as it does today, with the type inside it.

#### Scenario: Type on a summit
- **WHEN** a summit's record carries `diveType` `cave`
- **THEN** its page and rows show no cave look

#### Scenario: Unknown type
- **WHEN** a dive site's `diveType` is `wreck`, a value this build doesn't know
- **THEN** its page and rows show an ordinary dive site

### Requirement: A site may say how to get in
A `feed.site` MAY carry `access`: a fee (boolean), a permit (boolean) and an operator (at most 100 graphemes). Every field SHALL be optional, and like the rest of the record it SHALL be public.

#### Scenario: Operator only
- **WHEN** an imported site's access has only the operator "Vortex Spring Resort"
- **THEN** About's Access line reads "Access: Vortex Spring Resort"

### Requirement: A cave or cavern sign warns of the overhead
The dive sign of a cave or cavern site SHALL end in a band, part of the sign and drawn in its ink on a darker navy. The band SHALL carry a warning triangle, "Overhead environment", and the type's line:
- for a cave, "Cave training required. Without it, stay at the entrance.";
- for a cavern, "Cavern training required. Stay within sight of daylight."

The band SHALL show at every sheet height, because the sign heads the sheet, and screen readers SHALL read it as one phrase. The page SHALL offer no directions or route beyond the site's entry.

#### Scenario: Sheet at its lowest
- **WHEN** a viewer drags a cave site's sheet to its lowest height
- **THEN** the sign still shows the band

#### Scenario: Cavern wording
- **WHEN** a viewer opens Blue Grotto, a cavern
- **THEN** the band reads "Overhead environment" over "Cavern training required. Stay within sight of daylight."

#### Scenario: Ordinary dive site
- **WHEN** a viewer opens a dive site with no type
- **THEN** the sign has no band

### Requirement: Cave and cavern sites carry the line arrow
Wherever a dive site shows its violet ring as a place mark (`PlaceRow`, browse's selection card, an activity's site row), a cave or cavern site's ring SHALL hold the line arrow, cave diving's directional marker, in the same violet. The line arrow is a triangle with a straight back, pointing right, with two slots that each end in a round hole: one cut in from the top edge and one from the bottom. Its row's line SHALL read "Cave · Dive site" or "Cavern · Dive site". On the browse map and the site page's map, the arrow SHALL be drawn at the site's centre inside its circle. The mark SHALL be decorative to screen readers, since the line names the type.

#### Scenario: Browse list
- **WHEN** dive site browse lists Devil's Eye (a cave), Blue Grotto (a cavern) and Vortex Spring (no type)
- **THEN** the first two rows' rings hold the arrow and their lines read "Cave · Dive site" and "Cavern · Dive site", and Vortex Spring's ring is empty

#### Scenario: On the map
- **WHEN** the browse map shows Devil's Eye
- **THEN** its circle has the arrow at its centre

### Requirement: The native site page shows the cave look
The iOS app SHALL draw the band, the kicker, the line arrow in place rows and on its maps, and About's Access line as the shared UI does, from the same shared texts.

#### Scenario: iOS cave page
- **WHEN** a viewer opens Devil's Eye on iOS
- **THEN** the sign reads "Cave · Dive site" and ends in the overhead band

### Requirement: The site page lists what's nearby
When a site has amenities near it (`places/amenities`), its page SHALL show a card of them nearest first before the Names and About strips: "Dive centres nearby" on a dive site, "Nearby" on a summit, pass or crag. Its map SHALL draw their marks and share the card's selection. A site with none SHALL have no card, and the sheet's lead card SHALL be unchanged. iOS SHALL draw it natively.

#### Scenario: Dive site with three nearby
- **WHEN** a viewer using miles opens a dive site with dive centres 6.2 mi and 7.0 mi away and a slipway 6.8 mi away
- **THEN** a "Dive centres nearby · 3" card lists them nearest first, each trailing its distance over "mi away", before the Names and About strips

#### Scenario: Crag with a trailhead
- **WHEN** a viewer opens a crag with a trailhead and its car park within 3 km
- **THEN** a "Nearby · 2" card lists the trailhead and the parking, and the Conditions card still leads

#### Scenario: Remote site
- **WHEN** a viewer opens a dive site with no amenities within its reach
- **THEN** the page has no nearby card and lays out as before

#### Scenario: Selecting a dive centre
- **WHEN** the viewer selects a dive centre row
- **THEN** the map frames its mark and the row opens with its opening hours, phone, website, source and Directions

### Requirement: A site carries a community geo
A `feed.site` MAY carry `location`, a `community.lexicon.location.geo` of its centre (decimal-string latitude and longitude and the site's name), which the app and the segment importer SHALL write on every new or edited site. The integer centre SHALL stay the one the AppView indexes and matches on, and a `location` that disagrees with it by more than the site's radius SHALL be ignored.

#### Scenario: Creating a dive site
- **WHEN** alice creates a dive site at 40.5601234, -111.6512345
- **THEN** its record holds the integer centre and a `location` geo of "40.5601234", "-111.6512345" with the site's name

#### Scenario: An older site
- **WHEN** a site written before this change has no `location`
- **THEN** it is indexed and served as before
