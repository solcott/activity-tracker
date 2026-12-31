# segments/race-boards

## MODIFIED Requirements

### Requirement: The race board screen
The race board SHALL be drawn like the segment leaderboard: the winner's band, then ranked rows with the avatar, name and time over the gap to first, each opening the racer's activity; the filter chips in one row; the viewer's own place pinned with the gap to first; and a muted line saying only racers who chose it, and only what the viewer may see, are listed.

#### Scenario: Pinned place
- **WHEN** a viewer listed 12th opens the board
- **THEN** their row is pinned at the bottom with "+16:12"

#### Scenario: The winner
- **WHEN** a viewer opens the board of a race Bob won in 1:42:18, with Carol second in 1:46:42
- **THEN** the band shows Bob and 1:42:18, and Carol's row reads 1:46:42 over "+4:24"

#### Scenario: A viewer who isn't shown
- **WHEN** a viewer with a finish isn't on the results
- **THEN** the notice saying so shows above the band
