## MODIFIED Requirements

### Requirement: An activity lists the summits and passes it reached
`feed.getActivity` and every activity view SHALL list, in the order reached, the summits and passes whose visits the viewer may see, each with its brief view, its elevation when known and how long into the activity it was reached, and whether it was the athlete's first visit (`feed/activity-highlights`). The Summits and passes card SHALL mark a first visit "First time" in muted text under its line, with no badge. A viewer who may not see a visit SHALL learn nothing of it.

#### Scenario: Viewer may see the visits
- **WHEN** a follower opens a Followers hike that reached a pass and then a summit
- **THEN** its view lists the pass, then the summit, each with the time into the hike

#### Scenario: Map hidden
- **WHEN** a Public hike's Map category is Only me
- **THEN** only the athlete's view lists its summits

#### Scenario: One new, one not
- **WHEN** a hike reaches Mount Olympus for the athlete's first time and Guardsman Pass for the third
- **THEN** the card marks Mount Olympus "First time" and leaves Guardsman Pass unmarked

#### Scenario: Earlier visit is Only me
- **GIVEN** the athlete's earlier visit to Mount Olympus is on an Only me hike
- **WHEN** a follower opens a later Followers hike there
- **THEN** it isn't marked "First time", and nothing says that there was an earlier visit
