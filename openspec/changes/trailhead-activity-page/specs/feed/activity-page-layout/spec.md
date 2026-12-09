## ADDED Requirements

### Requirement: Logbook panel
Under its mosaic, or first when it has none, the activity page SHALL show one logbook panel holding, in order:
- a kicker line naming the sport and the start, with the visibility mark at its end;
- the title, as the page's heading;
- the author's name and the recording device;
- the club event, dive site and description lines the page has;
- the hero figures in a ruled grid;
- the story line, when it has items.

The panel SHALL use the page's own neutral colours and outline, never a place sign's colours. The author's name SHALL open their profile and SHALL NOT be drawn in the brand colour. The owner's recordings, members, combine suggestion, errors and notices SHALL follow the panel, outside it.

#### Scenario: A ride
- **WHEN** a viewer opens a public ride titled "Morning Ride", recorded on a Garmin Edge 840 by Alice yesterday at 7:12 AM
- **THEN** the panel's kicker reads "Ride · Yesterday at 7:12 AM", its title "Morning Ride", its author line "Alice · Garmin Edge 840", and its grid holds the ride's six hero figures

#### Scenario: The author
- **WHEN** the viewer taps Alice's name in the panel
- **THEN** Alice's profile opens, and her name is drawn in the page's ink, not violet

#### Scenario: Followers only
- **WHEN** an activity visible to followers is opened
- **THEN** the Followers mark sits at the end of the panel's kicker

#### Scenario: A combined activity's owner
- **WHEN** the owner opens an activity combined from two recordings
- **THEN** the recordings and Edit show right after the panel, before the likes and comments

### Requirement: The panel's story
The panel's story line SHALL name, in order, the segment PRs the activity holds ("2 PRs"), the segments it has efforts on ("4 segments"), and who it was with ("with Bob", or "with Bob and 2 others"). An item with nothing to name SHALL be left out, and with no items there SHALL be no story line. Tapping PRs or segments SHALL scroll to the segment efforts, and tapping who it was with SHALL scroll to Together with. A PR item SHALL be marked in the kudos colour, and the other items in the page's ink.

#### Scenario: A ride with PRs and a partner
- **WHEN** a ride with efforts on four segments, two of them PRs, and one partner, Bob, is opened
- **THEN** the story reads "2 PRs", "4 segments" and "with Bob"

#### Scenario: Nothing special
- **WHEN** a solo run with no segment efforts is opened
- **THEN** the panel has no story line

#### Scenario: Jumping to segments
- **WHEN** the viewer taps "4 segments" in the story
- **THEN** the page scrolls to its segment efforts

### Requirement: The bar's title follows the panel's
The activity page's bar SHALL show no title while the panel's title is on screen, and SHALL show the sport's icon and the title once it has scrolled out of view, as `ui/card-pages`' headline rule says. The title SHALL stay the bar's title for screen readers throughout.

#### Scenario: Scrolling down
- **WHEN** a viewer on a phone scrolls a ride until the panel's title leaves the screen
- **THEN** the bar shows the ride icon and "Morning Ride"

#### Scenario: Opening the page
- **WHEN** the page first shows with the panel's title on screen
- **THEN** the bar shows back and the menu, and no title

### Requirement: Section bar
Below 840dp, once the logbook panel has scrolled out of view, the page SHALL show under its bar a section bar naming the section in view and its place ("Section 2 of 9", "Power") with a Sections button. The button SHALL list the sections the page has: Overview, each card in order, each table, Segments when there are efforts, and All data. The section in view SHALL be marked. Choosing one SHALL scroll to it, opening a strip it names. The page SHALL NOT use a row of chips for this.

#### Scenario: Jumping to laps
- **WHEN** a viewer scrolls a ride past its panel, taps Sections and chooses Laps
- **THEN** the page scrolls to the laps table, and the section bar reads "Laps"

#### Scenario: Before scrolling
- **WHEN** a ride is opened on a phone
- **THEN** no section bar shows until the panel has scrolled away

## MODIFIED Requirements

### Requirement: Layout by window width
The page SHALL arrange the same content by its window's width, on every platform alike. Below 600dp: one column of the mosaic, the logbook panel, the likes and comments block, the training load card, the lead card, the strips, the tables, segment efforts, lifts and the All data row.

#### Scenario: Phone
- **WHEN** the page is shown on a 390dp-wide iPhone or a 412dp-wide Android phone
- **THEN** it is one column, the mosaic first and the logbook panel under it

