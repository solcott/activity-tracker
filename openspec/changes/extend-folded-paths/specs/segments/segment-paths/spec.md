## MODIFIED Requirements

### Requirement: A path's view says what it covers for the viewer
A path view SHALL carry the path's URI, name, kind, length, line pieces, source, licence, attribution, its other credits (a path credits pieces from other sources) and trail attributes, as `segments/trail-attributes` serves them. Counting only the segments on it that the viewer could get from a segment search, it SHALL also carry: their sport groups in the app's order, how many segment groups they form, and, for each sport group whose segments on it are all served one-way and that isn't alpine, the way it goes.

#### Scenario: Multi-use trail
- **WHEN** a viewer gets the view of Ann's, which holds ride, run and hike segments in 3 segment groups
- **THEN** it reads Ride, Run, Hike and 3 segment groups

#### Scenario: Proposed segment someone else made
- **WHEN** a path's only segment is proposed by someone else and the viewer has no effort on it
- **THEN** the view lists no sport groups and no segment groups

#### Scenario: One-way downhill trail
- **WHEN** a viewer gets the view of Rush, whose 21 ride segments are all one-way and served with `climb: "downhill"`
- **THEN** it says ride goes one way only, downhill

#### Scenario: One-way for one sport only
- **WHEN** Clarks holds one-way ride segments and two-way run and hike segments
- **THEN** its view says ride goes one way only and says nothing about run or hike

#### Scenario: Path view with attributes
- **WHEN** a viewer gets the view of a path whose record's `trail` holds `surfaces` of 100% `gravel`
- **THEN** the view carries that surface

#### Scenario: Path view with another source's pieces
- **WHEN** a viewer gets the view of Beck Hollow Trail, an OSM path whose third piece is credited to the Forest Service
- **THEN** the view credits OpenStreetMap as its source and lists the Forest Service's credit for piece 3 in its credits

## ADDED Requirements

### Requirement: A path credits pieces from other sources
A `feed.path` record MAY hold credits: each naming one or more of its line pieces by their position in its lines, counted from 0, with the source, licence and optional attribution of those pieces' data. A piece no credit names SHALL be credited to the record's own source, licence and attribution, so a record with no credits reads as before. The AppView SHALL index a path's credits with it, keeping only credits whose pieces are all positions in its lines and that name no piece another credit already names, and dropping any other credit alone, never the path. It SHALL replace them when the path is rewritten and drop them with it.

#### Scenario: Credits indexed
- **WHEN** the segment importer publishes a path of four pieces whose credits name piece 3 as the Forest Service's under its licence
- **THEN** the AppView indexes the path with that credit

#### Scenario: A credit naming a piece the path lacks
- **WHEN** a path of two pieces holds a credit naming piece 5
- **THEN** the AppView indexes the path without that credit

#### Scenario: Old record
- **WHEN** a path record holds no credits
- **THEN** every piece is credited to the record's own source, licence and attribution, as before
