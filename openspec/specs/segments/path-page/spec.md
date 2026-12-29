# path-page Specification

## Purpose

The Trail page: one trail or road with every segment on it, so an athlete who found a place in Trails & roads can see its segments and open one.

## Requirements

### Requirement: The Trail page names its path
The Trail page's sheet SHALL be headed by the path's sign (`ui/card-pages`), its kicker reading whether it is a trail or a road and the sport groups of its listed segments with a trail row's one-way wording (`segments/segment-browse`), then its name, its levels' rating shapes on the trail sign, and its official status as a status badge. The data credit SHALL end the sheet, as segment pages credit a line's source: the path's own source first, then each of its other credits in the order the path lists them, each worded as a segment's credit for that source, with no source credited twice. The bar SHALL hold back with no title. iOS SHALL draw the credits natively.

#### Scenario: OSM trail
- **WHEN** an athlete opens Ann's, an OSM dirt trail of 5.4 mi with ride, run and hike segments
- **THEN** the trail sign reads "Trail · Ride, Run, Hike" over "Ann's", with 5.40 mi Length and its Segments, and the sheet ends crediting OpenStreetMap contributors

#### Scenario: OSM trail with an agency stretch
- **WHEN** an athlete opens Beck Hollow Trail, an OSM path with one piece credited to the USDA Forest Service
- **THEN** the sheet ends crediting OpenStreetMap contributors with the ODbL, then trail data from the USDA Forest Service

#### Scenario: Two stretches from one source
- **WHEN** a path's credits name two pieces, each under its own credit, both from Draper City GIS Division under CC BY 4.0
- **THEN** the sheet credits Draper City GIS Division once, after the path's own source

#### Scenario: Downhill-only trail
- **WHEN** an athlete opens Rush, whose ride segments go one way only, downhill
- **THEN** the sign's kicker reads "Trail · Ride · Downhill only"

#### Scenario: Paved road
- **WHEN** an athlete opens Wasatch Boulevard, a road with no surface data
- **THEN** its sign is the paved sign reading "Road" over "Wasatch Boulevard", with the centre line between the name and its figures

### Requirement: The Trail page lists its segments by segment group
The Trail page SHALL list the segments on the path that the viewer may see, one row per segment group (`segments/segment-groups`), each named and described as a segment group's row is. Rows SHALL run from the longest to the shortest, then by name.

#### Scenario: Whole trail and stretches
- **WHEN** Ann's holds its whole line and two stretches, each for three sports both ways
- **THEN** the page lists three rows, "Ann's" first

#### Scenario: Combined segment
- **WHEN** an athlete's segment covers part of Ann's and part of Hogback
- **THEN** it is listed on both trails' pages

#### Scenario: One-way for one sport
- **WHEN** the Clarks trail holds, on one line, a one-way ride segment that clearly climbs and run and hike segments both ways, all named "Clarks"
- **THEN** it lists one row, "Clarks", whose details read "<length> · Run, Hike both ways · Ride uphill only"

#### Scenario: Neighbouring trails' imported segments
- **WHEN** the importer's Ann's stretches and its Bonneville Shoreline segment share only part of their length with Clarks
- **THEN** none of them is listed on the Clarks page

#### Scenario: Rows inside a section
- **WHEN** the Rush page folds three rows into its Through the Trees Trail section
- **THEN** those rows run from the longest to the shortest inside the section, and the section takes its place in the list by its longest row

### Requirement: The Trail page keeps the browse sport filter
When opened from browse with one sport group chosen, the Trail page SHALL open listing only that group's segments, with that group chosen in its sport chips (`segments/path-filters`), from which any other sport group or All MAY be chosen. When opened under Ski & snowboard with every kind of snow, it SHALL open on the first snow group the trail has.

#### Scenario: Opened with Ride
- **WHEN** an athlete with Ride chosen opens Ann's
- **THEN** the page lists Ann's ride segments only, with Ride chosen in the sport chips

#### Scenario: Showing all sports
- **WHEN** that athlete chooses All
- **THEN** the page lists Ann's segment groups for every sport

#### Scenario: Opened under Ski & snowboard
- **WHEN** an athlete with Ski & snowboard and every kind of snow chosen opens a trail with only nordic segments
- **THEN** the page opens with Nordic ski chosen

