# Spec Delta

## ADDED Requirements

### Requirement: Closed track ways are lap tracks
A closed way (its first and last node the same) tagged `leisure=track` SHALL give a `track` candidate by its `sport`: `running` or `athletics` give type `running` in `run`; `cycling` gives `cycling` in `ride`; `bmx` gives `bmx` in `ride`, unless it is a pump track; `motor` or `karting` give `circuit` in `motor`. Any other `sport` SHALL give no track candidate.

#### Scenario: School running track
- **WHEN** an extract has a closed 400 m way tagged `leisure=track` and `sport=athletics` named "Highland High Track"
- **THEN** it gives one `run` candidate of kind `track` and type `running`

#### Scenario: Motocross track
- **WHEN** a closed way is tagged `leisure=track` and `sport=motocross`
- **THEN** it gives no candidate

### Requirement: Pump tracks and raceways are lap tracks
A closed way tagged `leisure=pumptrack`, or `leisure=track` with `sport` holding `pump_track` or `pumptrack`, or with `bmx=pump_track`, SHALL give a `track` candidate of type `pump` in `ride`. A closed way tagged `highway=raceway` SHALL give type `circuit` in `motor`.

#### Scenario: Pump track
- **WHEN** an extract has a closed 140 m way tagged `leisure=track`, `sport=bmx` and `bmx=pump_track`
- **THEN** it gives one `ride` candidate of type `pump`

#### Scenario: Kart circuit
- **WHEN** an extract has a closed 1.12 km way tagged `highway=raceway` and `sport=karting`
- **THEN** it gives `motor` candidates of type `circuit`

### Requirement: Indoor, area and open track ways are left out
A track way tagged `indoor=yes`, `area=yes` or `building`, or one that isn't closed, SHALL give no track candidate. A track candidate SHALL NOT be joined to other ways, cut at junctions or shortened by generic words, and its way SHALL give no trail candidate of its own.

#### Scenario: Track mapped as an area
- **WHEN** a running track is mapped as a closed way tagged `leisure=track` and `area=yes`
- **THEN** it gives no candidate

#### Scenario: Indoor velodrome
- **WHEN** an extract has a closed way tagged `leisure=track`, `sport=cycling` and `indoor=yes`
- **THEN** it gives no candidate

#### Scenario: Raceway that doesn't close
- **WHEN** a circuit is mapped as three `highway=raceway` ways meeting end to end
- **THEN** none of them gives a candidate

### Requirement: An unnamed track takes its venue's name
A track way without a `name` SHALL take the `name` of the smallest named closed way or multipolygon tagged `leisure=stadium`, `leisure=sports_centre`, `amenity=school`, `amenity=college` or `amenity=university` that holds it, followed by the track's kind ("Track", "Velodrome", "Cycle circuit", "Pump Track", "BMX Track", "Circuit"), unless that name already ends with it. A track with neither SHALL give no candidate.

#### Scenario: Track in a school
- **WHEN** an unnamed `leisure=track` `sport=running` way lies inside a closed way tagged `amenity=school` named "Highland High School"
- **THEN** its candidate is named "Highland High School Track"

#### Scenario: Nowhere named
- **WHEN** an unnamed running track lies in no named venue
- **THEN** it gives no candidate

### Requirement: Track candidates go the way athletes do
A `running` or `cycling` track SHALL give one candidate going counterclockwise, starting at its way's first node. A `pump` or `bmx` track SHALL give one candidate in its drawn direction. A `circuit` SHALL give one candidate in its drawn direction when tagged `oneway=yes`, the reverse when tagged `oneway=-1`, and otherwise one each way, each named with its direction ("Miller East Course (clockwise)"). Every track candidate SHALL be marked one-way.

#### Scenario: Track drawn clockwise
- **WHEN** a running track's way is drawn clockwise
- **THEN** its candidate's line runs counterclockwise from the same first node

#### Scenario: Two-way circuit
- **WHEN** a circuit's way is tagged neither `oneway` nor `oneway=-1`
- **THEN** it gives a clockwise and a counterclockwise candidate, in one segment group

### Requirement: A track candidate holds its type
A track candidate SHALL hold its kind `track` and its track type, and its id SHALL be stable across runs from its way's id, its type and its direction, never meeting a run candidate's id along the same way. Its length SHALL be at least 50 m.

#### Scenario: Tiny pump track
- **WHEN** a closed pump-track way is 40 m long
- **THEN** it gives no candidate

#### Scenario: Rerun
- **WHEN** the extract runs again on the same unchanged running track
- **THEN** it gives the same candidate id
