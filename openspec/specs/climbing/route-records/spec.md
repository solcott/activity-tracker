# climbing/route-records Specification

## Purpose

Climbing routes as public records under their crag: what a route holds, how routes are imported from OpenStreetMap and added by athletes, the statuses the AppView derives for them, how grades are ordered, and how a crag's routes are listed and found.

## Requirements

### Requirement: A route is a public record under its crag
A route SHALL be a `feed.route` record in its creator's repo, never in a space. It SHALL name its crag (a `feed.site` of kind `crag`) and hold a name, a style and its source (`athlete` or `osm`) with the licence of its data. It MAY hold a grade as a string with its grade system, a length in whole metres, a pitch count, the position of its foot and who to credit for its data.

#### Scenario: Imported route
- **WHEN** the importer publishes Return of Chris Snyder at Left Flank
- **THEN** the importer's repo gains a `feed.route` naming Left Flank, with name "Return of Chris Snyder", style `sport`, grade "5.11c" in `yds`, length 25 m, source `osm` and the ODbL licence

#### Scenario: Route in a space
- **WHEN** a `feed.route` appears in an athlete's tier space
- **THEN** the AppView ignores it

### Requirement: Route styles and grade systems
A route's style SHALL be one of the open set sport, trad, top-rope, boulder, aid, ice and mixed. Its grade system SHALL be one of the crags' grade systems (YDS, V-scale, Font, French, UIAA, British, Ewbank, Saxon, Nordic). Clients SHALL show a style or grade system they don't know as written.

#### Scenario: Ice route
- **WHEN** a route's style is `ice` and its grade "WI4" has no known system
- **THEN** the AppView indexes it, and clients show "WI4" as written

### Requirement: Only valid routes are indexed
The AppView SHALL index a route only if its crag is an indexed crag, its name is non-empty after trimming and at most 100 graphemes, its grade is at most 16 characters, its length is 1 to 2,000 m and its pitches 1 to 100 when given, and its source is known. It SHALL drop any other route record. A route whose crag is deleted SHALL stop being served with it.

#### Scenario: Route under a dive site
- **WHEN** a `feed.route` names a site of kind `dive`
- **THEN** the AppView doesn't index it

#### Scenario: Crag deleted
- **WHEN** the importer deletes a crag that has routes
- **THEN** its routes are no longer served

### Requirement: Grades are ordered within their system
Each known grade system SHALL have one ordered scale of its grades, shared by clients and the AppView, giving each grade a whole-number sort index. A grade written in its system's usual forms (such as "5.11c", "V4", "7a+", "6b") SHALL get its index; a grade the scale doesn't hold SHALL get none. Grades SHALL be compared only within one system. Grades without an index SHALL sort after those with one.

#### Scenario: YDS order
- **WHEN** Left Flank's routes are sorted by grade
- **THEN** 5.10a comes before 5.10d, and 5.10d before 5.11a

#### Scenario: Unknown grade string
- **WHEN** an imported route's grade is "5.11-ish"
- **THEN** it has no sort index, is listed after the graded routes, and is shown as written

### Requirement: Every route has a status
The AppView SHALL give each indexed route one status, `proposed`, `active`, `duplicate` or `archived`, derived by the AppView and never read from the record. The segment importer's routes SHALL be `active` from indexing. An athlete's route that duplicates nothing SHALL be `proposed`.

#### Scenario: Imported route
- **WHEN** the AppView indexes a route from the segment importer's repo that duplicates nothing
- **THEN** it is `active`, and the crag's routes list it to every viewer

### Requirement: A proposed route becomes active or archived
A `proposed` route SHALL become `active` once ticks of it come from at least 2 distinct athletes, counting ticks of every visibility but revealing only the status. A route still `proposed` 180 days after it was first indexed SHALL become `archived`. A proposed route SHALL be served only to its creator and to athletes who have ticked it.

#### Scenario: Second climber
- **WHEN** an athlete's proposed route gets a tick from a second athlete, whose climb is Only me
- **THEN** the route becomes `active`, and no view reveals who counted

#### Scenario: Another climber's search
- **WHEN** a third athlete searches the crag's routes while the route is proposed
- **THEN** it isn't listed

#### Scenario: Never ticked by anyone else
- **WHEN** a proposed route has had ticks only from its creator for 180 days
- **THEN** it becomes `archived`

