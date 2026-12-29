# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Logbook panel`
- TO: `### Requirement: Activity header`

- FROM: `### Requirement: The panel's story`
- TO: `### Requirement: The header's story`

- FROM: `### Requirement: The bar's title follows the panel's`
- TO: `### Requirement: The bar's title follows the header's`

## MODIFIED Requirements

### Requirement: Layout by window width
The page SHALL arrange the same content by its window's width, on every platform alike. Below 600dp: one column of the header, the likes and comments block, the training load card, the lead card, the strips, the tables, segment efforts, lifts and the All data row.

#### Scenario: Phone
- **WHEN** the page is shown on a 390dp-wide iPhone or a 412dp-wide Android phone
- **THEN** it is one column, opening with the header

#### Scenario: Narrow desktop window
- **WHEN** a desktop or web window is resized to 500dp wide
- **THEN** the page shows the same one-column layout as a phone

#### Scenario: Comments before the cards
- **WHEN** a ride with eight metric cards and 14 comments is shown on a phone
- **THEN** the comments block shows right after the header and the likes, before the training load card and the cards

### Requirement: Layout from 600dp
From 600dp to under 840dp, the header SHALL show its words and figures beside its picture, then the rest as below 600dp with the strips two to a row.

#### Scenario: Medium window
- **WHEN** the page is shown in a 700dp-wide window
- **THEN** the header's figures and its mosaic sit side by side, and the strips below show two to a row

### Requirement: Layout from 840dp
From 840dp, the header SHALL span the page's width, its words and figures beside its picture. Under it, the lead card, the strips (two to a row once their area is 640dp wide), tables, segment efforts and lifts SHALL stand beside a trailing column with likes, the comments block, Together with, training load and the All data row. The header SHALL scroll away with the page, and the column SHALL then stay in view while the cards scroll.

#### Scenario: Wide desktop window
- **WHEN** the page is shown in a 1280dp-wide desktop or web window
- **THEN** the header spans both columns, the charts sit under it on the leading side, and likes, comments and training load beside them on the trailing side

#### Scenario: Scrolling the charts
- **WHEN** the viewer scrolls past the header in that window
- **THEN** the header leaves with the page and the trailing column stays in view

### Requirement: Native card surfaces
Under the header, the page's cards SHALL sit on the page itself with no container, on every platform, as `ui/card-pages` says.

#### Scenario: iOS
- **WHEN** the page is shown on iOS
- **THEN** its cards sit on the page's own background with no raised section behind them

#### Scenario: Android
- **WHEN** the page is shown on Android
- **THEN** no card has an outline or a fill of its own

### Requirement: Media mosaic
The header SHALL hold a mosaic of the activity's route and photos the viewer may see. With a route, the map SHALL take the large tile and up to two photos SHALL stack beside it, the last saying how many more there are ("+2"). With no route, photos SHALL be laid out with the effort picture as `feed/feed-cards` says. With neither, the effort picture SHALL fill it; with nothing to picture, there SHALL be no mosaic.

#### Scenario: Ride with four photos
- **WHEN** a ride with a route and four photos is opened on a phone
- **THEN** the map fills the mosaic's large tile, two photos stack beside it, and the second says "+2"

#### Scenario: Dive with one photo
- **WHEN** a dive with no route, no depth profile and one photo is opened
- **THEN** the photo fills the mosaic

#### Scenario: Dive with a depth profile
- **WHEN** a dive with no route and no photos is opened from its card, which shows its depth
- **THEN** the page opens with the same depth picture, larger

#### Scenario: Nothing to show
- **WHEN** a manual walk with no route and no photos is opened
- **THEN** the header has no mosaic and opens with the title

### Requirement: Little data
A section with nothing to show SHALL be left out without a placeholder. With three hero figures or fewer, the header SHALL show them in one row, set larger than a full grid's; with none, the header SHALL have no figures.

#### Scenario: Manual walk
- **WHEN** a manual walk with distance, time and pace and no streams is opened
- **THEN** the page shows the header with the three figures in one large row, and the likes and comments block, and no cards or tables

