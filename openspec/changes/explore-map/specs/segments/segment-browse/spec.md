# segments/segment-browse Specification

## MODIFIED Requirements

### Requirement: Browse shows trails and roads on a map and in a list
Under All and Trails & roads, Explore (`places/explore`) SHALL show each path (`segments/segment-paths`) with a listed segment crossing the visible area, and each segment group crossing it that lies on no path, one line and one row each, nearest the map's centre first. Both SHALL follow the area as the map moves.

#### Scenario: Moving the map
- **WHEN** an athlete pans the map to a valley with segments on three different trails
- **THEN** the map draws the three trails and the list lists them, nearest the map's centre first

#### Scenario: One trail, several segments
- **WHEN** the visible area holds Ann's whole line and two of its stretches, each as ride, run and hike segments in both directions
- **THEN** the map draws one line for Ann's and the list has one row, "Ann's", reading Trail · 5.40 mi · Ride, Run, Hike · 3 segments

#### Scenario: Segment on no path
- **WHEN** the visible area holds an athlete's segment along a street with no path yet
- **THEN** the list shows it as a segment group's row of its own

#### Scenario: Proposed segment someone else made
- **WHEN** the visible area holds a proposed segment the athlete didn't create and has no effort on
- **THEN** neither the map nor the list shows it, nor a path it alone lies on

### Requirement: Browse opens at the athlete's location
Explore SHALL first centre the map on the athlete's current location: on Android and iOS asking for location permission if it isn't granted, and on desktop asking the operating system's location service once, which shows its own permission prompt. Coming back to the screen SHALL keep the area the athlete last looked at.

#### Scenario: Permission granted
- **WHEN** an athlete with location permission opens Explore for the first time
- **THEN** the map centres on their location and lists the places around it

#### Scenario: Desktop
- **WHEN** an athlete whose computer's location service places them in Burlington opens Explore in the desktop app
- **THEN** the map centres on Burlington and lists the places around it

### Requirement: Browse falls back without a location
When no location is available, because permission is refused, the OS's location is off or has no source, or no fix arrives, Explore SHALL centre on the start of the athlete's latest activity with a route, and failing that, show a prompt to move the map or search by name.

#### Scenario: Permission refused
- **WHEN** an athlete refuses location permission and their latest activity started in Stowe
- **THEN** the map centres on Stowe

#### Scenario: Desktop without location
- **WHEN** an athlete whose computer's location service is off opens Explore in the desktop app, and their latest activity started in Stowe
- **THEN** the app shows no prompt of its own and the map centres on Stowe

### Requirement: A late location moves only an untouched map
When the desktop app's location arrives after Explore has already opened at the latest activity's start or at the prompt, the map SHALL move to the location, unless the athlete has moved the map since it opened, in which case it SHALL stay where they put it. The desktop app SHALL wait for that location no longer than half a minute from opening.

#### Scenario: Answering the permission prompt
- **WHEN** a desktop athlete opens Explore, the map opens at their latest activity's start in Stowe, and they then allow location in the OS prompt that places them in Burlington
- **THEN** the map moves to Burlington

#### Scenario: Moved before the answer
- **WHEN** a desktop athlete opens Explore, pans the map to Montpelier, and only then allows location in the OS prompt
- **THEN** the map stays on Montpelier

### Requirement: Trails and roads can be found by name
A name searched in Explore SHALL find the paths and the segment groups on no path that `feed.searchPathNames` finds, in its order among themselves, one row each. The map SHALL draw those in the visible area, one line each. Clearing the query SHALL return to browsing the area.

#### Scenario: Searching a name
- **WHEN** an athlete types "hogback" with the map over Hogback Mountain
- **THEN** the list shows the Hogback trail above "Hogback Connector", nearest first among equally good matches

#### Scenario: Renamed segment
- **WHEN** a segment on Hogback has adopted the name "Wiggly Woods" and its original name is "Trail 214"
- **THEN** searching "wiggly" lists Hogback and searching "214" doesn't

