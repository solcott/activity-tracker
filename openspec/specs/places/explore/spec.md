# places/explore Specification

## Purpose

Lets a signed-in athlete find a place to go: every trail, road, dive site, crag, summit, pass, water spot and venue around somewhere on one map and in one list, or by name.

## Requirements

### Requirement: Explore is a tab of its own
The signed-in app SHALL have an Explore tab, second after Feed, with a compass icon. It SHALL show places only, never athletes. The tab SHALL keep its kind, filters, query, map area and results while the athlete visits other tabs and comes back.

#### Scenario: Coming back to the tab
- **WHEN** an athlete with Crags chosen over Moab goes to Feed and back to Explore
- **THEN** Crags is still chosen over Moab, with the same list

### Requirement: Every kind is in reach
Where the kinds lie in a row that scrolls sideways, as on a phone, the row SHALL start with a menu naming every kind, the chosen one marked.

#### Scenario: A kind off the screen
- **WHEN** alice opens the Kinds menu on her phone and chooses Venues
- **THEN** Explore shows venues, as choosing its chip does

### Requirement: One list of every kind of place
With no name searched, Explore SHALL list and draw what the visible area holds: paths and loose segment groups (`segments/segment-browse`) and sites of every known kind the AppView serves the athlete (`sites/site-kinds`), in one list, nearest the map's centre first. Each row SHALL lead with its place's mark and say what it is, with how far away it is trailing. A new area's list SHALL open at its nearest place, unless a place is chosen.

#### Scenario: A canyon with a bit of everything
- **WHEN** the area holds the Ghost Falls trail 0.4 km away, the crag Lone Rock 0.9 km away and the dive site Blue Reservoir 1.6 km away
- **THEN** the list reads Ghost Falls, Lone Rock, Blue Reservoir, under "In this area · 3"

#### Scenario: Someone else's proposed site
- **WHEN** the area holds a proposed site the athlete didn't create and hasn't visited
- **THEN** neither the map nor the list shows it

### Requirement: Kind chips narrow the list
Explore SHALL offer one row of chips: All, Trails & roads, Dive sites, Crags, Summits (summits and passes), Water (surf and swim spots) and Venues, exactly one chosen, All at first. Where there is touch the row SHALL scroll sideways; elsewhere it SHALL wrap. The choice SHALL apply to the map, the list and name results. Under Trails & roads the Sport chip, and Surface or Snow type where the sport has one, SHALL show with the heading (`segments/segment-browse`); under any other choice they SHALL NOT, and SHALL narrow nothing.

#### Scenario: Crags only
- **WHEN** an athlete chooses Crags over an area with trails and two crags
- **THEN** only the two crags are drawn and listed, and no Sport chip shows

#### Scenario: Leaving Trails & roads
- **WHEN** an athlete with Trails & roads and Ride chosen chooses All
- **THEN** every place in the area is listed, run trails included

### Requirement: The map fills the page
Explore's map SHALL fill the page edge to edge, north-up, with its controls and results floating over it. On a phone and in a medium window the search field and the chips SHALL float at the top and the results SHALL ride in a sheet that rests low, halfway (at first) or full; starting to type a name SHALL raise it to full, and clearing the name SHALL bring it back to halfway. In an expanded window the search field, chips, heading and rows SHALL sit in a rounded panel 400dp wide floating over the map's leading side. Explore SHALL draw no page title.

#### Scenario: Pulling the list up
- **WHEN** an athlete on a phone drags the sheet to full
- **THEN** the list fills the page under the search field and lists the same places as before

#### Scenario: Typing a name on a phone
- **WHEN** an athlete on a phone types "bell"
- **THEN** the sheet rises to full, so the keyboard doesn't cover the results

#### Scenario: Desktop
- **WHEN** an athlete opens Explore in a 1200dp window
- **THEN** the map fills the page behind a floating panel holding the search field, the chips and the list

### Requirement: A phone on its side lists beside the map
In a window at least 600dp wide and under 500dp tall, too short for a sheet, the heading and rows SHALL stand down the leading side, with the search field and the chips over the map beside them.

#### Scenario: A phone on its side
- **WHEN** an athlete turns their phone on its side
- **THEN** the list stands beside the map, which keeps the screen's whole height

#### Scenario: What a turn keeps
- **WHEN** an athlete with Trails & roads, Ride and a trail's card chosen turns their phone
- **THEN** the same kind, sport and trail are still chosen, over the same middle of the map at the same zoom

### Requirement: The area is the part of the map in view
What the sheet or the panel covers SHALL NOT count as the visible area: places are listed for the part left open, "nearest" is from that part's centre, and a place or location the map moves to SHALL land in it. A full sheet SHALL count as a halfway one.

#### Scenario: Centring behind the panel
- **WHEN** an athlete on desktop taps Recenter
- **THEN** their location lands in the middle of the map beside the panel, not behind it

