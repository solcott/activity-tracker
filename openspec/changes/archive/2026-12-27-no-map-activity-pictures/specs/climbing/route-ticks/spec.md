## MODIFIED Requirements

### Requirement: An activity's ticks are served with it
`feed.getActivity` SHALL serve, to viewers the Ticks tier admits, each tick with its route's name, grade, grade system, style, crag and status, and whether it is the athlete's first send of that route among the ticks the viewer may see. Timelines SHALL serve for each such activity only the tick count, the hardest send's grade, and each indexed route's grade, grade system and whether it was sent, in the order climbed.

#### Scenario: New send
- **WHEN** a follower opens alice's climb, and her earlier ticks of Breakfast Burrito are all attempts
- **THEN** Breakfast Burrito's flash is marked as a first send

#### Scenario: Earlier send hidden
- **WHEN** an athlete's earlier send of a route is Only me and a follower opens a later climb with a repeat of it
- **THEN** the follower sees the repeat, and whether it is a first send is judged only from ticks they may see

#### Scenario: Climb in a timeline
- **WHEN** a follower's timeline serves alice's climb of three routes
- **THEN** it carries three grades with their results, and no route's name, crag or note

#### Scenario: Ticks hidden in a timeline
- **WHEN** the timeline is served to a viewer her Ticks tier doesn't admit
- **THEN** it carries no count, grade or result for that climb
