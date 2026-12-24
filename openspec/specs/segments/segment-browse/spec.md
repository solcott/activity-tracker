# segments/segment-browse Specification

## Purpose

Lets a signed-in athlete discover segments: browse the ones around a place on a map and in a list, and find one by name, then open its segment page.

## Requirements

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

### Requirement: Desktop location is used only to open browse
The desktop app SHALL read the athlete's location only to choose where map browse opens, once per opening of the screen, and SHALL NOT store it, record it, or send it anywhere; only the map's visible area goes to the AppView, as on phones. The desktop app SHALL still offer no GPS recording.

#### Scenario: Feed after allowing location
- **WHEN** a desktop athlete has allowed location for browse and opens the feed
- **THEN** the feed offers no Record action

### Requirement: Hovering shows a row on the map and in the list
With a pointer (the desktop app, or Android with a mouse), while the pointer is over a row the browse map SHALL draw its line highlighted as a selected line is drawn. While the pointer is over a path's or segment group's line on the map, its row SHALL be marked. Hovering SHALL NOT scroll the list, move the map or change the selection, and SHALL end when the pointer leaves.

#### Scenario: Hovering a row
- **WHEN** an athlete in the desktop app moves the pointer over Ridge Trail's row
- **THEN** Ridge Trail's line is highlighted on the map until the pointer leaves the row

#### Scenario: Hovering a line
- **WHEN** an athlete in the desktop app moves the pointer over Ridge Trail's line on the map
- **THEN** Ridge Trail's row is marked if it is in view, and the list doesn't scroll

#### Scenario: Hovering a lift
- **WHEN** the pointer is over a ski lift's line
- **THEN** no row is marked

### Requirement: The map shows a selected row's line
When a row is selected from the list and no part of its line lies in the visible area, the browse map SHALL move to show the whole line. Selecting a row whose line already crosses the visible area, or selecting a line on the map, SHALL NOT move the map. Moving the map this way SHALL NOT restart the name search or change its results.

#### Scenario: Selecting a result found Everywhere
- **WHEN** an athlete on a phone over Burlington taps a Kingdom Trails result found Everywhere
- **THEN** the map moves to show that segment's whole line, highlighted, and the list keeps its results and order

#### Scenario: Selecting a row in the area
- **WHEN** an athlete browsing an area with no name query taps a run's row
- **THEN** the map stays where it is and the run's line is highlighted

### Requirement: Lifts appear only on the map
The browse map SHALL draw ski lifts in the visible area in a muted style, distinct from runs and from every rating level's colour (`segments/trail-ratings`), so a resort's layout is recognisable. Lifts SHALL never be listed, selected or found by name.

#### Scenario: Resort area
- **WHEN** an athlete browses a ski resort with five pistes and two chairlifts
- **THEN** the map draws all seven lines, the lifts muted, and the list holds only the five pistes

#### Scenario: Pistes in their colours
- **WHEN** the same resort's pistes are novice, easy, intermediate, advanced and expert
- **THEN** the pistes are drawn white, green, blue, black and double black, and the lifts thin, dashed and grey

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

### Requirement: Snow can be narrowed to one kind
Under Snow, a Snow type menu chip beside the Sport chip SHALL narrow the snow groups to Resort (`alpine`), Backcountry (`ski`), Nordic (`nordic`), Sled (`sled`) or All snow; leaving Snow SHALL forget it. The chip SHALL read "Snow type" at All snow and the kind otherwise.

#### Scenario: Every kind of snow
- **WHEN** an athlete chooses Snow over a resort beside nordic loops and a sled run
- **THEN** the resort's runs, the nordic loops and the sled run are listed, and a Snow type chip offering Resort, Backcountry, Nordic and Sled shows beside the Sport chip

#### Scenario: Nordic only
- **WHEN** that athlete then chooses Nordic from the Snow type chip
- **THEN** only the nordic loops are listed, and the Snow type chip reads "Nordic"

#### Scenario: Read aloud
- **WHEN** an athlete chooses Snow and leaves the Snow type chip at All snow
- **THEN** the Sport chip reads "Snow", drawn filled, and the Snow type chip reads "Snow type", not filled, read aloud as "Snow type: All snow"

### Requirement: The native browse map shares the selection
On iOS a tap on the browse map SHALL select the row whose line is nearest the tap within a finger's width, mark it in the list and bring it into view,
and a tap away from every line SHALL clear the choice. Each time the map stops it SHALL report what it shows, and each new place the
browse screen moves it to SHALL move it once.

#### Scenario: Selecting on the map
- **WHEN** alice taps on Ridge Trail's line on the native map
- **THEN** Ridge Trail is highlighted on the map and marked in the list, scrolled into view

### Requirement: A trail or road row says which sport groups go one way
A trail or road's row SHALL say, after its sport groups, which of them go one way only and which way, as a path view gives it (`segments/segment-paths`), in the wording segment group rows use: once after the sports when every listed sport group goes the same one way, otherwise after each one-way sport group, with the others listed first and plain. When the list is narrowed to one sport group, the row SHALL say only that group's way.

#### Scenario: Downhill-only ride trail
- **WHEN** the name search "rush" finds the Rush trail, whose ride segments go one way only, downhill
- **THEN** its row reads "Trail · 4.70 mi · Ride · Downhill only · 21 segments"