### Requirement: Sites show their sign on the map
Each site SHALL be drawn with its outline and, at its centre, the mark its row leads with: a dive site's violet ring (holding the line arrow at a cave or cavern), a crag's, summit's, water spot's or venue's swatch. A mark that would overlap another SHALL give way, but never the chosen one's, which SHALL be ringed in violet. An outline SHALL be muted until its site is chosen or pointed at. A tap on a mark or an outline SHALL choose its site.

#### Scenario: Zoomed out to a town
- **WHEN** the map shows 20 km across with a crag of 150 m radius
- **THEN** the crag's swatch shows where its outline is too small to see

### Requirement: A chosen place shows its card
Tapping a line or a mark, or on a touch screen a row, SHALL choose the place: it is highlighted on the map and its card shows its mark, name, what it is, up to three figures and one filled action naming what it opens ("Open trail", "Open dive site", "Open crag", "Open summit", "Open pass", "Open surf spot", "Open swim spot", "Open venue").

#### Scenario: A row on a phone
- **WHEN** an athlete on a phone taps Lone Rock's row
- **THEN** its swatch is ringed on the map and its card shows, with Open crag

### Requirement: The card takes the list's place until it closes
On a phone the card SHALL take the list's place, in the sheet or at the side, and in the sheet a pull down SHALL close it; in an expanded window it SHALL float over the map's trailing bottom corner with the list still shown and the row marked. Closing it, back (Escape on desktop and web, whatever has the keyboard), or a tap away from every place SHALL bring the list back as it was. The card SHALL stay while the map moves. With a pointer, clicking a row SHALL open the place.

#### Scenario: On a phone
- **WHEN** an athlete taps Ghost Falls' line
- **THEN** the sheet shows Ghost Falls' card with 4.2 km Length, 3 Segments and 0.4 km Away, and Open trail

#### Scenario: Panning away
- **WHEN** the athlete then pans the map to the next valley
- **THEN** the card stays

#### Scenario: Closing
- **WHEN** the athlete closes the card
- **THEN** the sheet shows the list again where it was scrolled

#### Scenario: Escape after clicking the map
- **WHEN** an athlete on the web clicks a trail's line and presses Escape
- **THEN** its card closes

### Requirement: Places are found by name together
A non-blank query SHALL list the paths, loose segment groups and sites whose names match, of the chosen kind, in one list: the best match first (the whole name, its start, a word's start, anywhere in it), then the nearest, a page at a time. The map SHALL draw them. Clearing the query SHALL return to the area.

#### Scenario: One name, two kinds
- **WHEN** an athlete searches "bell" with Bell Canyon Trail and the crag Bell Buttress near
- **THEN** both are listed under "Results"

### Requirement: A name search covers this area or everywhere
While a name is searched, Explore SHALL say whether it covers This area (at first) or Everywhere and let the athlete switch: on Android, desktop and web with a chip after the search field, on iOS with a segmented choice over the results. When This area finds nothing it SHALL offer to search Everywhere. Choosing a result out of view SHALL move the map to show it.

#### Scenario: Nothing here
- **WHEN** an athlete searches "blue hole" in This area over Hurghada
- **THEN** the list says no place matches "blue hole" in this area and offers to search everywhere

### Requirement: Explore says why it lists nothing
Zoomed out past 1 degree on either side, Explore SHALL list and draw nothing, ask the AppView for nothing, and say to zoom in. With nothing in the area it SHALL say so. When places can't be loaded it SHALL keep those shown, say why through the app's error messages and offer to try again.

#### Scenario: Zoomed out to a state
- **WHEN** an athlete zooms out until the map shows most of Utah
- **THEN** the list says to zoom in to see places

#### Scenario: Offline
- **WHEN** an athlete pans the map while offline
- **THEN** the places already drawn stay, and the list says why it couldn't load, with a way to try again

### Requirement: Explore marks amenities for what's browsed
At street zoom (`places/amenities`) Explore SHALL draw amenity marks, never listed or counted: every kind under All, dive centres and slipways under Dive sites, and every kind but those two under the rest, with the river's kinds only under All, and under Trails & roads with every sport or Paddle. A tapped amenity's card SHALL show as a chosen place's does.

#### Scenario: Parking at a crag
- **WHEN** an athlete with Crags chosen zooms to a crag's car park
- **THEN** its parking mark is drawn, and tapping it shows its card with Directions

### Requirement: Explore is native on iOS
On iOS Explore SHALL be drawn in SwiftUI over the native map in the shared page's words: the search field and kind capsules over the map, the sheet on an iPhone, the floating panel on a wide window. What it opens SHALL open on the Explore tab, and back SHALL return to Explore as it was.

#### Scenario: Opening a dive site
- **WHEN** alice taps a dive site's mark on an iPhone, then Open dive site
- **THEN** its page opens on the Explore tab, and back returns to the map with its card
