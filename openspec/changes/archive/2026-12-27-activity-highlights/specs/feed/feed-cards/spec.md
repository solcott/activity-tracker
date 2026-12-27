## MODIFIED Requirements

### Requirement: An activity card's words and figures follow its picture
Under its picture an activity card SHALL show, in order:
1. the author line (An activity card's author line);
2. a moderation notice its labels call for;
3. the sport icon and title;
4. a dive's site;
5. the description, cut to two lines;
6. three figures, each value over its label, chosen per sport as `feed/activity-stats` says;
7. its highlights (The highlight line);
8. the goals it met (`goals/goal-met-marks`), on one line with a flag icon, in ink: the mark's words for one ("Weekly distance goal met"), and a count for more ("2 goals met");
9. the owner's locks;
10. the card's preview below the figures when the picture didn't take it (a run's splits with a route, a ski day's first runs);
11. the action row.

#### Scenario: Order on the card
- **WHEN** bob's feed shows alice's titled public ride with a route, done with carol
- **THEN** her card shows the mosaic, then "Alice Moreno · 7:12 AM · with Carol" under Today, the ride icon and title, then distance, time and elevation, then the action row

#### Scenario: Run with splits and a route
- **WHEN** a card shows a run with a route and laps
- **THEN** the route heads the card and its splits sparkline shows under the figures

#### Scenario: A run that met a goal
- **WHEN** bob's feed shows alice's run that met her weekly distance goal
- **THEN** "Weekly distance goal met" shows under its figures with a flag, in ink and never amber

#### Scenario: A run that met two goals
- **WHEN** a card's run met a weekly distance goal and a weekly sessions goal
- **THEN** the line under its figures reads "2 goals met"

#### Scenario: A PR and a goal
- **WHEN** a card's run is a PR over 5 km and met a weekly distance goal
- **THEN** the 5 km PR shows under its figures, and "Weekly distance goal met" with its flag on the line under that

#### Scenario: A PR on a run with splits
- **WHEN** a card's run has a route, a splits preview and a PR over 5 km
- **THEN** the 5 km PR shows directly under its figures, and the splits after it, below their hairline

## ADDED Requirements

### Requirement: The highlight line
An activity card SHALL show at most one line of highlights (`feed/activity-highlights`): the one that leads for the viewer, then in muted ink how many more there are that the line doesn't name ("3 more"). With none, it SHALL show no line and leave no gap. The line SHALL NOT be tappable apart from the card.

#### Scenario: Fast run
- **WHEN** bob's feed shows alice's run with PRs over 5 km in 21:40 and 1 mile, and on two segments
- **THEN** the line reads "PR", "5 km in 21:40" and "3 more"

#### Scenario: Segment PRs and a first visit
- **WHEN** a card's ride has three segment PRs and a first visit to a pass
- **THEN** the line reads "PR", "3 segments" and "1 more"

#### Scenario: Card with an effort picture
- **WHEN** a climb's card opens with a picture instead of a map and holds a new hardest send
- **THEN** "New hardest send" shows under its figures, in the same place as on a card with a map

### Requirement: A record leads the line with a badge
A record on the highlight line SHALL lead with the solid ink badge and trophy a segment PR has on the activity page: "PR" then "5 km in 21:40", "PR" then a lone segment's name or "3 segments", or "New hardest send". A first visit SHALL show a summit icon and "First time on Mount Olympus" with no badge. Nothing on the line SHALL be amber.

#### Scenario: One segment PR
- **WHEN** a card's ride has one PR, on Rattler, and nothing else
- **THEN** the line reads "PR" and "Rattler"

#### Scenario: First summit
- **WHEN** a card's hike is a first visit to Mount Olympus
- **THEN** the line reads "First time on Mount Olympus" with a summit icon and no badge

### Requirement: The highlight line reads whole
A long name on the highlight line SHALL wrap and never be cut off, and a screen reader SHALL read the line as one phrase.

#### Scenario: Large text
- **WHEN** the largest text size is set and the segment's name is long
- **THEN** the badge stands above the name, and the whole name shows

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the line "PR", "5 km in 21:40", "3 more"
- **THEN** it reads one phrase, "5 km PR in 21:40, 3 more"
