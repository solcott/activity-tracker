# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