### Requirement: The Trail page draws its path and segments
Where the segment page draws a map, the Trail page SHALL draw the path's line framed whole, muted, with its listed segments' lines over it, each in its rating level's colour for the page's sport group (`segments/trail-ratings`), and the legend of the levels it draws. A segment whose conditions lead with Closed (`segments/trail-reports`) SHALL also be marked on the map with a label reading Closed, in the error colour with its icon, so it is told apart without colour.

#### Scenario: Opening Ann's
- **WHEN** an athlete opens Ann's with three segment groups
- **THEN** the map shows all of Ann's line with the three groups' lines drawn over it

#### Scenario: Rated stretches
- **WHEN** an athlete opens Ann's from browse with Ride chosen, and its two stretches are IMBA Easy and Intermediate
- **THEN** the stretches are drawn green and blue over the muted path, and the legend lists Easy and Intermediate

#### Scenario: Closed stretch
- **WHEN** an athlete opens Kingdom Loop, whose Ridge Run segment leads with Closed
- **THEN** Ridge Run's line keeps its rating colour and carries a "Closed" label on the map

### Requirement: The Trail page's map and list share a selection
As in browse: tapping a segment's line SHALL select its row, drawn highlighted and its row scrolled to and marked. On a touch screen, tapping an unselected row SHALL select it, and tapping the selected row SHALL open it as `segments/segment-groups` says. With a pointer, clicking a row SHALL open it. Tapping away from every line SHALL clear the selection. Back SHALL return to the page as it was.

#### Scenario: Tapping a row on a phone
- **WHEN** an athlete on Android taps the unselected "Lupine Hiking ↔ Potato Hill" row on Ann's
- **THEN** that stretch's line is highlighted, its row is marked, and no page opens

#### Scenario: Tapping a line
- **WHEN** an athlete taps a stretch's line on Ann's map
- **THEN** the line is highlighted and its row is scrolled into view and marked

#### Scenario: Opening a stretch
- **WHEN** the athlete taps the selected row
- **THEN** its segment page opens with the sport and direction switcher, and back returns to Ann's with the row still selected

#### Scenario: Clicking a row on desktop
- **WHEN** an athlete in the desktop app clicks a row on Ann's
- **THEN** its segment page opens

### Requirement: Hovering on the Trail page shows a segment on the map and in the list
With a pointer, while the pointer is over a row the Trail page's map SHALL draw its line highlighted, and while it is over a segment's line its row SHALL be marked. Hovering SHALL NOT scroll the list, move the map or change the selection, and SHALL end when the pointer leaves.

#### Scenario: Hovering a row
- **WHEN** an athlete in the desktop app moves the pointer over a stretch's row on Ann's
- **THEN** that stretch's line is highlighted until the pointer leaves the row

#### Scenario: Hovering a line
- **WHEN** the pointer is over a stretch's line on the map
- **THEN** its row is marked if in view, and the list doesn't scroll

### Requirement: The Trail page's map shows a selected row's line
When a row is selected from the list and its line isn't wholly in view, the Trail page's map SHALL move to show it whole. Selecting a line on the map SHALL NOT move the map.

#### Scenario: Selecting a stretch off screen
- **WHEN** an athlete zoomed in at one end of a long trail selects a stretch at the other end
- **THEN** the map moves to show that stretch's whole line, highlighted

### Requirement: The Trail page loads as content
The Trail page SHALL load, fail and retry as `ui/content-loading` says, and SHALL say when the path has no segments the athlete may see.

#### Scenario: Offline
- **WHEN** an athlete opens a trail while offline
- **THEN** the page says the server couldn't be reached and offers to try again

#### Scenario: Nothing visible
- **WHEN** every segment on a road is proposed by someone else
- **THEN** the page says there are no segments here yet

### Requirement: The Trail page is native on iOS
On iOS the Trail page SHALL be drawn natively with the system's navigation bar, the native map and a native list, in the shared page's words, and SHALL open on the tab it was opened from. Its map and list SHALL share the selection as the native browse map does: a tap selects the segment nearest within a finger's width.

#### Scenario: Opening a trail on iOS
- **WHEN** alice opens Ann's from Trails & roads on her iPhone
- **THEN** the native Trail page shows Ann's map and rows, and back returns to Trails & roads as she left it

