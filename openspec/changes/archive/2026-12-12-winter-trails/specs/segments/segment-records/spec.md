# Spec Delta

## MODIFIED Requirements

### Requirement: A segment's sport group decides what can match it
Every segment SHALL have exactly one sport group, one of the known values of `feed.defs#segmentSport`. Each activity type SHALL map to at most one sport group, and an activity type without one SHALL never match a segment. E-bike rides SHALL map to `ride` and be marked as e-bike. Lift-served skiing (a `ski` activity that isn't backcountry or indoor) and snowboarding SHALL map to `alpine`. Backcountry skiing SHALL map to `ski`. Cross-country skiing SHALL map to `nordic`.

#### Scenario: Trail run on a run segment
- **WHEN** an athlete's trail run passes a `run` segment
- **THEN** it can match the segment

#### Scenario: Ride on a run segment
- **WHEN** an athlete's road ride passes a `run` segment
- **THEN** it never matches the segment

#### Scenario: Skate ski on a nordic loop
- **WHEN** an athlete's cross-country ski passes a `nordic` segment
- **THEN** it can match the segment, and never a `ski` segment it also passes

#### Scenario: Indoor activity
- **WHEN** an activity type is indoor, such as a treadmill run or an indoor ride
- **THEN** it has no sport group and matches no segment

#### Scenario: E-bike ride
- **WHEN** an athlete's e-mountain-bike ride passes a `ride` segment
- **THEN** it can match the segment, and its effort is marked as e-bike

#### Scenario: Resort ski day
- **WHEN** an athlete's resort ski day or snowboard day passes an `alpine` segment
- **THEN** it can match the segment

#### Scenario: Backcountry ski on a piste
- **WHEN** an athlete's backcountry ski tour passes an `alpine` segment
- **THEN** it never matches the segment, and can match `ski` segments

## ADDED Requirements

### Requirement: Snowmobile and sled are sport groups
`feed.defs#segmentSport` SHALL know `sled` and `snowmobile` beside `ride`, `run`, `hike`, `ski`, `alpine`, `nordic` and `paddle`. Snowmobiling SHALL map to `snowmobile`, and snowshoeing to `hike`. No activity type SHALL map to `sled`.

#### Scenario: Snowmobile ride on a corridor
- **WHEN** an athlete's snowmobile ride passes a `snowmobile` segment and a `hike` segment on the same line
- **THEN** it can match the `snowmobile` segment, and never the `hike` one

#### Scenario: Snowshoe on a snowshoe route
- **WHEN** an athlete's snowshoe outing passes a `hike` segment marked as a snowshoe route
- **THEN** it can match the segment

#### Scenario: Nothing matches a sled run
- **WHEN** an athlete's walk passes a `sled` segment
- **THEN** it never matches the segment
