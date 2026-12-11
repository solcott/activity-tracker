# Spec Delta

## MODIFIED Requirements

### Requirement: Goal kinds
An athlete SHALL be able to set goals of these kinds:
- **volume**: a total of distance, moving time or elevation gain over a period, for chosen sports or every sport;
- **sessions**: a number of activities over a period, for chosen sports or every sport;
- **event**: a named, dated race or trip, with an optional distance and an optional target time;
- **mark**: a best to reach, on a segment, in FTP or over a standard distance (`goals/goal-marks`).
The kind SHALL be an open value. A client SHALL list a goal of a kind it doesn't know as "A goal from a newer version", with no progress, and SHALL NOT change or drop it.

#### Scenario: A kind from a newer client
- **WHEN** the athlete's Goals page is served a goal of a kind this client doesn't know
- **THEN** it lists "A goal from a newer version" with no progress, and leaves the record unchanged

#### Scenario: Weekly distance
- **WHEN** the athlete sets "Run 40 km a week"
- **THEN** the goal is a volume goal for running, measuring distance, repeating every week, with a target of 40,000 metres

#### Scenario: A race
- **WHEN** the athlete adds Salt Lake Marathon on May 3 with a target of 3:30:00
- **THEN** the goal is an event goal with that name, date, a distance of 42,195 metres and a target time of 12,600 seconds

#### Scenario: An FTP
- **WHEN** the athlete sets "FTP 260 W"
- **THEN** the goal is a mark goal for FTP with a target of 260 watts

### Requirement: Periods and targets
A volume or sessions goal SHALL either repeat every week, month or year, or cover one span with a start and an end date. A mark goal SHALL cover one span from its start, ending on its date to reach it by when it has one. Targets SHALL be whole numbers in metres, seconds, sessions or watts. Changing a goal's target SHALL apply from the current period on, and past periods SHALL keep the target they had; changing a mark's target SHALL judge the whole mark against the new target.

#### Scenario: Raising a weekly target
- **WHEN** the athlete changes "Run 40 km a week" to 50 km in the week of Dec 7
- **THEN** that week and later ones count against 50 km, and the weeks before keep 40 km in its history

#### Scenario: Lowering a mark's target
- **WHEN** the athlete's best is 4:05 and they change "Ridge Trail under 4:00" to under 4:10
- **THEN** the goal is met by the 4:05 effort