#### Scenario: Selecting on the native map
- **WHEN** alice taps a stretch's line on the native Trail page's map
- **THEN** the stretch is highlighted and marked in the list, scrolled into view

### Requirement: The Trail page's list is a sheet over the map on a phone
On a phone, and in any narrow window that draws a map, the Trail page SHALL draw its map filling the page and its sign and list in a sheet over it, as Apple Maps does, which rests low with only the sign showing, halfway (where it opens, with the sign and the Conditions card in view), or over the whole map. With the map beside the list the sign SHALL head the list's pane.

#### Scenario: Opening a trail on a phone
- **WHEN** alice opens Ann's on her phone
- **THEN** the map fills the page and the sheet rests halfway, the sign over the Conditions card

#### Scenario: Resting low
- **WHEN** alice drags the sheet down
- **THEN** it rests with the sign alone showing over the map

### Requirement: Moving the Trail page's sheet
Dragging the Trail page sheet's grabber, or its list while it is below its top, SHALL move it to the nearest of its heights; at its top the list SHALL scroll, and a pull down from the list's top SHALL move the sheet down. The grabber SHALL offer a screen reader an action that moves the sheet to its next height.

#### Scenario: Pulling the list up over the map
- **WHEN** alice drags Ann's list up on her phone while its sheet is halfway
- **THEN** the sheet rises over the map and the list scrolls only once it is at the top

### Requirement: The Trail page's map around the sheet
The Trail page's map SHALL frame the path in the part the resting sheet leaves open, and keep its attribution above the sheet. Selecting a line on the map while the sheet rests low SHALL raise it halfway.

#### Scenario: A line tapped under a low sheet
- **WHEN** alice's sheet rests low and she taps a stretch's line on the map
- **THEN** the sheet rises halfway with the stretch's row marked and scrolled into view

### Requirement: The native iPhone Trail page runs under the bars
The native iPhone Trail page SHALL also run the map and the sheet on under the bars, the list's last rows scrolling up from under the tab bar, and shade the selected row without separators around it.

#### Scenario: Ann's on an iPhone
- **WHEN** alice opens Ann's on the native iPhone page and selects a row
- **THEN** the map and sheet run on under the bars, the list's last rows scroll up from under the tab bar, and the selected row is shaded without separators around it

### Requirement: The Trail page folds a section's rows together
When at least two of the page's segment-group rows are in one of the path's sections (`segments/segment-paths`), the Trail page SHALL list them under one collapsible section row, named after the section, with the length of its longest row and the sport groups and direction wording of its rows, as a segment group's row words them. A row is in the section that its shown segment is in.

#### Scenario: Through the Trees
- **WHEN** the Rush page lists "Rush › Through the Trees Trail" (4.16 mi), its spans to Bonneville Shoreline and Canyon Hollow, and "Rush - Through the Trees Trail" (1.07 mi), all in the Through the Trees Trail section
- **THEN** it lists one section row, "Through the Trees Trail", 4.16 mi, holding those four rows

#### Scenario: Rows in no section
- **WHEN** "Rush → Bonneville Shoreline" and an athlete's own segment on Rush are in no section
- **THEN** each is listed as a plain row among the sections, by length

### Requirement: A section with one listed row
A section with only one listed row SHALL be listed as that plain row, unless the section has a photo or a description, in which case it SHALL be listed as a section row holding that one row.

#### Scenario: One row left after the sport filter
- **WHEN** the Rush page lists only ride segments, only one Through the Trees Trail row is ridden, and that section has no media
- **THEN** Through the Trees Trail is listed as a plain row

#### Scenario: One row in a section with media
- **WHEN** the Rush page lists only one Limelight row, and the Limelight section has a description
- **THEN** Limelight is listed as a section row holding that row, so its description can show

### Requirement: Sections open expanded and can all be collapsed
Each section SHALL be shown expanded when the page loads, and tapping its section row SHALL collapse or expand it. When the page lists two or more sections, it SHALL offer one control that expands every section, or collapses every one, depending on the sections' state. A section SHALL keep its state while the page stays open, including after returning from a segment page.

