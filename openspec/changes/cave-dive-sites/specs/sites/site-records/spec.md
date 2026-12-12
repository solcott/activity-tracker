# Spec Delta

## MODIFIED Requirements

### Requirement: The dive sign names the site
The dive sign SHALL read a kicker, then the site's current name, with its status as a status badge unless the site is active, then Stat Blocks of its Deepest, Dives and Water temperature, each left out when unknown. The kicker SHALL be "Dive site", or "Cave · Dive site" or "Cavern · Dive site" for a site of that type.

#### Scenario: Blue Hole's sign
- **WHEN** a viewer opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C
- **THEN** the sign reads "Dive site" over Blue Hole with no status badge, 31 m Deepest, 42 Dives and 26° Water

#### Scenario: A proposed site's sign
- **WHEN** a viewer opens a proposed dive site
- **THEN** the sign shows a Proposed status badge

#### Scenario: A cave's kicker
- **WHEN** a viewer opens Devil's Eye, whose `diveType` is `cave`
- **THEN** the sign reads "Cave · Dive site" over its name

### Requirement: About tells where the site comes from
The About strip SHALL summarise who made the site and its data licence, or OpenStreetMap's credit for an imported site. Opened, it SHALL show how far the site reaches from its centre, the creator, the credit link and the licence. An imported site (source `osm` or `agency`) with access SHALL also show an Access line naming its fee, its permit and its operator, each only when present. An athlete's site SHALL show no Access line, even when its record carries access.

#### Scenario: An athlete's site
- **WHEN** a viewer reads About on Blue Hole, made by alice
- **THEN** it reads "By @alice.test · Data licence: CC0-1.0", and opened, "Within 100 m of its centre"

#### Scenario: A paid spring park
- **WHEN** a viewer opens About on an imported spring whose access has a fee, a permit and the operator Ginnie Springs Outdoors
- **THEN** it shows "Access: Entry fee · Permit required · Ginnie Springs Outdoors"

#### Scenario: An athlete's record with access
- **WHEN** an athlete's dive site record carries access
- **THEN** About shows no Access line

## ADDED Requirements

### Requirement: A dive site may be a cave or a cavern
A `feed.site` MAY carry `diveType`, an open enum whose known values are `cave` (beyond the daylight zone) and `cavern` (within sight of daylight). Clients SHALL read it only on a site of kind `dive`, and SHALL treat an unknown value, or the field on another kind, as no type. A dive site of either known type is an overhead site. The AppView SHALL index and serve the record as it does today, with the type inside it.

#### Scenario: Type on a summit
- **WHEN** a summit's record carries `diveType` `cave`
- **THEN** its page and rows show no cave look

#### Scenario: Unknown type
- **WHEN** a dive site's `diveType` is `wreck`, a value this build doesn't know
- **THEN** its page and rows show an ordinary dive site

### Requirement: A site may say how to get in
A `feed.site` MAY carry `access`: a fee (boolean), a permit (boolean) and an operator (at most 100 graphemes). Every field SHALL be optional, and like the rest of the record it SHALL be public.

#### Scenario: Operator only
- **WHEN** an imported site's access has only the operator "Vortex Spring Resort"
- **THEN** About's Access line reads "Access: Vortex Spring Resort"

### Requirement: A cave or cavern sign warns of the overhead
The dive sign of a cave or cavern site SHALL end in a band, part of the sign and drawn in its ink on a darker navy. The band SHALL carry a warning triangle, "Overhead environment", and the type's line:
- for a cave, "Cave training required. Stay at the entry without it.";
- for a cavern, "Cavern training required. Stay within sight of daylight."

The band SHALL show at every sheet height, because the sign heads the sheet, and screen readers SHALL read it as one phrase. The page SHALL offer no directions or route beyond the site's entry.

#### Scenario: Sheet at its lowest
- **WHEN** a viewer drags a cave site's sheet to its lowest height
- **THEN** the sign still shows the band

#### Scenario: Cavern wording
- **WHEN** a viewer opens Blue Grotto, a cavern
- **THEN** the band reads "Overhead environment" over "Cavern training required. Stay within sight of daylight."

#### Scenario: Ordinary dive site
- **WHEN** a viewer opens a dive site with no type
- **THEN** the sign has no band

### Requirement: Cave and cavern sites carry the line arrow
Wherever a dive site shows its violet ring as a place mark (`PlaceRow`, browse's selection card, an activity's site row), a cave or cavern site's ring SHALL hold the line arrow, cave diving's directional marker, in the same violet. The line arrow is a triangle with a straight back, pointing right, with two slots that each end in a round hole: one cut in from the top edge and one from the bottom. Its row's line SHALL read "Cave · Dive site" or "Cavern · Dive site". On the browse map and the site page's map, the arrow SHALL be drawn at the site's centre inside its circle. The mark SHALL be decorative to screen readers, since the line names the type.

#### Scenario: Browse list
- **WHEN** dive site browse lists Devil's Eye (a cave), Blue Grotto (a cavern) and Vortex Spring (no type)
- **THEN** the first two rows' rings hold the arrow and their lines read "Cave · Dive site" and "Cavern · Dive site", and Vortex Spring's ring is empty

#### Scenario: On the map
- **WHEN** the browse map shows Devil's Eye
- **THEN** its circle has the arrow at its centre

### Requirement: The native site page shows the cave look
The iOS app SHALL draw the band, the kicker, the line arrow in place rows and on its maps, and About's Access line as the shared UI does, from the same shared texts.

#### Scenario: iOS cave page
- **WHEN** a viewer opens Devil's Eye on iOS
- **THEN** the sign reads "Cave · Dive site" and ends in the overhead band