### Requirement: Activity header
The activity page SHALL open with one header on the app's dusk violet, as wide as the page's content area and meeting the bar above it, holding, in order:
- the title, as the page's heading, after the sport's icon (on the web, in the page's heading instead, `ui/web-shell`);
- the author's name, the start, the recording device and the visibility mark;
- the club event, dive site and description lines the page has;
- the hero figures, with no rules between them;
- the story line, when it has items.

The header SHALL never use a place sign's colours. The author's name SHALL open their profile and SHALL NOT be drawn in the brand colour. The owner's recordings, members, combine suggestion, errors and notices SHALL follow the header, outside it.

#### Scenario: A ride
- **WHEN** a viewer opens a public ride titled "Morning Ride", recorded on a Garmin Edge 840 by Alice yesterday at 7:12 AM
- **THEN** the header's title reads "Morning Ride" after the ride icon, its author line names Alice, "Yesterday at 7:12 AM" and "Garmin Edge 840", and it holds the ride's six hero figures

#### Scenario: The author
- **WHEN** the viewer taps Alice's name in the header
- **THEN** Alice's profile opens, and her name is drawn in the header's white, not the brand colour

#### Scenario: Followers only
- **WHEN** an activity visible to followers is opened
- **THEN** the Followers mark shows with the author line

#### Scenario: A combined activity's owner
- **WHEN** the owner opens an activity combined from two recordings
- **THEN** the recordings and Edit show right after the header, before the likes and comments

### Requirement: The header's story
The header's story line SHALL name, in order, its PRs over distances ("5 km PR in 21:40" for one, "10 km, 5 km and 1 mile PRs" for more, longest first, `feed/activity-highlights`), a new hardest send ("New hardest send"), the segment PRs it holds ("2 segment PRs", `segments/personal-marks`), its top 3 leaderboard places ("2nd on Rattler" for one, "2 top 3 places" for more), its first visits to summits and passes ("First time on Mount Olympus" for one, "First time on 2 summits and passes" for more), the segments it has efforts on ("4 segments"), who it was with ("with Bob", or "with Bob and 2 others"), and each goal it met ("Weekly distance goal met", `goals/goal-met-marks`) with a flag icon. An item with nothing to name SHALL be left out, and with no items there SHALL be no story line. Records SHALL have a trophy icon and first visits a summit icon. Tapping segment PRs, places or segments SHALL scroll to the segment efforts, tapping a new hardest send to the Routes card, tapping first visits to the Summits and passes card, and tapping who it was with SHALL scroll to Together with; a distance PR and a met goal SHALL NOT be tappable. A place's medal SHALL be amber, and every other item, PRs and met goals included, in the header's white.

#### Scenario: A ride with PRs and a partner
- **WHEN** a ride with efforts on four segments, two of them PRs, and one partner, Bob, is opened
- **THEN** the story reads "2 segment PRs", "4 segments" and "with Bob"

#### Scenario: Nothing special
- **WHEN** a solo run with no segment efforts is opened
- **THEN** the header has no story line

#### Scenario: Jumping to segments
- **WHEN** the viewer taps "4 segments" in the story
- **THEN** the page scrolls to its segment efforts

#### Scenario: A run that met a goal
- **WHEN** a viewer opens a run with one PR that met its athlete's weekly distance goal
- **THEN** the story reads "1 segment PR" with a trophy, then a flag and "Weekly distance goal met" in white

#### Scenario: A podium place
- **WHEN** a ride's effort on Rattler is a PR and 2nd on the leaderboard the viewer sees
- **THEN** the story reads "1 segment PR" with a trophy in white, "2nd on Rattler" with an amber medal, then its segments

#### Scenario: Only first times
- **WHEN** a ride's seven efforts are all first times
- **THEN** the story reads "7 segments" and names no PRs

#### Scenario: A run with distance PRs
- **WHEN** a run with PRs over 10 km, 5 km and 1 mile and on two segments is opened
- **THEN** the story starts "10 km, 5 km and 1 mile PRs", then "2 segment PRs", each with a trophy in white

#### Scenario: A first summit
- **WHEN** a hike that is a first visit to Mount Olympus is opened
- **THEN** the story reads "First time on Mount Olympus" with a summit icon, and tapping it scrolls to the Summits and passes card

#### Scenario: A hardest send
- **WHEN** a climb with a new hardest send is opened
- **THEN** the story reads "New hardest send" with a trophy, and tapping it scrolls to the Routes card

### Requirement: The bar's title follows the header's
The activity page's bar SHALL show no title while the header's title is on screen, and SHALL show the sport's icon and the title once it has scrolled out of view, as `ui/card-pages`' headline rule says. The title SHALL stay the bar's title for screen readers throughout. In the web shell the header is the page's sky (`ui/web-shell`), so the page names itself once.

#### Scenario: On the web
- **WHEN** alice opens "Afternoon Strength" in the web app
- **THEN** the sky reads "Afternoon Strength" beside the strength icon, with its author line and figures under it, and no other title on the page

#### Scenario: Scrolling down
- **WHEN** a viewer on a phone scrolls a ride until the header's title leaves the screen
- **THEN** the bar shows the ride icon and "Morning Ride"

#### Scenario: Opening the page
- **WHEN** the page first shows with the header's title on screen
- **THEN** the bar shows back and the menu, and no title

## ADDED Requirements

### Requirement: Where the header's picture sits
Below 600dp, a route or photos SHALL lead the header, edge to edge above the title, and an effort picture SHALL follow the figures. From 600dp, the picture SHALL stand beside the words with the header's colour all around it: a mosaic in one frame with rounded corners, an effort picture with none. From 840dp it SHALL stand over the trailing column, its edges on that column's. The frame SHALL be as tall as the words, from 270dp to 360dp.

#### Scenario: Ride on a phone
- **WHEN** a ride with a route and photos is opened on a phone
- **THEN** its mosaic runs edge to edge above its title

#### Scenario: Strength on a phone
- **WHEN** a strength workout with sets and no photos is opened on a phone
- **THEN** its title and figures come first, and its sets picture follows them, still on violet

### Requirement: The header reads in light and dark
The header SHALL use the same dusk ground, white text and light violet marks in light and dark, and its text SHALL meet a contrast of 4.5:1. A map in it SHALL follow the app's light or dark basemap, with the route in that basemap's colour.

#### Scenario: Light mode
- **WHEN** a ride with a route is opened in light mode
- **THEN** the header is dusk violet with white text, and its map is the light basemap with the brand violet route

### Requirement: Only the activity page has the violet header
No other page SHALL open on the activity header's violet: a feed item, a place, a gear item and a goal open on the page's own ground, or on the sign or sky they already have.

#### Scenario: The same activity in the feed
- **WHEN** a ride is listed in the feed
- **THEN** its figures sit on the page's ground, not on violet

### Requirement: A chart stands on a panel
On the activity page, a chart SHALL be drawn on a soft grey panel with rounded corners, a step darker than the page in light and a step lighter in dark, its axis labels inside it. Its title and figures SHALL stay on the page above it. A closed strip's small line, zone bars, tables and the header's picture SHALL have no panel.

#### Scenario: Power in light
- **WHEN** a ride's Power chart is open in the light theme
- **THEN** "Power" and its average sit on the page, and the line and its axes on a grey panel under them

#### Scenario: Closed strip
- **WHEN** the Elevation strip is closed
- **THEN** its small line sits on the page with no panel

### Requirement: An upright photo in the frame keeps its shape
In the frame, a photo taller than it is wide that is the only one SHALL show whole, at its own shape:
- beside a map or an effort picture, which takes the rest of the frame and never less than two fifths of it;
- alone, at the frame's trailing edge, with nothing drawn in the space beside it.

#### Scenario: Map and one portrait photo
- **WHEN** a ride with a route and one 3:4 photo is opened in a 1280dp-wide window
- **THEN** the photo shows whole at the frame's trailing end and the map fills the rest of the frame

#### Scenario: One portrait photo and no map
- **WHEN** a dive with one 3:4 photo and nothing else to picture is opened in that window
- **THEN** the photo shows whole at the header's trailing edge, with the header's violet beside it
