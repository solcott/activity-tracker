# places/amenities Specification

## Purpose

Amenities are reference points from OpenStreetMap (trailheads, parking, water, toilets, shelters, huts, viewpoints, waterfalls, bike repair stations, slipways and dive centres) that the importer loads into the AppView, served along a line and near a site so place pages can say what's on the way.

## Requirements

### Requirement: Amenities are reference data, not records
Amenities SHALL be stored only by the AppView, loaded by the configured segment importer, and never written to any repo. Athletes SHALL NOT create, edit, visit, rank or name them, and nothing SHALL be derived from them about any athlete.

#### Scenario: No amenity record exists
- **WHEN** a region's amenities are imported
- **THEN** no record is written to the importer's or anyone's repo, and the AppView's amenity table holds them

#### Scenario: Someone else loads amenities
- **WHEN** an account other than the configured segment importer calls `importer.putAmenities` or `importer.finishAmenities`
- **THEN** the AppView refuses it with `NotImporter` and stores nothing

### Requirement: An amenity has a kind from an open set
Each amenity SHALL have one kind: `trailhead`, `parking`, `drinkingWater`, `toilets`, `shelter`, `hut`, `viewpoint`, `waterfall`, `bikeRepair`, `slipway`, `diveCentre`, `putIn`, `egress`, `putInEgress`, `portage` or `rapid`. The set SHALL be open: the AppView SHALL reject a kind it doesn't know when loading, and clients SHALL skip a kind they don't know when showing.

#### Scenario: Unknown kind loaded
- **WHEN** the importer sends an amenity of kind `putIn` to an AppView that doesn't know it
- **THEN** the AppView returns it as rejected and stores the rest of the batch

#### Scenario: Unknown kind served
- **WHEN** an older client receives an amenity of a kind it doesn't know
- **THEN** it shows the others and leaves that one out, on the page and the map

### Requirement: An amenity keeps its position, name and useful tags
An amenity SHALL keep its OSM element, position (a way's or relation's centroid), name when tagged, and these details when tagged: hut type (alpine or wilderness), seasonal, opening hours, fee, drinking water quality (yes, treated, untreated, conditional), parking capacity, website, phone, a rapid's whitewater class (1 to 6) and a description of at most 200 graphemes. Other tags SHALL be dropped.

#### Scenario: Water point with quality
- **WHEN** a node tagged `amenity=drinking_water`, `drinking_water=untreated` and `seasonal=summer` is imported
- **THEN** its amenity is `drinkingWater` with water `untreated` and seasonal `summer`, and no name

#### Scenario: Car park as an area
- **WHEN** a way tagged `amenity=parking`, `capacity=40` and `fee=yes` is imported
- **THEN** its amenity is `parking` at the way's centroid, with capacity 40 and a fee

#### Scenario: Graded rapid
- **WHEN** a node tagged `whitewater=rapid`, `name=Skull`, `whitewater:rapid_grade=IV` and a `description` is imported
- **THEN** its amenity is `rapid` named Skull with class 4 and that description

### Requirement: OSM tags decide the kind
The importer SHALL make each kind from OSM's usual tags for it (a trailhead from `highway=trailhead`, a hut from `tourism=alpine_hut` or `wilderness_hut`, a dive centre from `amenity=dive_centre` or `shop=scuba_diving`, and so on), and SHALL leave out private or underground parking, private toilets, transport shelters and springs not fit to drink.

#### Scenario: Wilderness hut
- **WHEN** a way tagged `tourism=wilderness_hut` and `name=Granite Hut` is read
- **THEN** its amenity is a `hut` of type wilderness named Granite Hut

#### Scenario: Scuba shop
- **WHEN** a node tagged `shop=scuba_diving` is read
- **THEN** its amenity is a `diveCentre`

#### Scenario: Spring that isn't drinkable
- **WHEN** a node tagged `natural=spring` and `drinking_water=no` is read
- **THEN** no amenity is made from it

#### Scenario: Bus shelter
- **WHEN** a node tagged `amenity=shelter` and `shelter_type=public_transport` is read
- **THEN** no amenity is made from it

#### Scenario: Private car park
- **WHEN** a way tagged `amenity=parking` and `access=private` is read
- **THEN** no amenity is made from it

### Requirement: The importer keeps amenities near what the region imports
The importer SHALL keep an amenity only when it lies within 500 m of a line the region extracts (a segment candidate or a path), or within a site's reach for its kind; and a parking only within 300 m of such a line's end or a trailhead, or within a site's reach for parking.

#### Scenario: Water by a trail
- **WHEN** a drinking water node lies 80 m from an extracted path
- **THEN** it is kept

