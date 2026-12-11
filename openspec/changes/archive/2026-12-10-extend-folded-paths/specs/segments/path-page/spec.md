## MODIFIED Requirements

### Requirement: The Trail page names its path
The Trail page's sheet SHALL be headed by the path's sign (`ui/card-pages`), its kicker reading whether it is a trail or a road and the sport groups of its listed segments with a trail row's one-way wording (`segments/segment-browse`), then its name, its levels' rating shapes on the trail sign, and its official status as a status badge. The data credit SHALL end the sheet, as segment pages credit a line's source: the path's own source first, then each of its other credits in the order the path lists them, each worded as a segment's credit for that source, with no source credited twice. The bar SHALL hold back with no title. iOS SHALL draw the credits natively.

#### Scenario: OSM trail
- **WHEN** an athlete opens Ann's, an OSM dirt trail of 5.4 mi with ride, run and hike segments
- **THEN** the trail sign reads "Trail · Ride, Run, Hike" over "Ann's", with 5.40 mi Length and its Segments, and the sheet ends crediting OpenStreetMap contributors

#### Scenario: OSM trail with an agency stretch
- **WHEN** an athlete opens Beck Hollow Trail, an OSM path with one piece credited to the USDA Forest Service
- **THEN** the sheet ends crediting OpenStreetMap contributors with the ODbL, then trail data from the USDA Forest Service

#### Scenario: Two stretches from one source
- **WHEN** a path's credits name two pieces, each under its own credit, both from Draper City GIS Division under CC BY 4.0
- **THEN** the sheet credits Draper City GIS Division once, after the path's own source

#### Scenario: Downhill-only trail
- **WHEN** an athlete opens Rush, whose ride segments go one way only, downhill
- **THEN** the sign's kicker reads "Trail · Ride · Downhill only"

#### Scenario: Paved road
- **WHEN** an athlete opens Wasatch Boulevard, a road with no surface data
- **THEN** its sign is the paved sign reading "Road" over "Wasatch Boulevard", with the centre line between the name and its figures