#### Scenario: Several segments of one trail
- **WHEN** an athlete searches "ann's" and Ann's has its whole line and two stretches, each for three sports both ways, plus a 2.1 mi Ann's elsewhere
- **THEN** the list shows one row for each of the two trails

### Requirement: Browse can be limited to one sport group
Under Trails & roads, Explore SHALL offer a Sport menu chip: All, Ride, Run, Hike, Snow, Snowmobile, Paddle or Motor. Snow SHALL browse the `alpine`, `ski`, `nordic` and `sled` groups together, Snowmobile the `snowmobile` group and Motor the `motor` group. The choice SHALL apply to the map, the list and name results, showing only paths and segment groups with a segment of a chosen group, and SHALL be kept while the screen is kept.

#### Scenario: Only runs
- **WHEN** an athlete chooses Run from the Sport chip over a park with ride-only and run trails
- **THEN** only the run trails are drawn and listed

#### Scenario: One group, both directions
- **WHEN** an athlete chooses Ride and Ann's has ride segments in 3 segment groups
- **THEN** the list has one "Ann's" row reading Ride · 3 segments

#### Scenario: Snowmobile corridors
- **WHEN** an athlete chooses Snowmobile over a valley with Corridor 7 and a resort
- **THEN** only Corridor 7 and the trails with snowmobile segments are drawn and listed, and the resort's runs aren't

#### Scenario: Circuits
- **WHEN** an athlete chooses Motor over a town with a kart circuit, a running track and trails
- **THEN** only the kart circuit is drawn and listed

### Requirement: Browse can be limited to a surface
Under Trails & roads with the sport at All, Ride, Run or Hike, Explore SHALL offer a Surface menu chip: Any surface, Paved, Mixed or Unpaved. A row SHALL be paved when at least 80% of its length of known surface is paved, unpaved when at most 20% is, and mixed otherwise, a path judged by its own surfaces, else its segments', and a segment group by its members'. A row of unknown surface SHALL show only under Any surface. Ski & snowboard and Paddle SHALL offer no Surface chip and SHALL clear it.

#### Scenario: Paved only
- **WHEN** an athlete chooses Paved over an area with a paved road and dirt trails
- **THEN** only the road is drawn and listed

#### Scenario: Snow has no surface
- **WHEN** an athlete with Paved chosen chooses Ski & snowboard
- **THEN** the Surface chip is replaced by the Snow chip and no surface narrows the list

### Requirement: Browse heads its list with a count
The list SHALL start with a heading, "In this area" with the count of rows shown while an area is browsed, or "Results" while a name is searched, with the Sport, Surface and Snow type chips on the heading's line under Trails & roads, wrapping under it when they don't fit. The count SHALL follow the filters.

#### Scenario: An area with twelve rows
- **WHEN** an athlete on a phone browses an area with twelve trails and roads under Trails & roads
- **THEN** the list is headed "In this area · 12", with the Sport and Surface chips on that line

#### Scenario: Narrowed
- **WHEN** the athlete then chooses Paved and two of the twelve are paved
- **THEN** the heading reads "In this area · 2"

#### Scenario: Searching a name
- **WHEN** the athlete searches "ann's"
- **THEN** the list is headed "Results"

### Requirement: Trails & roads browse shows amenities at street zoom
When the map shows a box at most 0.05 degrees a side, Explore under Trails & roads SHALL draw the area's amenities of every kind but dive centres and slipways as amenity marks (`places/amenities`). They SHALL never be listed as rows or counted in the heading. Tapping one SHALL show the card in its amenity form: the amenity's row, its detail lines and Directions, with no Open. iOS SHALL draw it natively.

#### Scenario: Zoomed in near a trailhead
- **WHEN** the athlete zooms browse to a box 0.02 degrees a side holding a trailhead car park and toilets
- **THEN** the map draws both marks, and the heading still counts only trails and roads