#### Scenario: Mixed trail
- **WHEN** a row lists Clarks, whose ride segments go one way only, uphill, and whose run and hike segments go both ways
- **THEN** its row reads "Trail · 1.42 mi · Run, Hike · Ride uphill only · 3 segments"

#### Scenario: Two-way trail
- **WHEN** a row lists Ann's, with no one-way sport group
- **THEN** its row reads as before, "Trail · 5.40 mi · Ride, Run, Hike · 3 segments"

### Requirement: Browse can be limited to a surface
Under Trails & roads with the sport at All, Ride, Run or Hike, Explore SHALL offer a Surface menu chip: Any surface, Paved, Mixed or Unpaved. A row SHALL be paved when at least 80% of its length of known surface is paved, unpaved when at most 20% is, and mixed otherwise, a path judged by its own surfaces, else its segments', and a segment group by its members'. A row of unknown surface SHALL show only under Any surface. Ski & snowboard and Paddle SHALL offer no Surface chip and SHALL clear it.

#### Scenario: Paved only
- **WHEN** an athlete chooses Paved over an area with a paved road and dirt trails
- **THEN** only the road is drawn and listed

#### Scenario: Snow has no surface
- **WHEN** an athlete with Paved chosen chooses Ski & snowboard
- **THEN** the Surface chip is replaced by the Snow chip and no surface narrows the list

### Requirement: A row's surface follows its paved share
A row SHALL be paved when at least 80% of its length of known surface is paved, unpaved when at most 20% is, and mixed otherwise, a path judged by its own surfaces, else its segments', and a segment group by its members'. A row of unknown surface SHALL show only under Any surface. Choosing a surface SHALL hide rows and lines without loading again.

#### Scenario: Mixed
- **WHEN** a trail is half paved and half dirt
- **THEN** it is listed under Mixed and not under Paved or Unpaved

### Requirement: The selected line keeps its colour
On the browse map, a selected or hovered line SHALL keep its own rating colour on its casing and SHALL be marked by a wide, translucent violet halo under it, never by amber.

#### Scenario: Selecting Ridge Trail
- **WHEN** an athlete taps Ridge Trail, an intermediate trail, on the map
- **THEN** its line stays blue on its casing, with a violet halo around it

### Requirement: Recenter returns to the athlete
Where the location may be read, the browse map SHALL offer Recenter on its trailing edge, which moves the map to where the athlete is now. Where it can't be read (no location, permission refused, or the web), Recenter SHALL NOT show.

#### Scenario: After panning away
- **WHEN** an athlete who allowed location pans the map to another town and taps Recenter
- **THEN** the map moves back to where they are, and the list follows the new area

#### Scenario: Location refused
- **WHEN** an athlete refused location
- **THEN** the map shows no Recenter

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

### Requirement: Filter chips say what they're set to
Each filter chip SHALL read its filter's name while it is at its first choice and the choice otherwise, SHALL be read aloud as the filter's name followed by its choice, and SHALL be drawn filled while it narrows the list.

#### Scenario: Nothing chosen
- **WHEN** an athlete opens browse for the first time
- **THEN** the chips read "Sport" and "Surface", neither filled, and are read aloud as "Sport: All" and "Surface: Any surface"

#### Scenario: Ride chosen
- **WHEN** an athlete chooses Ride from the Sport chip
- **THEN** the chip reads "Ride", drawn filled, and is read aloud as "Sport: Ride"

### Requirement: A narrowed row and its Trail page follow the sport group
When one sport group is chosen, a row SHALL describe only that group's segments, and the Trail page SHALL open with that group chosen.

#### Scenario: Opening narrowed to Ride
- **WHEN** an athlete with Ride chosen opens Ann's
- **THEN** Ann's Trail page opens with Ride chosen

### Requirement: Browse rows trail their distance
Each row SHALL show its rating swatch, its name, a muted line of what it is (the details without the distance) and, while an area is browsed, how far away it is trailing, the number over its unit. A name result SHALL show nothing trailing.

#### Scenario: Ridge Trail's row
- **WHEN** an athlete using kilometres browses an area where Ridge Trail is 0.12 km away
- **THEN** its row reads "Ridge Trail" over "Trail · 1.00 km · Ride · 1 segment", with "0.12" over "km away" trailing

### Requirement: A winter-only row says so
A trail or road row, or a segment group row, whose served trail attributes give `winter` as its only season SHALL end its line with "Winter only" behind a snowflake glyph, in the line's own colour. A row with any other season, or none, SHALL NOT. Browse SHALL offer no season filter: winter-only lines show under every sport choice that holds one of their groups.

#### Scenario: Snowmobile corridor
- **WHEN** browse lists Corridor 7, a path whose `trail` holds `seasons: [winter]`
- **THEN** its row ends "Snowmobile · ❄ Winter only"

#### Scenario: Summer trail with a snowmobile segment
- **WHEN** browse lists Beaver Creek Trail, with ride, hike and snowmobile segments and no season on the path
- **THEN** its row lists Snowmobile among its sports and doesn't say Winter only

#### Scenario: A hiker in July
- **WHEN** an athlete with Hike chosen browses a valley holding Moose Meadow, a snowshoe-only loop
- **THEN** Moose Meadow is listed, its row ending "❄ Winter only"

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
