## MODIFIED Requirements

### Requirement: The panel's story
The panel's story line SHALL name, in order, its PRs over distances ("5 km PR in 21:40" for one, "10 km, 5 km and 1 mile PRs" for more, longest first, `feed/activity-highlights`), a new hardest send ("New hardest send"), the segment PRs it holds ("2 segment PRs", `segments/personal-marks`), its top 3 leaderboard places ("2nd on Rattler" for one, "2 top 3 places" for more), its first visits to summits and passes ("First time on Mount Olympus" for one, "First time on 2 summits and passes" for more), the segments it has efforts on ("4 segments"), who it was with ("with Bob", or "with Bob and 2 others"), and each goal it met ("Weekly distance goal met", `goals/goal-met-marks`) with a flag icon. An item with nothing to name SHALL be left out, and with no items there SHALL be no story line. Records SHALL have a trophy icon and first visits a summit icon. Tapping segment PRs, places or segments SHALL scroll to the segment efforts, tapping a new hardest send to the Routes card, tapping first visits to the Summits and passes card, and tapping who it was with SHALL scroll to Together with; a distance PR and a met goal SHALL NOT be tappable. A place's medal SHALL be amber, and every other item, PRs and met goals included, in the page's ink.

#### Scenario: A ride with PRs and a partner
- **WHEN** a ride with efforts on four segments, two of them PRs, and one partner, Bob, is opened
- **THEN** the story reads "2 segment PRs", "4 segments" and "with Bob"

#### Scenario: Nothing special
- **WHEN** a solo run with no segment efforts is opened
- **THEN** the panel has no story line

#### Scenario: Jumping to segments
- **WHEN** the viewer taps "4 segments" in the story
- **THEN** the page scrolls to its segment efforts

#### Scenario: A run that met a goal
- **WHEN** a viewer opens a run with one PR that met its athlete's weekly distance goal
- **THEN** the story reads "1 segment PR" with a trophy, then a flag and "Weekly distance goal met" in ink

#### Scenario: A podium place
- **WHEN** a ride's effort on Rattler is a PR and 2nd on the leaderboard the viewer sees
- **THEN** the story reads "1 segment PR" with a trophy in ink, "2nd on Rattler" with an amber medal, then its segments

#### Scenario: Only first times
- **WHEN** a ride's seven efforts are all first times
- **THEN** the story reads "7 segments" and names no PRs

#### Scenario: A run with distance PRs
- **WHEN** a run with PRs over 10 km, 5 km and 1 mile and on two segments is opened
- **THEN** the story starts "10 km, 5 km and 1 mile PRs", then "2 segment PRs", each with a trophy in ink

#### Scenario: A first summit
- **WHEN** a hike that is a first visit to Mount Olympus is opened
- **THEN** the story reads "First time on Mount Olympus" with a summit icon, and tapping it scrolls to the Summits and passes card

#### Scenario: A hardest send
- **WHEN** a climb with a new hardest send is opened
- **THEN** the story reads "New hardest send" with a trophy, and tapping it scrolls to the Routes card
