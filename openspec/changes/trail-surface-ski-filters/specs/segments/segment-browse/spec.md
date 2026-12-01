# Spec Delta

## MODIFIED Requirements

### Requirement: Browse can be limited to one sport group
The browse screen SHALL offer sport chips All, Ride, Run, Hike, Ski & snowboard and Paddle. Ski & snowboard SHALL browse the `alpine`, `ski` and `nordic` groups together, and a second row under it SHALL narrow them to Resort (`alpine`), Backcountry (`ski`) or Nordic (`nordic`), or All. The choice SHALL apply to the map, the list and name results, which SHALL show only paths and segment groups with a segment of a chosen group, and SHALL be kept while the screen is kept. A row SHALL describe only the chosen group's segments when one group is chosen, and the Trail page SHALL open with that group chosen. Leaving Ski & snowboard SHALL forget the snow choice.

#### Scenario: Only runs
- **WHEN** an athlete chooses the run sport group over a park with ride-only and run trails
- **THEN** only the run trails are drawn and listed

#### Scenario: One group, both directions
- **WHEN** an athlete chooses Ride and Ann's has ride segments in 3 segment groups
- **THEN** the list has one "Ann's" row reading Ride · 3 segments

#### Scenario: Every kind of snow
- **WHEN** an athlete chooses Ski & snowboard over a resort beside nordic loops
- **THEN** the resort's runs and the nordic loops are listed, and Resort, Backcountry and Nordic are offered under the chips

#### Scenario: Nordic only
- **WHEN** that athlete then chooses Nordic
- **THEN** only the nordic loops are listed

## ADDED Requirements

### Requirement: Browse can be limited to a surface
Under All, Ride, Run and Hike the browse screen SHALL offer a second row of Any surface, Paved, Mixed and Unpaved. A trail, road or segment group SHALL be paved when at least 80% of its length of known surface is paved, unpaved when at most 20% is, and mixed otherwise; a path is judged by its own surfaces, else by any of its segments', and a segment group by any of its members'. A row of unknown surface SHALL show only under Any surface. Choosing a surface SHALL hide rows and lines without loading again. Ski & snowboard and Paddle SHALL offer no surface row, and choosing either SHALL clear the surface.

#### Scenario: Paved only
- **WHEN** an athlete chooses Paved over an area with a paved road and dirt trails
- **THEN** only the road is drawn and listed

#### Scenario: Mixed
- **WHEN** a trail is half paved and half dirt
- **THEN** it is listed under Mixed and not under Paved or Unpaved

#### Scenario: Snow has no surface
- **WHEN** an athlete with Paved chosen chooses Ski & snowboard
- **THEN** the surface row is replaced by the snow row and no surface narrows the list