#### Scenario: Collapsing all
- **WHEN** an athlete on the Rush page, with its three sections expanded, chooses collapse all
- **THEN** the page lists the three section rows and the plain rows, and the control now offers to expand all

#### Scenario: One section
- **WHEN** a trail page lists one section and plain rows
- **THEN** it offers no expand-all or collapse-all control

### Requirement: Selection reaches into collapsed sections
Selecting a segment's line on the map SHALL expand a collapsed section holding its row before the row is scrolled to and marked. With a pointer, hovering a section row SHALL highlight the lines of every row in it.

#### Scenario: Tapping a hidden row's line
- **WHEN** the Exit Stage Left section is collapsed and an athlete taps the "Rush › Exit Stage Left" line on the map
- **THEN** the section expands, and the row is scrolled into view and marked

#### Scenario: Hovering a section
- **WHEN** an athlete in the desktop app moves the pointer over the Through the Trees Trail section row
- **THEN** the map highlights the lines of its four rows until the pointer leaves

### Requirement: The native Trail page folds sections
On iOS the native Trail page SHALL show sections with the system's own disclosure controls, expanded when it loads, with the same expand-all and collapse-all control and selection behaviour as the shared page, in its words.

#### Scenario: Collapsing on iOS
- **WHEN** alice taps the disclosure of Through the Trees Trail on the native Rush page
- **THEN** its rows are hidden, and tapping the line of one of them on the map shows them again with that row marked

### Requirement: Trail rows show their board's leader
A segment-group row on the Trail page SHALL show, after its name and details, the fastest time on its shown segment's board (as `getPath` serves it, `segments/segment-leaderboards`) and the leader's handle under it, the time set heavier than the row's text and aligned to the trailing edge, so times line up down the list. A row whose segment has no leader SHALL show no column, its name and details using the full width.

#### Scenario: Ranked stretch
- **WHEN** an athlete opens Ann's, and Kate leads its "Lupine Hiking ↔ Potato Hill" segment with 4:31
- **THEN** that row ends with 4:31 and Kate's handle under it

#### Scenario: Lift
- **WHEN** a resort's Trail page lists a lift
- **THEN** the lift's row has no time column

#### Scenario: No one on the board
- **WHEN** a row's segment is active but no effort the viewer may see is on its board
- **THEN** the row has no time column

### Requirement: Trail rows show the viewer's own place
When the viewer is on a row's board, the row SHALL add a line under its details with their time and place, worded as the Segment page's Leaderboard card words them. A viewer not on the board SHALL see no such line.

#### Scenario: Viewer on the board
- **WHEN** a viewer ranked 12th with 14:02 opens Ann's
- **THEN** the "Ann's" row reads "You: 14:02 · #12" under its details

#### Scenario: Viewer leads
- **WHEN** the viewer holds the fastest time on a row's board
- **THEN** the row shows their time and handle in its column and "You: <time> · #1" under its details

### Requirement: Trail rows share one anatomy
A Trail page row SHALL be laid out alike on every platform: the rating swatch on the name's first line, a wrapped name and the lines under it starting under the name's text, then the time column. On iOS a disclosure chevron SHALL follow the column; Android, desktop and web SHALL show none. A row's column SHALL keep its width at large text sizes, the name and details wrapping beside it.

#### Scenario: Long name
- **WHEN** a rated row's name wraps onto two lines on a phone
- **THEN** its swatch sits beside the first line and the second line, the details and the viewer's line start under the name's first letter

#### Scenario: Large text
- **WHEN** the athlete's text size is at its largest
- **THEN** each row's time and handle stay whole at the trailing edge and its name wraps beside them

### Requirement: The Trail page shows its conditions
The Trail page SHALL show a Conditions card at the head of its list when any listed segment has current conditions or riders' photos; its official photo (`segments/path-media`) alone SHALL NOT bring one. It SHALL say how many of its segments have reports in the last 14 days, list each such segment with its summary, riders and age, Closed ones first, each opening that segment, and show a strip of the trail's newest photos with the total. iOS SHALL draw it natively.

#### Scenario: Kingdom Loop
- **WHEN** a viewer opens Kingdom Loop, where 3 of its 8 segments have current reports and Ridge Run's leads with Closed
- **THEN** the card reads "Reports on 3 of 8 segments, last 14 days" and lists Ridge Run first with Closed