#### Scenario: Narrow desktop window
- **WHEN** a desktop or web window is resized to 500dp wide
- **THEN** the page shows the same one-column layout as a phone

#### Scenario: Comments before the cards
- **WHEN** a ride with eight metric cards and 14 comments is shown on a phone
- **THEN** the comments block shows right after the logbook panel and the likes, before the training load card and the cards

### Requirement: Layout from 600dp
From 600dp to under 840dp, the page SHALL show the mosaic and the logbook panel side by side, then the rest as below 600dp with the strips two to a row.

#### Scenario: Medium window
- **WHEN** the page is shown in a 700dp-wide window
- **THEN** the mosaic and the logbook panel sit side by side, and the strips below show two to a row

### Requirement: Layout from 840dp
From 840dp, the page SHALL show a side pane with the mosaic, the logbook panel, likes, comments block, Together with, training load and the All data row, beside the lead card, the strips (two to a row once their pane is 640dp wide), tables, segment efforts and lifts, the side pane staying in view as the cards scroll.

#### Scenario: Wide desktop window
- **WHEN** the page is shown in a 1280dp-wide desktop or web window
- **THEN** the mosaic, the logbook panel and comments sit in a side pane, the cards beside them, and the side pane stays in view while the cards scroll

### Requirement: The native activity page lays out by width
On iOS, in a regular-width window at least 840pt wide, the native page SHALL put the mosaic, the logbook panel, likes, comments block, Together with, training load and the All data row in a side pane beside the lead card, strips, tables, segment efforts and lifts, each scrolling on its own, and SHALL show All data in that pane; otherwise it SHALL show one list in the shared page's compact order, with the section bar, and push All data as a page.

#### Scenario: iPad
- **WHEN** an activity with cards is opened on an iPad at full screen and the viewer opens All data
- **THEN** All data replaces the side pane's summary, with a close button, beside the cards

#### Scenario: iPhone
- **WHEN** the same activity is opened on an iPhone
- **THEN** it shows as one list, the mosaic first, and All data opens as a page of its own

### Requirement: Media mosaic
The page SHALL open with a mosaic of the activity's route and photos the viewer may see. With a route, the map SHALL take the large tile and up to two photos SHALL stack beside it; with more photos than tiles, the last tile SHALL say how many more ("+2"). With no route, the photos SHALL fill the mosaic, one photo alone filling it. With neither, there SHALL be no mosaic.

#### Scenario: Ride with four photos
- **WHEN** a ride with a route and four photos is opened on a phone
- **THEN** the map fills the mosaic's large tile, two photos stack beside it, and the second says "+2"

#### Scenario: Dive with one photo
- **WHEN** a dive with no route and one photo is opened
- **THEN** the photo fills the mosaic

#### Scenario: Nothing to show
- **WHEN** a manual walk with no route and no photos is opened
- **THEN** there is no mosaic and the logbook panel leads the page

### Requirement: All data page
All data SHALL show, under a section bar naming the section in view with a Sections button listing its sections, the all stats list, the avg/max table, every row of the laps, legs, lengths and sets tables, and, for a combined activity, which recording each chart's data came from. Its section bar SHALL show from the top, and it SHALL NOT use a row of chips. Opened from a Show all, it SHALL start at that table.

#### Scenario: Combined ride
- **WHEN** the viewer opens All data on a ride combined from a bike computer and a heart rate strap's recording
- **THEN** its Sources section names the bike computer's recording for speed and the strap's for heart rate

#### Scenario: Opened at the laps
- **WHEN** the viewer opens All data from a ride's "Show all 13 laps"
- **THEN** it starts at the laps table and its section bar reads "Laps"

### Requirement: Little data
A section with nothing to show SHALL be left out without a placeholder. With three hero figures or fewer, the logbook panel SHALL show them in one row, set larger than a full grid's; with none, the panel SHALL have no figures grid.

#### Scenario: Manual walk
- **WHEN** a manual walk with distance, time and pace and no streams is opened
- **THEN** the page shows the logbook panel with the three figures in one large row, and the likes and comments block, and no cards or tables

## REMOVED Requirements

### Requirement: Section chips
**Reason**: The chips scrolled off the edge and read as filters while acting as navigation (the 2026-12-08 critique).
**Migration**: Section bar replaces them on the page, and All data page's section bar on All data.