### Requirement: Duplicate routes are detected on indexing
When the AppView indexes a new route, it SHALL mark it `duplicate` of the earliest-indexed `proposed` or `active` route at the same crag whose name matches its own, ignoring case, spacing and punctuation. A duplicate SHALL be re-checked when the route it duplicates is deleted or archived. A tick of a duplicate route SHALL count for the route it duplicates.

#### Scenario: Same route added twice
- **WHEN** an athlete adds "return of chris snyder" at Left Flank, where the imported Return of Chris Snyder is active
- **THEN** the new route is `duplicate` of the imported one, and the athlete's tick of it counts on the imported route

#### Scenario: Same name at another crag
- **WHEN** a route named Bathtub Mary is added at a different crag
- **THEN** it isn't a duplicate

### Requirement: Route creation is limited per athlete
The AppView SHALL index at most 20 new routes per creator in any 24 hours and SHALL drop further new routes from that creator in that window. Re-writing an indexed route SHALL NOT count, and the segment importer's account SHALL NOT be limited.

#### Scenario: Twenty-first route in a day
- **WHEN** an athlete writes a twenty-first new route within 24 hours
- **THEN** the AppView doesn't index it

### Requirement: A route can be checked before publishing
`feed.checkRoute` SHALL take a crag and a name from a signed-in athlete and return every `proposed` or `active` route at that crag it would duplicate, and how many more routes the athlete may add in the current 24 hours. A viewer who isn't signed in SHALL be refused.

#### Scenario: Check an existing name
- **WHEN** an athlete checks "Breakfast burrito" at Left Flank
- **THEN** the AppView returns Breakfast Burrito and the athlete's remaining allowance

