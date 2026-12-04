## ADDED Requirements

### Requirement: The site page opens as the trail page does
On Android, iOS and desktop, a dive site's page SHALL open with its map, "Dive site" and its status over its current name, a card of Stat Blocks (Radius, Dives and Deepest, each left out when unknown), and for an active site two cards side by side: Top regular, opening the regulars board, and the viewer's own dives. From an expanded width the page SHALL be one centred column at the segment page's width.

#### Scenario: An active site
- **WHEN** a viewer with 6 dives opens Blue Hole, a 100 m site with conditions from 42 dives, deepest 31 m, where Bob leads with 31
- **THEN** the page reads "Dive site · Active" over Blue Hole, 100 m Radius, 42 Dives and 31 m Deepest, then Top regular Bob with 31 dives beside Your dives 6

#### Scenario: No dives of the viewer's
- **WHEN** a viewer who has never dived Blue Hole opens it
- **THEN** the second card reads "None yet"

### Requirement: The site page folds its details into strips
Under its leader cards the page SHALL show one card of summary strips, Conditions, Names and About, each with a one-line summary, opening in place one at a time, all closed when the page is first opened and kept as they were when the viewer returns. The dives SHALL follow under "Dives here".

#### Scenario: Opening Names
- **WHEN** a viewer with Conditions open taps Names
- **THEN** Names opens with the proposals and Conditions closes

#### Scenario: Returning from a dive
- **WHEN** a viewer opens Names, then a dive, then goes back
- **THEN** Names is still open

### Requirement: About tells where the site comes from
The About strip SHALL summarise who made the site and its data licence, or OpenStreetMap's credit for an imported site, and SHALL open to how far the site reaches from its centre, the creator, the credit link and the licence.

#### Scenario: An athlete's site
- **WHEN** a viewer reads About on Blue Hole, made by alice
- **THEN** it reads "By @alice.test · Data licence CC0-1.0", and opened, "Within 100 m of its centre"

## MODIFIED Requirements

### Requirement: The dive site page is native on iOS
On iOS a dive site's page SHALL be drawn with the system's own list and bar, titled with the site's current name, laid out as the shared page is: its centre and radius on the native route map, the status line and name, the figures, the leader cards, and the Conditions, Names and About strips as disclosure rows of one grouped section, in the shared page's words, its loading and failures as `ui/content-loading` says.

#### Scenario: An active site
- **WHEN** a viewer opens an active site with 31 visits by Bob and conditions from 12 dives
- **THEN** the page shows the map, the figures, Bob's Top regular card opening the board, and the Conditions strip summarising the conditions

### Requirement: The native site page explains a site that isn't active
The native page SHALL show OpenStreetMap's credit, opening its copyright page, for an imported site and the data licence, inside About, and for a site that isn't active its status in the status line and what it means in About, opened, with Open the original for a duplicate whose original exists.

#### Scenario: A proposed OpenStreetMap site
- **WHEN** a viewer opens a proposed site imported from OpenStreetMap
- **THEN** the status line reads "Dive site · Proposed", About shows OpenStreetMap's credit, the licence and what Proposed means, and there are no leader cards

#### Scenario: A duplicate
- **WHEN** a viewer opens a duplicate of an earlier site and taps Open the original
- **THEN** the earlier site's page opens over it
