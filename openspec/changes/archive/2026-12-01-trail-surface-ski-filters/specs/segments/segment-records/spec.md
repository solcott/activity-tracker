# Spec Delta

## MODIFIED Requirements

### Requirement: A segment's sport group decides what can match it
Every segment SHALL have exactly one sport group: `ride`, `run`, `hike`, `ski`, `alpine`, `nordic` or `paddle`. Each activity type SHALL map to at most one sport group, and an activity type without one SHALL never match a segment. E-bike rides SHALL map to `ride` and be marked as e-bike. Lift-served skiing (a `ski` activity that isn't backcountry or indoor) and snowboarding SHALL map to `alpine`. Backcountry skiing SHALL map to `ski`. Cross-country skiing SHALL map to `nordic`.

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
