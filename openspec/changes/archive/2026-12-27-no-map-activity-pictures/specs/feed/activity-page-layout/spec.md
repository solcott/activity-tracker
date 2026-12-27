## MODIFIED Requirements

### Requirement: Media mosaic
The page SHALL open with a mosaic of the activity's route and photos the viewer may see. With a route, the map SHALL take the large tile and up to two photos SHALL stack beside it, the last saying how many more there are ("+2"). With no route, photos SHALL be laid out with the effort picture as `feed/feed-cards` says. With neither, the effort picture SHALL fill it; with nothing to picture, there SHALL be no mosaic.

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
- **THEN** there is no mosaic and the logbook panel leads the page

### Requirement: Chart cards open from strips
The first chart card SHALL open at full size, leaving out the one whose data the page's effort picture shows, which SHALL start as a strip; every other chart card SHALL show as a strip that opens in place, and an open card SHALL close back to its strip. Laps, legs, lengths and sets SHALL always show as tables.

#### Scenario: Ride with heart rate and power
- **WHEN** a ride with heart rate, power, speed, cadence and elevation streams is opened
- **THEN** the power card is open, and heart rate, speed, cadence and elevation show as strips in that order

#### Scenario: Opening a strip
- **WHEN** the viewer taps the heart rate strip
- **THEN** the heart rate card opens in its place with its chart and zones, and tapping its title closes it to a strip again

#### Scenario: Indoor ride pictured by its power
- **WHEN** an indoor ride whose effort picture is its power, with heart rate and cadence, is opened
- **THEN** the power card is a strip and the heart rate card is open

## ADDED Requirements

### Requirement: Tapping the effort picture opens its section
Tapping the effort picture on the page SHALL scroll to the section that holds its data and open it when it is a strip. With no such section it SHALL NOT look or act tappable.

#### Scenario: Heart rate
- **WHEN** the viewer taps a yoga session's heart rate picture
- **THEN** the page scrolls to the heart rate card and opens it with its axes and zones

#### Scenario: Sets
- **WHEN** the viewer taps a strength session's sets picture
- **THEN** the page scrolls to the sets table

### Requirement: The effort picture shows before the charts load
The page SHALL draw the effort picture with the activity itself, without waiting for its charts, and it SHALL NOT move or change kind when they arrive.

#### Scenario: Slow connection
- **WHEN** a strength session is opened and its charts are still loading
- **THEN** its sets picture is already shown, and stays as it is once they load
