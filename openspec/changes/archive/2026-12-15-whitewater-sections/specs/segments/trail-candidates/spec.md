# Spec Delta

## ADDED Requirements

### Requirement: Whitewater sections are river trails
An OSM way or relation tagged `whitewater=section`, a relation tagged `type=route` and `route=whitewater`, and a `waterway=river`, `stream` or `canal` way carrying `whitewater:section_name` SHALL each be a trail for `paddle` alone, published as a path of kind `river`, and SHALL qualify only with a non-empty name. A relation's member ways SHALL be joined in order, as a route relation's are. A waterway way with a grade and no section name SHALL not be a section.

#### Scenario: Section relation
- **WHEN** a relation tagged `whitewater=section` and `name=Westwater Canyon` holds four ways along the Colorado River
- **THEN** it is one `river` trail named Westwater Canyon, for `paddle` and no other group

#### Scenario: Graded river way without a section name
- **WHEN** a `waterway=river` way carries `whitewater:section_grade=3` and no section name
- **THEN** it gives no trail

### Requirement: A section is named by its section name
A `whitewater=section` way or relation and a `route=whitewater` relation SHALL be named by `name`, else `whitewater:section_name`. A waterway section way SHALL be named by its `whitewater:section_name` alone, never by `name`, which names the whole river, and adjacent waterway ways with the same section name SHALL join as one section, as named trail ways do.

#### Scenario: Section name tag
- **WHEN** a section way has no `name` but `whitewater:section_name=Moab Daily`
- **THEN** its trail is named Moab Daily

#### Scenario: River ways with a section name
- **WHEN** two adjacent `waterway=river` ways named Colorado River both carry `whitewater:section_name=Westwater Canyon`
- **THEN** they are one `river` trail named Westwater Canyon, not Colorado River

#### Scenario: Unnamed section
- **WHEN** a `whitewater=section` way has neither name
- **THEN** it gives no trail

### Requirement: A river trail runs downstream
A `river` trail's line SHALL run with the water: in the direction most of the length of the `waterway=river`, `stream` or `canal` ways it follows runs, else downhill when its terrain clearly descends one way (`segments/segment-direction`). A section neither settles SHALL be a plain `trail` for `paddle`, not a `river`.

#### Scenario: Section drawn upstream
- **WHEN** a section way is drawn from its take-out to its put-in along a river way drawn downstream
- **THEN** its trail runs from the put-in to the take-out

#### Scenario: No river ways, clear descent
- **WHEN** a section follows no waterway way and its terrain falls 60 m from one end to the other
- **THEN** its trail runs downhill

#### Scenario: Can't tell
- **WHEN** a section follows no waterway way and its terrain is flat
- **THEN** it is published as a paddle `trail`, not a `river`

### Requirement: A canoe route along a section stays its own trail
A `route=canoe` relation along the same water as a whitewater section SHALL still be a trail of its own; segment candidates over a stretch both cover SHALL be chosen by the rules for overlapping trails (`segments/segment-candidates`).

#### Scenario: Canoe trail through a canyon
- **WHEN** a 120 km canoe route relation includes Westwater Canyon's 17 km
- **THEN** both are trails, the canoe route a `trail` and Westwater Canyon a `river`
