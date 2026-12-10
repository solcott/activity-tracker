## ADDED Requirements

### Requirement: A place page is a sheet over its map
A segment's, a trail's or road's, and a dive site's page SHALL show its map filling the page, with the page's parts in a sheet over it that rests low, halfway or over the whole map. From an expanded width the parts SHALL sit in a pane beside the map instead.

#### Scenario: Opening a segment on a phone
- **WHEN** a viewer opens Ridge Trail on a phone
- **THEN** the map fills the page and the sheet rests halfway over it

### Requirement: The sign heads the sheet
The sheet's head SHALL be the place's sign: a solid panel, edge to edge, holding a muted kicker line, the place's mark when it has one, its name, its status as a status badge, and up to four Stat Blocks of its figures. Beneath the sign the sheet SHALL turn to the page's own surface. The sign SHALL stay at the sheet's head at every height.

#### Scenario: Ridge Trail's sign
- **WHEN** a viewer opens Ridge Trail, an active Intermediate ride segment
- **THEN** the sheet is headed by a sign reading "Ride · Intermediate" over "Ridge Trail", with an Open badge and its Distance, Climb and Grade figures

#### Scenario: Sheet raised
- **WHEN** the viewer drags the sheet up over the whole map
- **THEN** the sign stays at the sheet's head and the parts under it scroll beneath it

### Requirement: Unpaved places take the trail sign
A segment, trail or road that browse's surface filter classes as unpaved or mixed (`segments/segment-browse`) SHALL take the trail sign: park brown with cream lettering, a routed inset border, and its trail rating shape on a cream tile. So SHALL a segment or trail whose surface is unknown.

#### Scenario: Dirt segment
- **WHEN** a viewer opens a segment whose known surface is 80% dirt and 20% gravel
- **THEN** its sign is the trail sign, its rating shape on a cream tile

#### Scenario: Mixed trail
- **WHEN** a viewer opens a trail whose known surface is 70% paved and 30% gravel, which browse classes as mixed
- **THEN** its sign is the trail sign

#### Scenario: Trail with no surface data
- **WHEN** a viewer opens a trail whose source gave no surface
- **THEN** its sign is the trail sign

### Requirement: Paved places take the paved sign
A segment, trail or road that browse's surface filter classes as paved, and a road whose surface is unknown, SHALL take the paved sign: asphalt with white edge lines and a dashed yellow centre line, with no rating tile.

#### Scenario: Paved trail
- **WHEN** a viewer opens Jordan River Parkway, a trail whose known surface is 95% paved
- **THEN** its sign is the paved sign

#### Scenario: Road with no surface data
- **WHEN** a viewer opens a road whose source gave no surface
- **THEN** its sign is the paved sign

### Requirement: Dive sites take the dive sign
A dive site SHALL take the dive sign: navy, led by a large red-and-white diver-down flag.

#### Scenario: Blue Hole
- **WHEN** a viewer opens Blue Hole
- **THEN** its sign is navy, led by the diver-down flag

### Requirement: Signs look the same in dark mode
A sign's colours SHALL be the same in light and dark schemes, the paved and dive signs keeping a hairline edge so they stand apart from a dark page.

#### Scenario: Paved sign at night
- **WHEN** a viewer in the dark scheme opens a road
- **THEN** its sign is the same asphalt, edged by a hairline against the page

### Requirement: The paved sign's centre line runs between the name and the figures
On the paved sign the dashed yellow centre line SHALL run across the sign's full width as its own row between the name and the figures, so a name of any length or text size pushes the line down instead of running into it.

#### Scenario: Long name
- **WHEN** a viewer opens "Jordan River Parkway: Legacy Nature Preserve to Center St" on a phone, where its name wraps to three lines
- **THEN** the centre line runs under the third line of the name, above the figures, crossing no text

### Requirement: Sign colours keep their meanings
The trail sign's brown and cream, the paved sign's asphalt, white and yellow, and the dive sign's navy, red and white SHALL appear only on place signs and their marks. The trail rating colours SHALL appear on a sign only in the rating shape, where they mean difficulty. No sign colour SHALL mark an action, a selection or a like.

#### Scenario: Rated trail sign
- **WHEN** a viewer opens an Intermediate segment
- **THEN** blue appears on its sign only in the rating shape on the cream tile

### Requirement: A page's title moves to the bar only once its headline is gone
A page whose content shows its own name (a sign or a headline) SHALL leave its bar without a title while that name is on screen, and SHALL show the name in the bar once it has scrolled out of view, so the page never shows its name twice at once. A page whose name stays on screen (a place sign at a sheet's head) SHALL leave its bar untitled. Screen readers SHALL still read the page's name as its title.

#### Scenario: Scrolling a profile
- **WHEN** a viewer scrolls a page with a headline until the headline leaves the screen
- **THEN** the bar takes the page's name, and gives it up again when the headline scrolls back

#### Scenario: Place page
- **WHEN** a viewer opens a dive site
- **THEN** the bar holds only back and the page's actions, and the name shows once, on the sign
