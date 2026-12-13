# Spec Delta

## MODIFIED Requirements

### Requirement: Difficulty rows fit the segment's sport group
On the Segment page, only the difficulty scales that fit the segment's sport group SHALL be shown: hiking for `run` and `hike`; the MTB scales and IMBA for `ride`; piste difficulty for `alpine` and `sled`; grooming for `ski` and `alpine`. Trail class and difficulty are shown for every group. The Trail page SHALL show every scale it has.

#### Scenario: Ride segment with mixed data
- **WHEN** a `ride` segment's `trail` holds 70% `paved` and 30% `gravel`, `mtbScale: 2`, `sacScale: hiking` and `dog: leashed`
- **THEN** its Trail details read "70% paved · 30% gravel", "MTB: Intermediate: roots, rocks and small steps" and "Dogs on leash", and no hiking difficulty

#### Scenario: Sled run
- **WHEN** a `sled` segment's `trail` holds `pisteDifficulty: easy`
- **THEN** its Difficulty card reads "Piste: Easy"

## ADDED Requirements

### Requirement: Trail attributes mark snowshoe routes
`feed.defs#trailAttributes` SHALL hold an optional `snowshoe`, `true` when the trail is a marked snowshoe route. The AppView SHALL serve it only for the importer's records, as every attribute.

#### Scenario: Snowshoe route
- **WHEN** an importer segment's `trail` holds `snowshoe: true`
- **THEN** its view carries `snowshoe: true`

#### Scenario: An athlete's segment
- **WHEN** an athlete's own segment record holds `snowshoe: true`
- **THEN** its view carries no trail attributes

### Requirement: OSM snowshoe tags map to the snowshoe mark
The importer SHALL give a way `snowshoe` when it is tagged `piste:type=hike` or `snowshoe=designated`. When combined over a line, `snowshoe` SHALL be included when the ways that give it cover at least 25% of the line, as other attributes are.

#### Scenario: Snowshoe piste on a summer trail
- **WHEN** a named `highway=path` is also tagged `piste:type=hike`
- **THEN** its `hike` candidates hold `snowshoe: true` and no season added for it

#### Scenario: Short snowshoe stretch
- **WHEN** 200 m of a 3 km hike candidate is tagged `snowshoe=designated`
- **THEN** its attributes hold no `snowshoe`

### Requirement: Winter-only candidates carry the winter season
When its ways give no season of their own, the importer SHALL give `seasons: [winter]` to every `snowmobile` and `sled` candidate, and to a `hike` candidate whose every way is a snowshoe route with no `highway` tag. It SHALL add no season to candidates of other groups along the same ways.

#### Scenario: Snowmobile segment on a summer trail
- **WHEN** a `snowmobile=designated` track named Beaver Creek Trail gives `ride`, `hike` and `snowmobile` candidates and carries no season tags
- **THEN** the `snowmobile` candidates hold `seasons: [winter]`, and the `ride` and `hike` candidates hold no season

#### Scenario: Snowshoe-only loop
- **WHEN** a named way tagged `piste:type=hike` with no `highway` gives a `hike` candidate
- **THEN** it holds `snowshoe: true` and `seasons: [winter]`

#### Scenario: A mapped season wins
- **WHEN** a sled run's way is tagged `seasonal=winter;spring`
- **THEN** its `sled` candidates hold `seasons: [winter, spring]`

### Requirement: The Trail details show a snowshoe route
The Trail details rows SHALL include, in the Access & season card, **Use:** "Snowshoe route" when `snowshoe` is true.

#### Scenario: Snowshoe route unfolded
- **WHEN** an athlete unfolds the Trail details of a trail whose `trail` holds `snowshoe: true` and `seasons: [winter]`
- **THEN** the Access & season card reads "Snowshoe route" and "Winter only"
