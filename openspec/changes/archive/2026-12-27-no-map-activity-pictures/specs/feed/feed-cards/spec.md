## MODIFIED Requirements

### Requirement: An activity card opens with its picture
An activity card SHALL open with its picture, flush to the card's top and sides and clipped by its corners:
- with a route, the page's mosaic: the route the large tile, up to two photos stacked beside it, the last showing how many more there are;
- with photos and no route, the photos (Photos beside an effort picture);
- with neither, its effort picture (`feed/effort-pictures`) on a tonal tile, its title and summary at its top.

#### Scenario: Ride with photos
- **WHEN** bob's feed shows alice's ride with a route and three photos
- **THEN** her card opens with the route as the large tile, two photos stacked beside it and "+1" on the second, before her name

#### Scenario: Dive with no route
- **WHEN** bob's feed shows mia's dive with no route and no photos
- **THEN** her card opens with the dive's depth chart and "Deepest 32.4 m" at its top

#### Scenario: Strength session with sets
- **WHEN** bob's feed shows alice's strength session with 8 sets and no photos
- **THEN** her card opens with its sets picture and "8 sets · 4,120 kg" at its top

### Requirement: A card with nothing to picture opens with its author line
An activity card with no route or photos the viewer may see and no effort picture SHALL have no picture: the card opens with its author line. When such a card has a single figure, that figure SHALL be set larger than a row's.

#### Scenario: Strength session
- **WHEN** a card shows a strength session with no route, photos, sets, heart rate or other data to picture
- **THEN** the card opens with the author line, with no empty picture

#### Scenario: Time alone
- **WHEN** a card shows a mobility session with only a time of 30 minutes
- **THEN** "30:00" over "Time" is set larger than a figure in a row of three

## ADDED Requirements

### Requirement: Photos beside an effort picture
In a mosaic with photos, no route and an effort picture, the first photo SHALL take the large tile and the effort picture a small tile beside it, with its title and no caption. With more photos, the second SHALL stack above the effort picture and show how many more there are. Without an effort picture the photos SHALL fill the mosaic.

#### Scenario: One photo
- **WHEN** a card shows a strength session with sets and one photo
- **THEN** the photo is the large tile and the sets picture stands beside it

#### Scenario: Four photos
- **WHEN** the same session has four photos
- **THEN** the first is the large tile, and the second, showing "+2", stands above the sets picture

### Requirement: An effort picture shows once on a card
A card whose effort picture is in its head or mosaic SHALL NOT show it again under its figures. With a route the viewer may see, a card SHALL show runs, splits or depth under its figures as its preview, and power or heart rate there only when the athlete chose it.

#### Scenario: Dive with a photo
- **WHEN** a card shows a dive with one photo and a depth profile
- **THEN** its depth is a tile beside the photo, and nothing repeats it under the figures

#### Scenario: Outdoor run with heart rate
- **WHEN** a card shows a run with a route, heart rate and no laps, and the athlete chose nothing
- **THEN** the card shows the route and no heart rate chart