#### Scenario: Zoomed out
- **WHEN** the athlete zooms out to a box 0.3 degrees a side
- **THEN** no amenity marks are drawn

#### Scenario: Tapping a parking mark
- **WHEN** the athlete taps a parking mark
- **THEN** the card pins with the parking's row, its capacity and fee, and Directions, and no Open

### Requirement: A section's row says its class and today's flow
A `river` path's row SHALL read "Section", its length, its class as the app writes it, then "Low now", "Runnable now" or "High now" while its flow reads so (`segments/whitewater-sections`), then its segment count, with no sport and no one-way wording. The card's line SHALL read the same. Explore SHALL list sections under All, and under Trails & roads with the sport at All or Paddle. iOS SHALL draw it natively.

#### Scenario: Runnable section
- **WHEN** browse lists Westwater Canyon, 17.1 mi, class 3 with a hardest rapid of 4, reading runnable 25 minutes ago, with 4 segments
- **THEN** its row reads "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments"

#### Scenario: Stale reading
- **WHEN** its latest reading is 7 hours old
- **THEN** its row reads "Section · 17.1 mi · Class III (IV) · 4 segments"

#### Scenario: Ride filter
- **WHEN** the athlete narrows browse to Ride
- **THEN** no section is listed

### Requirement: Browse marks rapids and river access at street zoom
At street zoom, under All, and under Trails & roads with the sport at All or Paddle, Explore SHALL draw rapids, put-ins, take-outs and portages as amenity marks, a rapid's holding its class numeral; tapping a rapid's SHALL pin its amenity card with its class and name, no Directions and no Open. A selected section's line SHALL carry the downstream chevrons.

#### Scenario: Zoomed in on a canyon
- **WHEN** the athlete zooms browse to a box 0.02 degrees a side holding Skull and a portage
- **THEN** the map draws a "IV" mark and a portage mark, and the heading still counts only trails and roads

## REMOVED Requirements

### Requirement: Trails & roads mode in the Search tab
**Reason**: Explore replaces the Search tab's modes and the split map and list; Trails & roads is a kind chip.
**Migration**: See `places/explore`.

### Requirement: Browse needs a close enough view
**Reason**: Explore replaces the Search tab's modes and the split map and list; the rule covers every place.
**Migration**: See `places/explore`.

### Requirement: Map and list share a selection
**Reason**: Explore replaces the Search tab's modes and the split map and list; the rule covers every place.
**Migration**: See `places/explore`.

### Requirement: Name search has a scope
**Reason**: Explore replaces the Search tab's modes and the split map and list; the scope covers every place.
**Migration**: See `places/explore`.

### Requirement: Browse shows why trails and roads couldn't load
**Reason**: Explore replaces the Search tab's modes and the split map and list; the rule covers every place.
**Migration**: See `places/explore`.

### Requirement: The Search tab is native on iOS
**Reason**: Explore replaces the Search tab's modes and the split map and list; Explore is native on iOS.
**Migration**: See `places/explore`.

### Requirement: Native athlete search uses the system's search field
**Reason**: Explore replaces the Search tab's modes and the split map and list; Find athletes is its own page (`graph/people-lists`).
**Migration**: See `places/explore`.

### Requirement: Trails & roads browse is native on iOS
**Reason**: Explore replaces the Search tab's modes and the split map and list; Explore is native on iOS.
**Migration**: See `places/explore`.

### Requirement: The map sits over the list
**Reason**: Explore replaces the Search tab's modes and the split map and list; the map fills the page.
**Migration**: See `places/explore`.

### Requirement: A selection pins its card
**Reason**: Explore replaces the Search tab's modes and the split map and list; the card takes the sheet or floats.
**Migration**: See `places/explore`.

### Requirement: The pinned card opens and clears
**Reason**: Explore replaces the Search tab's modes and the split map and list; the card takes the sheet or floats.
**Migration**: See `places/explore`.
