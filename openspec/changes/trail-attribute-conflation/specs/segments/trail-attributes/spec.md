# Spec Delta

## ADDED Requirements

### Requirement: Shared tread lends attributes across sources
When a stretch of an OSM line and of an agency or mapped-dataset line follow one tread, the attributes of each SHALL also count along the other's stretch when a candidate's or path's attributes are combined. Two lines follow one tread where every point of a stretch lies within 15 m of the other line for at least 50 m in a row. Crossings, junction approaches and shorter runs SHALL lend nothing.

#### Scenario: OSM segment learns Draper's dog rule
- **WHEN** an OSM `ride` candidate follows ways with no dog tag, along 1.2 km of a Draper City line whose dog rule is on leash
- **THEN** its attributes hold `dog: leashed`

#### Scenario: Agency segment learns OSM's MTB scale
- **WHEN** a Draper City `ride` candidate runs along OSM ways tagged `mtb:scale=2` for its whole length
- **THEN** its attributes hold MTB scale 2

#### Scenario: Crossing lends nothing
- **WHEN** an OSM trail crosses a Draper line, lying within 15 m of it for 30 m
- **THEN** neither lends the other any attribute

#### Scenario: Parallel trails apart
- **WHEN** an OSM singletrack runs 25 m from a paved Draper path for 500 m
- **THEN** neither lends the other any attribute

### Requirement: Each attribute has a source precedence
Where both sources give an attribute for the same stretch, one value SHALL count there, by attribute:
- the agency or dataset value for dogs, horses, wheelchair and operator
- the OSM value for surfaces, smoothness, the SAC and MTB scales, piste difficulty and grooming, width, visibility and lit
- for trail class, grade, seasons, open dates and website, the agency or dataset value only where OSM gives none.

Where only one source gives an attribute, its value SHALL count.

#### Scenario: Land manager's dog rule wins
- **WHEN** an OSM way is tagged `dog=yes` along a Draper line whose dog rule is no dogs
- **THEN** that stretch counts as `dog: no`

#### Scenario: OSM surface wins
- **WHEN** an OSM way is tagged `surface=gravel` along a Draper line whose surface is unpaved
- **THEN** that stretch counts as `gravel`

#### Scenario: Agency fills a gap
- **WHEN** an OSM way has no trail class along a Forest Service feature of trail class 3
- **THEN** that stretch counts as trail class 3

### Requirement: Lent attributes name their source
An attribute that a stretch takes from the other source SHALL count toward that source in `sources`, by the rule of "Trail attributes record their sources".

#### Scenario: Dog rule credited to the dataset
- **WHEN** an OSM candidate's dog rule comes from a Draper City line along it
- **THEN** its `sources` give `local` for dog and `osm` for the attributes its own ways give