#### Scenario: Town car park
- **WHEN** a car park lies 200 m from the middle of a long extracted road but far from its ends, any trailhead and any site
- **THEN** it is not kept

#### Scenario: Dive centre in town
- **WHEN** a dive centre lies 9 km from an extracted dive site and far from every line
- **THEN** it is kept

### Requirement: A region's import replaces its amenities
Each import run SHALL load the region's amenities under one revision, and finishing the run SHALL remove the region's amenities of earlier revisions, so an amenity removed from OSM is gone after the region's next import. An amenity in two regions' extracts SHALL be served once.

#### Scenario: Water point removed from OSM
- **WHEN** a water point imported last month is no longer in the region's new extract and the new run finishes
- **THEN** it is no longer served

#### Scenario: Run not finished
- **WHEN** a run's batches are loaded but the run is never finished
- **THEN** the earlier revision's amenities are still served beside the new ones, each once

### Requirement: Amenities along a line
Asked for the amenities of a path or segment, the AppView SHALL return those within 150 m of its line, and trailheads and parking within 300 m of either end, each with how far along the line its nearest point is and how far it lies from the line, ordered along the line in the line's direction, at most 200.

#### Scenario: Water partway along
- **WHEN** a drinking water node lies 40 m from a trail's line, 5,150 m along it
- **THEN** it is returned with along 5,150 m and off 40 m

#### Scenario: Viewpoint too far off
- **WHEN** a viewpoint lies 400 m from a trail's line
- **THEN** it isn't returned for that trail

#### Scenario: Segment drawn the other way
- **WHEN** a segment runs the opposite way to the path it lies on, and a hut lies 500 m from the segment's start
- **THEN** the segment's amenities give the hut along 500 m, whatever the path's distance to it

### Requirement: Amenities near a site
Asked for the amenities of a site, the AppView SHALL return those within its kind's reach, each with its distance from the site's centre, nearest first, at most 20: for a dive site, dive centres and slipways within 20 km and parking within 500 m; for a summit, pass or crag, trailheads, parking, drinking water, toilets, shelters and huts within 3 km.

#### Scenario: Dive centres near a dive site
- **WHEN** two dive centres lie 6 km and 11 km from a dive site and a third 30 km away
- **THEN** the site's amenities are the 6 km one, then the 11 km one

#### Scenario: Toilets near a dive site
- **WHEN** toilets lie 100 m from a dive site's centre
- **THEN** they aren't returned, since a dive site's reach holds no toilets

### Requirement: Amenities in an area
Asked for the amenities of given kinds in a box at most 0.05 degrees a side, the AppView SHALL return those in the box, at most 300. Asked for a wider box, it SHALL return none and say the box is too wide.

#### Scenario: Street-level box
- **WHEN** a client asks for parking and toilets in a box 0.02 degrees a side
- **THEN** it gets the parking and toilets in the box

#### Scenario: Box too wide
- **WHEN** a client asks for a box 0.2 degrees a side
- **THEN** it gets no amenities and is told the box is too wide

### Requirement: Amenities are as visible as their place
The amenities of a path, segment or site SHALL be served to whoever may see that place, signed out included where the place is; a place the caller can't see SHALL be `NotFound`. Amenities have no author, so blocks and mutes don't apply to them.

#### Scenario: Deleted segment
- **WHEN** a client asks for the amenities of a segment that has been deleted
- **THEN** the AppView answers `NotFound`

### Requirement: Amenity rows read the same everywhere
Wherever amenities are listed, each SHALL be a place row: the kind's glyph on a neutral tile, the name or, without one, the kind's word, a muted line of the kind's word (when named) and its details, and a trailing value. Along a line the value SHALL be the distance from the start over "in", or Start or End within 150 m of an end; near a site, the distance over "away". One more than 50 m from a line SHALL add how far off it is to the muted line. iOS SHALL draw it natively.

#### Scenario: Unnamed seasonal water
- **WHEN** an unnamed drinking water point with seasonal `May-Oct` lies 3.2 mi along a trail for an athlete using miles
- **THEN** its row reads "Drinking water", "Seasonal · May-Oct", and "3.2" over "mi in", read aloud as one phrase

#### Scenario: Named viewpoint off the trail
- **WHEN** a viewpoint named Eagle Point lies 4.7 mi along and 0.1 mi off a trail
- **THEN** its row reads "Eagle Point", "Viewpoint · 0.1 mi off trail", and "4.7" over "mi in"

#### Scenario: Trailhead at the start
- **WHEN** a trailhead lies 60 m from a trail's start
- **THEN** its row trails "Start"

