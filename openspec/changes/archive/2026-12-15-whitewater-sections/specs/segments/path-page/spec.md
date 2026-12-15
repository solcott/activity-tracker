# Spec Delta

## ADDED Requirements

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
