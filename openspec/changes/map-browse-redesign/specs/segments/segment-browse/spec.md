## MODIFIED Requirements

### Requirement: Browse can be limited to one sport group
The browse screen SHALL offer a Sport menu chip: All, Ride, Run, Hike, Ski & snowboard or Paddle. Ski & snowboard SHALL browse the `alpine`, `ski` and `nordic` groups together, and a Snow menu chip beside it SHALL narrow them to Resort (`alpine`), Backcountry (`ski`), Nordic (`nordic`) or All snow; leaving Ski & snowboard SHALL forget it. The choice SHALL apply to the map, the list and name results, showing only paths and segment groups with a segment of a chosen group, and SHALL be kept while the screen is kept.

#### Scenario: Only runs
- **WHEN** an athlete chooses Run from the Sport chip over a park with ride-only and run trails
- **THEN** only the run trails are drawn and listed

#### Scenario: One group, both directions
- **WHEN** an athlete chooses Ride and Ann's has ride segments in 3 segment groups
- **THEN** the list has one "Ann's" row reading Ride · 3 segments

#### Scenario: Every kind of snow
- **WHEN** an athlete chooses Ski & snowboard over a resort beside nordic loops
- **THEN** the resort's runs and the nordic loops are listed, and a Snow chip offering Resort, Backcountry and Nordic shows beside the Sport chip

#### Scenario: Nordic only
- **WHEN** that athlete then chooses Nordic from the Snow chip
- **THEN** only the nordic loops are listed, and the Snow chip reads "Nordic"

### Requirement: Browse can be limited to a surface
Under All, Ride, Run and Hike the browse screen SHALL offer a Surface menu chip: Any surface, Paved, Mixed or Unpaved. A row SHALL be paved when at least 80% of its length of known surface is paved, unpaved when at most 20% is, and mixed otherwise, a path judged by its own surfaces, else its segments', and a segment group by its members'. A row of unknown surface SHALL show only under Any surface. Choosing a surface SHALL hide rows and lines without loading again. Ski & snowboard and Paddle SHALL offer no Surface chip and SHALL clear it.

#### Scenario: Paved only
- **WHEN** an athlete chooses Paved over an area with a paved road and dirt trails
- **THEN** only the road is drawn and listed

#### Scenario: Mixed
- **WHEN** a trail is half paved and half dirt
- **THEN** it is listed under Mixed and not under Paved or Unpaved

#### Scenario: Snow has no surface
- **WHEN** an athlete with Paved chosen chooses Ski & snowboard
- **THEN** the Surface chip is replaced by the Snow chip and no surface narrows the list

## ADDED Requirements

### Requirement: The map sits over the list
On Android, iOS and desktop, the browse screen SHALL show the map over the list on a phone, edge to edge and about two fifths of the window's height, and the list in a 400-point pane beside the map from an expanded width. The map SHALL carry no rating legend; each row's swatch shows its level.

#### Scenario: On a phone
- **WHEN** an athlete opens Trails & roads on a phone
- **THEN** the map fills the width under the search field, about two fifths of the screen tall, with the list under it and no legend over the map

#### Scenario: On a tablet
- **WHEN** an athlete opens Trails & roads in an expanded window
- **THEN** the search field, the heading and the rows sit in a 400-point pane beside the map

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
The list SHALL start with a heading, "In this area" with the count of rows shown while an area is browsed, or "Results" while a name is searched, with the filter chips on the heading's line, wrapping under it when they don't fit. The count SHALL follow the filters.

#### Scenario: An area with twelve rows
- **WHEN** an athlete on a phone browses an area with twelve trails and roads
- **THEN** the list under the map is headed "In this area · 12", with the Sport and Surface chips on that line

#### Scenario: Narrowed
- **WHEN** the athlete then chooses Paved and two of the twelve are paved
- **THEN** the heading reads "In this area · 2"

#### Scenario: Searching a name
- **WHEN** the athlete searches "ann's"
- **THEN** the list is headed "Results"

### Requirement: A selection pins its card
While a row is selected, from the map or the list, the browse screen SHALL show a card for it between the heading and the rows, staying while the rows scroll: its rating swatch and name, a line saying what it is ("Trail · Ride", with the one-way wording rows use), and up to three figures (Length, Segments and how far away it is, the last left out for a name result). The selected row SHALL stay in the list, marked.

#### Scenario: Selecting a line
- **WHEN** an athlete on a phone taps Ridge Trail's line on the map
- **THEN** a card reads Ridge Trail, "Trail · Ride", 1.00 km Length, 1 Segment and 0.12 km Away, with Open trail, and Ridge Trail's row is marked in the list

#### Scenario: A result found Everywhere
- **WHEN** an athlete selects a Kingdom Trails result found by name Everywhere
- **THEN** the card shows its Length and Segments and no distance away

### Requirement: The pinned card opens and clears
The card SHALL hold one filled action that opens its row as a second tap on the row does ("Open trail", "Open road" or "Open segment"), and SHALL offer to clear the selection, which also clears it on the map. Clearing it, or a tap away from every line, SHALL remove the card.

#### Scenario: Opening from the card
- **WHEN** the athlete taps Open trail
- **THEN** Ridge Trail's Trail page opens, and back returns to browse with Ridge Trail still selected

#### Scenario: Clearing
- **WHEN** the athlete taps the card's clear button
- **THEN** the card goes, the line is no longer highlighted and no row is marked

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