#### Scenario: Quiet trail
- **WHEN** no segment of a trail has reports or photos
- **THEN** the Trail page shows no Conditions card

#### Scenario: Segment row marks Closed
- **WHEN** Ridge Run leads with Closed
- **THEN** its row in the segment list reads "Closed · 1 day ago" under its name

#### Scenario: Only an official photo
- **WHEN** a trail has an official photo, and none of its segments has a report, a photo or a status
- **THEN** the Trail page shows the photo with its description and no Conditions card

### Requirement: The Trail page shows its official status
When a trail or any of its listed segments has an official status or a steward's status, the Trail page SHALL show its Conditions card with the trail's official status first, and SHALL list officially closed segments before the others in it. A segment row SHALL read "Closed by <who sets it>" under its name when it is officially closed, or "Closed per <club>" when a steward closed it. iOS SHALL draw it natively.

#### Scenario: Trail closed
- **WHEN** a viewer opens Oak Vista Trail, officially closed by Draper City
- **THEN** its Conditions card leads with "Closed by Draper City"

#### Scenario: One segment closed
- **WHEN** one of a trail's six segments is officially closed and the others are open
- **THEN** that segment is listed first in the card, and its row reads "Closed by Draper City"

### Requirement: The Trail page shows its official photo
When a trail has a photo, the Trail page SHALL show it after the conditions card and the trail's summary line, credited directly under it with its attribution and licence, and SHALL open the trail's photos with it first when tapped. A photo that fails to load SHALL leave only its credit. iOS SHALL draw it natively.

#### Scenario: Draper trail
- **WHEN** a viewer opens Oak Vista Trail, which has a photo and a description from Draper City
- **THEN** the page shows its conditions, its summary line, then the photo credited "Photo and text: Draper City GIS Division · CC BY 4.0"

#### Scenario: Photo fails to load
- **WHEN** the photo can't be loaded
- **THEN** no empty box shows, and its credit line stays

### Requirement: The Trail page shows its official description
When a trail has a description, the Trail page SHALL show it after the photo, folded to 4 lines with a control to read all of it, credited after it unless the photo's credit already names its source. With neither a photo nor a description, the page SHALL lay out as before. iOS SHALL draw it natively.

#### Scenario: Long description
- **WHEN** a trail's description runs past 4 lines
- **THEN** it shows folded with a "More" control, and "Less" folds it again

#### Scenario: Short description
- **WHEN** a trail's description fits in 4 lines
- **THEN** it is shown whole, with no control

#### Scenario: Plain OSM trail
- **WHEN** a trail has neither a description nor a photo
- **THEN** the Trail page lays out as before

### Requirement: An expanded section shows its media
When a section has a photo or a description, the Trail page SHALL show them while the section is expanded, between its section row and its first row, at its rows' indent: the photo as a small square beside the description, which is folded to 3 lines with a control to read all of it, then their credit, worded as the trail's own media's is. A collapsed section SHALL show neither. iOS SHALL draw them natively inside the section's disclosure content.

#### Scenario: Limelight on Rush
- **WHEN** a viewer opens Rush Trail and its Limelight section is expanded
- **THEN** Draper's Limelight photo, "Photo and text: Draper City GIS Division · CC BY 4.0" and the folded description show above the Limelight rows

#### Scenario: Collapsed
- **WHEN** the viewer collapses Limelight
- **THEN** its media are hidden with its rows

#### Scenario: Section without media
- **WHEN** the Through the Trees Trail section has no media
- **THEN** it lays out as before

### Requirement: A section's photo
Tapping a section's photo SHALL open the photo viewer with it first. A photo that fails to load SHALL leave only its credit.

#### Scenario: Opening Limelight's photo
- **WHEN** a viewer taps the Limelight section's photo on Rush Trail
- **THEN** the photo viewer opens with that photo first

### Requirement: The Trail page names its steward
A stewarded trail SHALL show "Looked after by <club>" under its name with the club's avatar and domain badge, opening the club; its notice under the status in the Conditions card; and its next work day as a strip with Help out.