### Requirement: Athletes add a missing route
From the tick editor's route search, an athlete SHALL be able to add a route at a crag: its crag (the activity's crag when it has one), name, style (the crag's first style by default), grade from the crag's system's scale or none, and optionally length and pitches. It SHALL be written through the outbox with source `athlete` and licence CC0-1.0, and ticked on the activity it was added from.

#### Scenario: Missing route
- **WHEN** alice searches Left Flank for "Crack Attack", finds nothing, and publishes it as a trad 5.9 of 30 m
- **THEN** her repo gains the route, it is `proposed`, and her activity's ticks gain it

### Requirement: The route form checks first and publishes from its bar
The Add route form SHALL check for duplicates (`feed.checkRoute`) before publishing and offer an existing route instead. It SHALL commit from a publish bar, "Publishes the route" over its parts, with Publish.

#### Scenario: Duplicate offered
- **WHEN** an athlete types the name of a route already at the crag
- **THEN** the form shows that route and offers to tick it instead, and Publish is unavailable until the name differs

### Requirement: Routes are imported from OpenStreetMap
The importer SHALL extract named OSM `climbing=route` and `climbing=route_bottom` elements (nodes, ways at their first node, relation members) and assign each to the crag it belongs to: the crag relation or boulder field it is a member or child of, else the published crag whose radius holds its foot, nearest first. An element under no crag SHALL be dropped and counted in the import's report.

#### Scenario: Route bottom inside a crag
- **WHEN** a named `climbing=route_bottom` node with `climbing:grade:yds_class=5.11c` and `climbing:length=25` lies 40 m from Left Flank's centre, inside its radius
- **THEN** the importer publishes it under Left Flank as a 5.11c of 25 m with id `osm-node-<id>`

#### Scenario: Orphan route
- **WHEN** a named route node lies under no crag
- **THEN** it isn't published, and the report counts it

#### Scenario: Problem in a boulder field
- **WHEN** a named route with `climbing:grade:hueco=V4` lies inside Horse Pens 40's polygon
- **THEN** it is published under Horse Pens 40 as a boulder problem graded V4

### Requirement: Imported routes are published with their crag
Imported route ids SHALL be `osm-<type>-<id>`, stable across imports. Only routes whose crag is published SHALL be published, and a route already published SHALL be updated in place.

#### Scenario: Re-import
- **WHEN** a region is imported again after a route's grade changed in OSM
- **THEN** the same route record is updated with the new grade

### Requirement: Imported routes carry their OSM details
An imported route SHALL take:
- its grade from `climbing:grade:<system>`, preferring the crag's grade system, else the first system present in the crags' order;
- its style from `climbing:sport`, `climbing:trad`, `climbing:toprope`, `climbing:boulder`, `climbing:ice`, `climbing:mixed` or `climbing:aid` set to `yes`, else the crag's first style;
- its length from `climbing:length` in metres (or `climbing:length:max`), and pitches from `climbing:pitches`.

#### Scenario: Grade in the crag's system
- **WHEN** a route at a YDS crag has both `climbing:grade:yds_class=5.10a` and `climbing:grade:french=6a`
- **THEN** it is published as 5.10a in `yds`

### Requirement: A crag's routes are listed by grade
`feed.getCragRoutes` SHALL take a crag, an optional style and a cursor, and return the crag's active routes (and proposed ones the viewer may see), sorted by grade index within the crag's grade system, then by name, with routes in other systems and ungraded routes after. Each route SHALL carry its ascent count and, for a signed-in viewer, their best result on it, both as the ticks rules allow (`climbing/route-ticks`). It SHALL also return the count of the crag's routes per style.

#### Scenario: Left Flank's routes
- **WHEN** a viewer asks for Left Flank's routes
- **THEN** they come easiest first (5.10a Bathtub Mary, then 5.10d Breakfast Burrito), with 58 sport and 6 trad in the style counts

### Requirement: Routes are found by name
`feed.searchRoutes` SHALL take a query of at least 2 characters and an optional crag, and return at most 25 active routes (and proposed ones the viewer may see) whose names match, those at the given crag first, each with its crag's name.

#### Scenario: Search across crags
- **WHEN** an athlete searches "burrito" with Left Flank as the crag
- **THEN** Breakfast Burrito at Left Flank comes first, then matches at other crags

### Requirement: The crag page lists its routes
A crag with routes SHALL show a Routes card on its page: up to 8 routes easiest first under a heading per grade band (5.10, 5.11; V3, V4; 6a, 6b), then "All N routes", opening the Crag routes page, which lists every route the same way with a name search. Style chips SHALL show on both only when the crag has routes of two or more styles. A crag without routes SHALL show no Routes card.

#### Scenario: Left Flank
- **WHEN** a viewer opens Left Flank
- **THEN** its Routes card shows 5.10 with Bathtub Mary and Breakfast Burrito, then 5.11, and "All 64 routes"

#### Scenario: One style
- **WHEN** a crag's routes are all sport
- **THEN** its Routes card shows no style chips

### Requirement: A route row
A route's row SHALL show the grade chip, the name, its style and length (and pitches when more than one), the viewer's best result with a check, and its ascent count trailing, and SHALL open the route.

#### Scenario: Ticked route
- **WHEN** alice sees Breakfast Burrito, which she flashed, in Left Flank's routes
- **THEN** its row reads "Sport · 20 m · ✓ Flash" with 22 trailing

### Requirement: The grade chip
A route's grade SHALL show in lists as a small chip in the crag sign's colours (cream on rust), the grade as written. A route without a grade SHALL show a dash in the chip.

#### Scenario: Ungraded route
- **WHEN** a route has no grade
- **THEN** its rows show a chip holding a dash

### Requirement: The route page
A route's page SHALL be a place page: the crag's map with its ring, and a sheet headed by the route's sign, then the Grade card first in the sheet, then the Ascents card (`climbing/route-ticks`). On iOS the back button SHALL name the crag.

#### Scenario: Opening a route
- **WHEN** a viewer taps Return of Chris Snyder in Left Flank's routes
- **THEN** its page opens over Left Flank's map, with the sign, then the Grade card, then Ascents

### Requirement: The route sign
A route's sign SHALL be the crag's sandstone sign with the route's grade in the tile under the carabiner (the boulder glyph for a boulder problem; the glyph alone with no grade), the style and length as the kicker ("Sport route · 25 m"; "Boulder problem"), the name, the crag and its area as a line under it that opens the crag, and the figures Ascents and Climbers, each left out when zero. A proposed route's sign SHALL show the Proposed badge.

#### Scenario: Return of Chris Snyder
- **WHEN** a viewer opens the route
- **THEN** the sign reads "Sport route · 25 m" over the name, "Left Flank · Red River Gorge" under it, 5.11c in the tile, and 38 Ascents and 31 Climbers

#### Scenario: Proposed route
- **WHEN** alice opens the route she added
- **THEN** its sign shows the Proposed badge

### Requirement: Route pages are native on iOS
The route page, the crag's Routes card and the Crag routes page SHALL be SwiftUI on iOS, from the same presenters, with the sign from the shared sign view, grade bands as list sections and the system's back navigation.

#### Scenario: iOS route page
- **WHEN** a viewer opens a route on iOS
- **THEN** it shows the same sign, Grade card and Ascents as the shared page, as native views
