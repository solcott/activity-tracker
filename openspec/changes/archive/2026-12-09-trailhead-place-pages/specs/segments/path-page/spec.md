## ADDED Requirements

### Requirement: The Trail page's sign shows its figures
The Trail page's sign SHALL show Stat Blocks of the path's length in the athlete's units and its listed segments, and, when any of them is closed, how many are Closed.

#### Scenario: One segment closed
- **WHEN** one of a trail's six segments is officially closed
- **THEN** the sign's figures read its length, 6 Segments and 1 Closed

#### Scenario: Nothing closed
- **WHEN** no segment of a trail is closed
- **THEN** the sign shows no Closed figure

## MODIFIED Requirements

### Requirement: The Trail page names its path
The Trail page's sheet SHALL be headed by the path's sign (`ui/card-pages`), its kicker reading whether it is a trail or a road and the sport groups of its listed segments with a trail row's one-way wording (`segments/segment-browse`), then its name, its levels' rating shapes on the trail sign, and its official status as a status badge. The data credit SHALL end the sheet, as segment pages credit a line's source. The bar SHALL hold back with no title.

#### Scenario: OSM trail
- **WHEN** an athlete opens Ann's, an OSM dirt trail of 5.4 mi with ride, run and hike segments
- **THEN** the trail sign reads "Trail · Ride, Run, Hike" over "Ann's", with 5.40 mi Length and its Segments, and the sheet ends crediting OpenStreetMap contributors

#### Scenario: Downhill-only trail
- **WHEN** an athlete opens Rush, whose ride segments go one way only, downhill
- **THEN** the sign's kicker reads "Trail · Ride · Downhill only"

#### Scenario: Paved road
- **WHEN** an athlete opens Wasatch Boulevard, a road with no surface data
- **THEN** its sign is the paved sign reading "Road" over "Wasatch Boulevard", with the centre line between the name and its figures

### Requirement: The Trail page's list is a sheet over the map on a phone
On a phone, and in any narrow window that draws a map, the Trail page SHALL draw its map filling the page and its sign and list in a sheet over it, as Apple Maps does, which rests low with only the sign showing, halfway (where it opens, with the sign and the Conditions card in view), or over the whole map. With the map beside the list the sign SHALL head the list's pane.

#### Scenario: Opening a trail on a phone
- **WHEN** alice opens Ann's on her phone
- **THEN** the map fills the page and the sheet rests halfway, the sign over the Conditions card

#### Scenario: Resting low
- **WHEN** alice drags the sheet down
- **THEN** it rests with the sign alone showing over the map