### Requirement: Selecting an amenity frames it and opens its row
Selecting an amenity row SHALL frame its mark on the page's map and open the row in place with a line for each detail it has and its source ("From OpenStreetMap, updated" with the import's month and year), and one Directions control that opens directions to it in the platform's maps. Selecting its mark SHALL select its row; selecting either again SHALL close it. Amenities open no page.

#### Scenario: Selecting a water row
- **WHEN** the athlete selects an untreated seasonal water row
- **THEN** the map frames its mark, and the row opens to show the water's quality, its season, its source and Directions

#### Scenario: Directions
- **WHEN** the athlete taps Directions on a selected amenity
- **THEN** the platform's maps open with directions to the amenity's position

### Requirement: Amenity marks on a place's map
A place page's map SHALL draw each listed amenity as a disc in the surface colour holding its kind's glyph in ink, from street zoom (about zoom 14) in, and the selected one at every zoom. Marks SHALL never take a trail rating's colours, the brand violet or amber, and SHALL not be read by screen readers on the map, since the rows carry them.

#### Scenario: Zoomed out
- **WHEN** a trail page's map shows the whole of a 15 mi trail
- **THEN** no amenity marks are drawn unless one is selected

#### Scenario: Zoomed in
- **WHEN** the athlete zooms the map to a stretch with two water points
- **THEN** both are drawn as discs with the water glyph

### Requirement: Amenities credit OpenStreetMap
A card of amenities SHALL end with "© OpenStreetMap contributors" in its muted ink.

#### Scenario: Credit under the card
- **WHEN** a trail page shows its amenities card
- **THEN** the card's last line is "© OpenStreetMap contributors"

### Requirement: OSM whitewater tags make access and rapid amenities
The importer SHALL make `putIn` from `whitewater=put_in`, `egress` from `whitewater=egress`, `putInEgress` from an element whose `whitewater` holds both (`put_in;egress`), never also `putIn` or `egress`, `portage` from `whitewater=portage_way` and `whitewater=portage`, and `rapid` from `whitewater=rapid`. A rapid without `name` SHALL take `whitewater:rapid_name`; its class SHALL come from `whitewater:rapid_grade` read as a section grade is (`segments/trail-attributes`).

#### Scenario: Shared put-in and take-out
- **WHEN** a node is tagged `whitewater=put_in;egress`
- **THEN** it is one `putInEgress` amenity

#### Scenario: Other spellings
- **WHEN** nodes are tagged `whitewater=put_in_out`, `whitewater=put-in;egress` and `whitewater=rapids`
- **THEN** the first two are `putInEgress` amenities and the third a `rapid`

#### Scenario: Portage path
- **WHEN** a way is tagged `whitewater=portage_way`
- **THEN** it is a `portage` at its centroid

### Requirement: Whitewater amenities are kept only near paddle lines
The importer SHALL keep `putIn`, `egress`, `putInEgress`, `portage` and `rapid` amenities only within 500 m of an extracted candidate or path open to `paddle`.

#### Scenario: Put-in by a bike path
- **WHEN** a put-in lies 100 m from a riverside bike path and 2 km from every paddle line
- **THEN** it is not kept

### Requirement: Whitewater amenities are listed only along paddle lines
Asked for the amenities of a path or segment, the AppView SHALL return `putIn`, `egress`, `putInEgress`, `portage` and `rapid` amenities only when it is open to `paddle`: those within 150 m of its line, and put-ins and take-outs also within 300 m of either end.

#### Scenario: Riverside bike trail
- **WHEN** a viewer opens a ride trail running 50 m from Westwater Canyon's put-in
- **THEN** the put-in isn't among the trail's amenities

#### Scenario: Take-out up the bank
- **WHEN** a take-out lies 220 m from a section's end
- **THEN** it is returned for that section with End

### Requirement: A rapid's row and mark show its class
A rapid's place row SHALL lead with its class in Roman numerals on the neutral tile in place of a glyph, the rapid glyph when it has no class; its name, else "Rapid"; and its muted line "Rapid" when named. Opened, it SHALL show its description and no Directions. Its map mark SHALL hold the numeral. Rows SHALL read "Class IV rapid, Skull, 8.6 miles in".

#### Scenario: Skull
- **WHEN** a viewer reads the row of Skull, a class 4 rapid 8.6 mi down a section
- **THEN** it reads "IV" in its tile, "Skull", "Rapid" and "8.6" over "mi in", and its map mark holds "IV"

### Requirement: Whitewater access rows name what they are
Put-in, take-out, shared and portage rows SHALL use their kind's glyph and words: "Put-in", "Take-out", "Put-in and take-out" and "Portage". iOS SHALL draw them natively.

#### Scenario: Unnamed portage
- **WHEN** an unnamed portage lies 8.6 mi down a section
- **THEN** its row reads "Portage" and "8.6" over "mi in"
