# Spec Delta

## MODIFIED Requirements

### Requirement: An activity card's words and figures follow its picture
Under its picture an activity card SHALL show, in order:
1. the author line (An activity card's author line);
2. a moderation notice its labels call for;
3. the sport icon and title;
4. a dive's site;
5. the description, cut to two lines;
6. three figures, each value over its label, chosen per sport as `feed/activity-stats` says;
7. the goals it met (`goals/goal-met-marks`), on one line with a flag icon, in ink: the mark's words for one ("Weekly distance goal met"), and a count for more ("2 goals met");
8. the owner's locks;
9. the card's preview below the figures when the picture didn't take it (a run's splits with a route, a ski day's first runs);
10. the action row.

#### Scenario: Order on the card
- **WHEN** bob's feed shows alice's titled public ride with a route, done with carol
- **THEN** her card shows the mosaic, then "Alice Moreno · Today at 7:12 AM · with Carol", the ride icon and title, then distance, time and elevation, then the action row

#### Scenario: Run with splits and a route
- **WHEN** a card shows a run with a route and laps
- **THEN** the route heads the card and its splits sparkline shows under the figures

#### Scenario: A run that met a goal
- **WHEN** bob's feed shows alice's run that met her weekly distance goal
- **THEN** "Weekly distance goal met" shows under its figures with a flag, in ink and never amber

#### Scenario: A run that met two goals
- **WHEN** a card's run met a weekly distance goal and a weekly sessions goal
- **THEN** the line under its figures reads "2 goals met"