#### Scenario: Stewarded trail
- **WHEN** a viewer opens Corner Canyon Trail, closed by Draper Trail Alliance until May 3 with a work day on Apr 26
- **THEN** the page shows the steward line, its Conditions card leads with "Closed until May 3 · Per Draper Trail Alliance" and the notice, and the card has a work day strip with Help out

### Requirement: The Trail page's sign shows its figures
The Trail page's sign SHALL show Stat Blocks of the path's length in the athlete's units and its listed segments, and, when any of them is closed, how many are Closed.

#### Scenario: One segment closed
- **WHEN** one of a trail's six segments is officially closed
- **THEN** the sign's figures read its length, 6 Segments and 1 Closed

#### Scenario: Nothing closed
- **WHEN** no segment of a trail is closed
- **THEN** the sign shows no Closed figure

### Requirement: A snowshoe route's sign says so
When a path's trail attributes mark a snowshoe route, the Trail page's sign SHALL end its kicker, after the sport groups and any one-way wording, with "Snowshoe route". iOS SHALL draw the same natively.

#### Scenario: Snowshoe route
- **WHEN** an athlete opens Moose Meadow, a trail with hike segments whose `trail` holds `snowshoe: true` and `seasons: [winter]`
- **THEN** the trail sign's kicker reads "Trail · Hike · Snowshoe route", and the folded Trail details line includes "Winter only"

#### Scenario: Native snowshoe route
- **WHEN** alice opens Moose Meadow on her iPhone
- **THEN** the native Trail page's sign reads the same kicker

### Requirement: The Trail page lists what's along the way
When a path has amenities along it (`places/amenities`), the Trail page SHALL show an "Along the way" card with their count after the Conditions card and the official photo and description, before Trail details: its first five rows in order along the path, then "Show all" with the count, which shows the rest. A path with none SHALL have no card. iOS SHALL draw it natively.

#### Scenario: Trail with eight amenities
- **WHEN** a viewer opens a trail with a trailhead, two water points, a viewpoint, a hut, toilets and two car parks along it
- **THEN** after its description the sheet shows "Along the way · 8" with the first five rows in order from the start and "Show all 8"

#### Scenario: Show all
- **WHEN** the viewer taps "Show all 8"
- **THEN** the card lists all eight rows and offers no further control

#### Scenario: Nothing along the trail
- **WHEN** a viewer opens a trail with no amenities along it
- **THEN** the sheet has no Along the way card and lays out as before

#### Scenario: Amenities still loading or failed
- **WHEN** the trail's amenities haven't loaded yet, or couldn't be loaded
- **THEN** the page shows everything else as before, with no card and no error for the card

### Requirement: The Trail page's map shows its amenities
The Trail page's map SHALL draw the path's amenities as amenity marks (`places/amenities`), and the map and the Along the way card SHALL share one selection with the page's segment rows: selecting an amenity clears a selected segment row, and selecting a segment row closes a selected amenity. Selecting a row in a folded part of the card SHALL first show all rows.

#### Scenario: Selecting a mark
- **WHEN** a viewer zoomed in on the trail's map taps a water mark that is the seventh row
- **THEN** the card shows all its rows, scrolls the seventh into view and opens it

#### Scenario: Selecting a segment after an amenity
- **WHEN** an amenity row is open and the viewer selects a segment row
- **THEN** the amenity row closes and the segment's line is selected as before

### Requirement: A section takes the water sign with current lines
The Trail page of a `river` path SHALL be headed by the water sign (`ui/card-pages`) with long current lines across its board in place of swell arcs, its kicker reading "Whitewater · Paddle", its name, and its official status as a status badge. In place lists a section's mark SHALL be the water sign's swatch holding the river glyph. iOS SHALL draw it natively.

#### Scenario: Westwater Canyon
- **WHEN** a viewer opens Westwater Canyon, a `river` path
- **THEN** its sheet is headed by the water sign with current lines, kicker "Whitewater · Paddle"

### Requirement: A section's sign holds its class
The water sign's tile on a section SHALL hold its class in Roman numerals over its hardest rapid's in parentheses ("III" over "(IV)"), its class alone when it has no hardest rapid, and the river glyph alone, unread, when it has no class. The tile SHALL read as one phrase: "Class III, hardest rapid IV". Neither SHALL take a trail rating's colours.

