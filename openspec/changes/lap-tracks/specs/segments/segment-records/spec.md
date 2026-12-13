# Spec Delta

## MODIFIED Requirements

### Requirement: Only valid segments are indexed
The AppView SHALL index a segment only if its line has at least two positions, its length along the line is at least its minimum (50 m for a `track`; otherwise 500 m for `ride` and 200 m for every other group) and at most 50 km, its name is non-empty after trimming, and its sport group and kind are known. A `track`'s line SHALL also end within 25 m of where it starts. It SHALL drop any other segment record, and SHALL compute a segment's length itself rather than trust a length the record states.

#### Scenario: Too short
- **WHEN** an athlete writes a `feed.segment` whose line is 150 m long
- **THEN** the AppView doesn't index it

#### Scenario: Ride under its minimum
- **WHEN** an athlete writes a `ride` segment whose line is 350 m long
- **THEN** the AppView doesn't index it, though a `run` segment of that length would be

#### Scenario: Unknown sport group
- **WHEN** a `feed.segment` names the sport group `skydive`
- **THEN** the AppView doesn't index it

#### Scenario: Unknown kind
- **WHEN** a `feed.segment` names the kind `tunnel`
- **THEN** the AppView doesn't index it

#### Scenario: Short pump track
- **WHEN** the importer publishes a 120 m `ride` segment of kind `track`
- **THEN** the AppView indexes it

#### Scenario: Track that doesn't close
- **WHEN** the importer publishes a `track` whose line ends 300 m from its start
- **THEN** the AppView doesn't index it

### Requirement: Every segment has a kind
A segment SHALL have a kind: `run`, a stretch an athlete travels under their own power or by gravity, `lift`, a ski lift (`segments/segment-lifts`), or `track`, a closed lap track (`segments/lap-tracks`). A record that names no kind SHALL be a `run`. The kind SHALL be served in every segment view, and changing it SHALL recompute the segment's status checks and efforts as a change of sport group does.

#### Scenario: Existing segment
- **WHEN** the AppView indexes a `feed.segment` written before kinds existed
- **THEN** it indexes it as a `run`

#### Scenario: Kind changed
- **WHEN** an importer segment's record is rewritten with its kind changed from `run` to `lift`
- **THEN** the AppView checks it for duplicates among lifts and recomputes its efforts

#### Scenario: Track
- **WHEN** the importer publishes a running track
- **THEN** every view of it gives kind `track`, and it is checked for duplicates only among tracks

## ADDED Requirements

### Requirement: Motor is a sport group
`feed.defs#segmentSport` SHALL know `motor` after `paddle`, for circuits. Motorcycling, karting and car track days SHALL map to `motor`, and no other activity type SHALL. A `motor` segment SHALL be of kind `track`, and the AppView SHALL NOT index one of another kind. `motor` efforts SHALL never be ranked (`segments/lap-tracks`).

#### Scenario: Track day on a circuit
- **WHEN** an athlete's car track day passes a `motor` circuit
- **THEN** it can match the circuit, and never a `ride` or `run` segment it also passes

#### Scenario: Motorcycle commute
- **WHEN** an athlete's motorcycle ride follows a road with ride segments on it
- **THEN** it matches none of them

#### Scenario: Motocross
- **WHEN** an athlete's motocross activity passes a `motor` circuit
- **THEN** it never matches it

#### Scenario: Motor run segment
- **WHEN** the importer publishes a `motor` segment of kind `run`
- **THEN** the AppView doesn't index it
