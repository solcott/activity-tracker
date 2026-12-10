## MODIFIED Requirements

### Requirement: The dive site page is native on iOS
On iOS a dive site's page SHALL be drawn with the native map filling the page and SwiftUI's own sheet over it, laid out as the shared page is: the dive sign, the Conditions card, the photos, the leader cards, and the Names and About strips as disclosure rows of one grouped section, then the dives, in the shared page's words, its loading and failures as `ui/content-loading` says. Its bar SHALL hold back with no title.

#### Scenario: An active site
- **WHEN** a viewer opens an active site with 31 visits by Bob and conditions from 12 dives
- **THEN** the page shows the map and, in its sheet, the dive sign, the Conditions card, Bob's Top regular card opening the board, and the strips

### Requirement: The site page opens as the trail page does
On Android, iOS and desktop, a dive site's page SHALL be a sheet over its map (`ui/card-pages`), headed by the dive sign. Under the sign it SHALL show the Conditions card (`dive-sites/site-conditions`), the photos, and for an active site two cards side by side: Top regular, opening the regulars board, and the viewer's own dives.

#### Scenario: An active site
- **WHEN** a viewer with 6 dives opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C, where Bob leads with 31
- **THEN** the sheet shows the dive sign, the Conditions card, then Top regular Bob with 31 dives beside Your dives 6

#### Scenario: No dives of the viewer's
- **WHEN** a viewer who has never dived Blue Hole opens it
- **THEN** the second card reads "None yet"

#### Scenario: A proposed site
- **WHEN** a viewer opens a proposed site with no conditions
- **THEN** the sign shows a Proposed badge and no figures it doesn't have, and the sheet shows no leader cards

### Requirement: The site page folds its details into strips
Under its leader cards the page SHALL show one card of summary strips, Names and About, each with a one-line summary, opening in place one at a time, both closed when the page is first opened and kept as they were when the viewer returns. The dives SHALL follow under "Dives here".

#### Scenario: Opening Names
- **WHEN** a viewer with About open taps Names
- **THEN** Names opens with the proposals and About closes

#### Scenario: Returning from a dive
- **WHEN** a viewer opens Names, then a dive, then goes back
- **THEN** Names is still open

## ADDED Requirements

### Requirement: The dive sign names the site
The dive sign SHALL read "Dive site" in its kicker, then the site's current name with its status as a status badge, and Stat Blocks of its Deepest, Dives and Water temperature, each left out when unknown.

#### Scenario: Blue Hole's sign
- **WHEN** a viewer opens Blue Hole, with conditions from 42 dives, deepest 31 m and water at 26 °C
- **THEN** the sign reads "Dive site" over Blue Hole with an Active badge, 31 m Deepest, 42 Dives and 26° Water


### Requirement: The site page shows photos from its dives
Under its Conditions card the site page SHALL show a strip of the newest photos from the dives at the site the viewer may see, from the dives it has loaded, up to eight, with how many more there are among those, each opening the photos full screen at that photo. With no such photos the strip SHALL be left out.

#### Scenario: Dives with photos
- **WHEN** a viewer opens Blue Hole, whose first page of dives they may see carries 17 photos
- **THEN** the strip shows the newest photos with "+9", and tapping one opens it full screen

#### Scenario: Photos the viewer may not see
- **WHEN** a dive with photos at the site is one the viewer may not see
- **THEN** none of its photos show in the strip

#### Scenario: No photos
- **WHEN** no dive the viewer may see at the site has photos
- **THEN** the page shows no photo strip
