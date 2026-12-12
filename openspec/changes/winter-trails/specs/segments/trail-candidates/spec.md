# Spec Delta

## MODIFIED Requirements

### Requirement: A trail way needs a name
A way SHALL qualify only with a non-empty `name`, or for `alpine` and `sled` a non-empty `piste:name` when it has no `name`.

#### Scenario: Unnamed path
- **WHEN** an extract has a `highway=path` with no `name`
- **THEN** it gives no candidate on its own

#### Scenario: Downhill piste named by its piste name
- **WHEN** an extract has a way tagged `piste:type=downhill` and `piste:name=Upper Lynx`, with no `name`
- **THEN** it is a trail for `alpine` named "Upper Lynx", and for no other group

#### Scenario: Sled run named by its piste name
- **WHEN** an extract has a way tagged `piste:type=sled` and `piste:name=Rodelbahn`, with no `name`
- **THEN** it is a trail for `sled` named "Rodelbahn"

## ADDED Requirements

### Requirement: Winter ways qualify by sport group
A way SHALL be a trail for `sled` when tagged `piste:type=sled`; for `hike`, and not for `run` on that account, when tagged `piste:type=hike` or `snowshoe=designated`; and for `snowmobile` when tagged `snowmobile=designated`. These SHALL add to the groups its other tags give.

#### Scenario: Sled run
- **WHEN** an extract has a named way tagged `piste:type=sled` and no `highway`
- **THEN** it is a trail for `sled`, and for no other group

#### Scenario: Snowshoe piste
- **WHEN** an extract has a named way tagged `piste:type=hike` and no `highway`
- **THEN** it is a trail for `hike`, and not for `run`

#### Scenario: Summer track used by snowmobiles
- **WHEN** an extract has a named `highway=track` tagged `snowmobile=designated`
- **THEN** it is a trail for `ride`, `run`, `hike` and `snowmobile`

### Requirement: Winter route relations are trails
A route relation tagged `route=snowmobile` SHALL be a trail for `snowmobile`, and one tagged `route=piste` with `piste:type=sled` a trail for `sled`, joined and named as other route relations are.

#### Scenario: Snowmobile corridor
- **WHEN** a `route=snowmobile` relation named "Corridor 7" joins unnamed tracks
- **THEN** they form one `snowmobile` trail named "Corridor 7", and no other group's

#### Scenario: Sled piste route
- **WHEN** a `route=piste` relation tagged `piste:type=sled` and named "Rodelbahn" joins two unnamed piste ways
- **THEN** they form one `sled` trail named "Rodelbahn"

### Requirement: Sled and snowmobile candidates follow their directions
A `sled` trail SHALL give candidates only in the direction its ways are drawn, as an `alpine` trail does, marked one-way, whatever its one-way tags. A `snowmobile` trail SHALL read `oneway:snowmobile` before `oneway`, as `ride` reads `oneway:bicycle`.

#### Scenario: Sled run
- **WHEN** a named sled run with no one-way tag is extracted
- **THEN** its `sled` candidates follow the way's drawn direction only and are marked one-way

#### Scenario: One-way for snowmobiles only
- **WHEN** a snowmobile trail way is tagged `oneway:snowmobile=yes` and has no `oneway` tag
- **THEN** its `snowmobile` candidates follow the way's direction only and are marked one-way, and its other groups' candidates appear both ways

### Requirement: Snowmobile trails follow the roads designated for them
For `snowmobile` alone, a road that is not a motorway or trunk SHALL NOT be left out as a road when tagged `snowmobile=designated` or `snowmobile=yes`: it SHALL be a member of a `route=snowmobile` relation's line, a named road tagged `snowmobile=designated` SHALL be a snowmobile trail on its own, and a snowmobile trail MAY cross such a road at any length. A way tagged `snowmobile=no` SHALL never be part of or crossed by a snowmobile trail.

#### Scenario: Corridor on an unplowed road
- **WHEN** a `route=snowmobile` relation runs 4 km along a `highway=unclassified` road tagged `snowmobile=yes`
- **THEN** its `snowmobile` trail follows the road, and the road gives no candidate for any other group

#### Scenario: Road closed to snowmobiles
- **WHEN** a snowmobile trail's two halves meet a `highway=service` way tagged `snowmobile=no`
- **THEN** the trail isn't joined across it

#### Scenario: Plowed road not designated
- **WHEN** a `route=snowmobile` relation's member is a `highway=residential` road with no `snowmobile` tag and longer than 200 m
- **THEN** the trail breaks there, as any route's line does at a long road member