#### Scenario: Harder rapid
- **WHEN** a viewer opens a section of class 3 with a hardest rapid of 4
- **THEN** the tile reads "III" over "(IV)", announced as "Class III, hardest rapid IV"

#### Scenario: No class
- **WHEN** a section has no class
- **THEN** the tile holds the river glyph alone

### Requirement: A section's sign shows its figures
A section's sign SHALL show Stat Blocks of its length, its gradient and its rapids, in place of its segments: the gradient as its descent less its climb over its length from its profile, in feet per mile or metres per kilometre, left out without a profile; the rapids as how many lie along it, left out at none.

#### Scenario: Westwater Canyon
- **WHEN** an athlete using US units opens Westwater Canyon, 17.1 mi long, falling 154 ft, with 11 rapids
- **THEN** the sign reads 17.1 mi Length, 9 ft/mi Gradient and 11 Rapids

#### Scenario: No profile, no rapids
- **WHEN** a section has no terrain profile and no rapids along it
- **THEN** the sign shows its Length alone

### Requirement: A section's flow leads its Conditions card
A section with a gauge SHALL show its Conditions card, leading with its flow after any official status: the verdict word when it has one (Low, Runnable or High), the flow in cfs (US) or m³/s (metric), its trend (Rising, Falling or Steady), and a line naming the USGS gauge and how long ago it read, which opens the gauge's USGS page. Words and marks SHALL take no red, amber, green or violet. iOS SHALL draw it natively.

#### Scenario: Runnable and rising
- **WHEN** a viewer opens Westwater Canyon, reading 4,860 cfs 25 minutes ago, rising, in its range of 1,500 to 12,000 cfs
- **THEN** its Conditions card leads with "Runnable", "4,860 cfs" and "Rising", then "USGS gauge · Colorado River near CO-UT state line · 25 min ago"

#### Scenario: Closed section
- **WHEN** the section is also officially closed
- **THEN** the card leads with its official status, then its flow

### Requirement: A section's flow shows where it sits in its range
When a section has a runnable range and a verdict, its flow SHALL show a bar of the range: a neutral track, the runnable range in a deeper neutral, the reading as an ink marker, and under it "Low", the range and "High".

#### Scenario: Low flow
- **WHEN** a section reads 1,120 cfs with a range of 1,500 to 12,000 cfs
- **THEN** the marker sits left of the range, and under the bar reads "Low", "1,500 – 12,000 cfs" and "High"

### Requirement: A section's flow says when it can't judge
A section's flow SHALL show its figure and trend without a word or bar when it has no range; its figure muted with "Last reading <age> ago" and no word, trend or bar when its reading is stale; and, for a section with no gauge, the line "No flow gauge for this section.". A gauge not read yet SHALL show the gauge's line alone.

#### Scenario: Stale reading
- **WHEN** a section's latest reading is 7 hours old
- **THEN** its flow reads the figure muted and "Last reading 7 hours ago · USGS gauge · <name>"

#### Scenario: No gauge
- **WHEN** a viewer opens a section the mapping file links to no gauge
- **THEN** its Conditions card reads "No flow gauge for this section."

### Requirement: A section lists its rapids
When a section has rapids along it (`places/amenities`), the Trail page SHALL show a "Rapids" card with their count after the Conditions card and the official photo and description, before Along the way: its first five rows in order down the river, then "Show all" with the count. Rapids SHALL not be listed in Along the way. iOS SHALL draw it natively.

#### Scenario: Eleven rapids
- **WHEN** a viewer opens Westwater Canyon, with eleven rapids and a put-in, a take-out and a portage along it
- **THEN** the sheet shows "Rapids · 11" with five rows and "Show all 11", then "Along the way · 3" with the put-in, the portage and the take-out

### Requirement: The Trail page's map shows a section's way and rapids
On a section, the Trail page's map SHALL draw small chevrons along its line pointing downstream from about zoom 12, and its rapids as amenity marks holding their class numeral (`places/amenities`), sharing the page's selection with the Rapids card as amenities do with Along the way.

#### Scenario: Selecting a rapid on the map
- **WHEN** a viewer zoomed in on Westwater Canyon taps the "IV" mark of Skull, the eighth rapid
- **THEN** the Rapids card shows all its rows, scrolls Skull into view and opens it
