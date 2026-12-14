# sites/site-browse Specification

## Purpose

Lets a signed-in athlete discover dive sites without first logging a dive at one: browse the sites around a place on a map and in a list, and find one by name, then open its site page.

## Requirements

### Requirement: Dive sites mode in the Search tab
The Search tab SHALL offer Dive sites beside Athletes and Segments. Dive sites SHALL show the site browse screen for kind `dive`, asking `feed.searchSites` and `feed.searchSiteNames` for that kind only. The tab SHALL keep the chosen mode, and the screen's query, map area and results, while the athlete visits other tabs and comes back.

#### Scenario: Switching to dive sites
- **WHEN** an athlete on the Search tab chooses Dive sites
- **THEN** the tab shows the dive site browse screen

### Requirement: Browse shows sites on a map and in a list
On Android, iOS and desktop, the browse screen SHALL show a map the athlete can pan and zoom, north-up, and a list. With no name query, the map SHALL draw the outline (centre and radius) of every site whose centre lies in the visible area that `feed.searchSites` serves the athlete, and the list SHALL list them nearest the map's centre first, each with its name and how far away its centre is. Both SHALL follow the area as the athlete moves the map.

#### Scenario: A reef coast
- **WHEN** an athlete pans the map to a stretch of coast with three active sites
- **THEN** the map draws the three outlines and the list lists them, nearest the map's centre first

#### Scenario: Proposed site someone else made
- **WHEN** the visible area holds a proposed site the athlete didn't create and hasn't dived
- **THEN** neither the map nor the list shows it

### Requirement: Site browse opens where segment browse does
The browse screen SHALL open where segment browse opens (`segments/segment-browse`) and keep the area the athlete last looked at.

#### Scenario: Back to the last area
- **WHEN** an athlete pans site browse to Dahab, leaves it and opens it again
- **THEN** it opens over Dahab

### Requirement: Site browse needs a close enough view
When the visible area is wider than 1 degree on either side, the browse screen SHALL draw no sites, list none, and say to zoom in to see dive sites, without asking the AppView.

#### Scenario: Zoomed out to the Red Sea
- **WHEN** an athlete zooms out until the map shows the whole Red Sea
- **THEN** no outlines are drawn and the list says to zoom in to see dive sites

### Requirement: Site map and list share a selection
Tapping a site's outline on the map SHALL select it: the outline SHALL be highlighted and its row scrolled to and marked. Tapping the map away from every outline SHALL clear the selection. Tapping a row SHALL open the site's page, and back SHALL return to the browse screen as it was.

#### Scenario: Opening a site
- **WHEN** an athlete taps "SS Thistlegorm" in the list
- **THEN** its dive site page opens, and back returns to the browse screen with the same map and list

### Requirement: Sites can be found by name
The browse screen SHALL have a search box. A non-blank query SHALL list the sites whose current name matches it, best match first and then nearest the map's centre, a page at a time, and the map SHALL draw the matches. Clearing the query SHALL return to browsing the area. The query and results SHALL load as segment name search does (`ui/content-loading`).

#### Scenario: Searching a name
- **WHEN** an athlete types "thistle" with the map over the Strait of Gubal
- **THEN** the list shows "SS Thistlegorm"

### Requirement: Name search covers this area or everywhere
Where the map is shown the athlete SHALL choose whether name search covers This area or Everywhere, This area by default; when This area finds nothing the screen SHALL offer to search Everywhere.

#### Scenario: Nothing in this area
- **WHEN** an athlete searches "blue hole" in This area over Hurghada
- **THEN** the list says no dive site matches in this area and offers to search everywhere, which lists the Dahab site

### Requirement: Site browse shows why sites couldn't load
When the sites for an area or a name query can't be loaded, the browse screen SHALL keep any sites it was showing, say why through the app's error messages, and offer to try again.

#### Scenario: Offline while panning
- **WHEN** an athlete pans the map while offline
- **THEN** the outlines already drawn stay, and the list says it couldn't load dive sites, with a way to try again

### Requirement: Site browse is native on iOS
On iOS the Search tab's Dive sites mode SHALL show site browse natively under the mode choice: the search box, the This area and Everywhere choice while a name is searched in an area, the outlines on the native map, and the list, beside the map on a wide window and under it on a phone, in the shared page's words. A tap on the map SHALL select the site whose outline is nearest within a finger's width. What it opens SHALL open on the Search tab.

#### Scenario: Browsing on a phone
- **WHEN** alice chooses Dive sites on an iPhone over Ras Mohammed
- **THEN** the native map shows the sites' outlines and the list under it shows each with how far away it is, opening its page on the Search tab

### Requirement: Site browse follows the map browse pattern
On Android, iOS and desktop, site browse SHALL lay out as trail browse does (`segments/segment-browse`): the map over the list on a phone and the list in a 400-point pane beside it from an expanded width, the list headed "In this area" with the count of sites while an area is browsed or "Results" while a name is searched. Each site's row SHALL show its violet ring, its name, "Within 150 m of its centre" and, while an area is browsed, how far away its centre is trailing, the number over its unit.

#### Scenario: Three sites
- **WHEN** an athlete on a phone browses a stretch of coast with three sites
- **THEN** the list under the map is headed "In this area · 3", and SS Thistlegorm's row reads "Within 150 m of its centre" with "0.12" over "km away" trailing

### Requirement: Site browse marks and recenters as trail browse does
A selected site's outline SHALL stay violet with a translucent violet halo, never amber, and the map SHALL offer Recenter where the location may be read, as trail browse does (`segments/segment-browse`).

#### Scenario: Selecting a site on the map
- **WHEN** an athlete taps SS Thistlegorm's outline
- **THEN** it stays violet with a violet halo around it

### Requirement: A selected site pins its card
While a site is selected, the browse screen SHALL show a card for it between the heading and the rows, staying while the rows scroll: its ring and name, "Within 150 m of its centre", how far away it is (left out for a name result), and a filled Open dive site that opens it as a second tap on its row does. The card SHALL offer to clear the selection. The selected row SHALL stay in the list, marked.

#### Scenario: Selecting a site
- **WHEN** an athlete taps SS Thistlegorm's outline on the map
- **THEN** a card reads SS Thistlegorm, "Within 150 m of its centre" and 0.12 km Away, with Open dive site, and its row is marked

#### Scenario: Opening from the card
- **WHEN** the athlete taps Open dive site
- **THEN** SS Thistlegorm's page opens, and back returns to browse with it still selected

### Requirement: Site browse shows dive centres at street zoom
When the map shows a box at most 0.05 degrees a side, Dive sites browse SHALL draw the area's dive centres and slipways as amenity marks (`places/amenities`), never as rows or in the heading's count. Tapping one SHALL pin the browse card in its amenity form, as Trails & roads browse does. iOS SHALL draw it natively.

#### Scenario: Harbour at street zoom
- **WHEN** the athlete zooms dive site browse to a harbour with a dive centre and a slipway
- **THEN** both marks are drawn, and tapping the dive centre pins its row with its opening hours, website and Directions
