# Spec Delta

## MODIFIED Requirements

### Requirement: The panel's story
The panel's story line SHALL name, in order, the segment PRs the activity holds ("2 PRs", `segments/personal-marks`), its top 3 leaderboard places ("2nd on Rattler" for one, "2 top 3 places" for more), the segments it has efforts on ("4 segments"), who it was with ("with Bob", or "with Bob and 2 others"), and each goal it met ("Weekly distance goal met", `goals/goal-met-marks`) with a flag icon. An item with nothing to name SHALL be left out, and with no items there SHALL be no story line. Tapping PRs, places or segments SHALL scroll to the segment efforts, and tapping who it was with SHALL scroll to Together with; a met goal SHALL NOT be tappable. A place's medal SHALL be amber, and every other item, PRs and met goals included, in the page's ink.

#### Scenario: A ride with PRs and a partner
- **WHEN** a ride with efforts on four segments, two of them PRs, and one partner, Bob, is opened
- **THEN** the story reads "2 PRs", "4 segments" and "with Bob"

#### Scenario: Nothing special
- **WHEN** a solo run with no segment efforts is opened
- **THEN** the panel has no story line

#### Scenario: Jumping to segments
- **WHEN** the viewer taps "4 segments" in the story
- **THEN** the page scrolls to its segment efforts

#### Scenario: A run that met a goal
- **WHEN** a viewer opens a run with one PR that met its athlete's weekly distance goal
- **THEN** the story reads "1 PR" with a trophy, then a flag and "Weekly distance goal met" in ink

#### Scenario: A podium place
- **WHEN** a ride's effort on Rattler is a PR and 2nd on the leaderboard the viewer sees
- **THEN** the story reads "1 PR" with a trophy in ink, "2nd on Rattler" with an amber medal, then its segments

#### Scenario: Only first times
- **WHEN** a ride's seven efforts are all first times
- **THEN** the story reads "7 segments" and names no PRs
