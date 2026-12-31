# clubs/club-stats

## MODIFIED Requirements

### Requirement: The Stats view's board
The Stats view's leaderboard SHALL show the top three ranks as gold medallions, with no winner's band, and mark the viewer's own row. When the viewer's own place isn't among the rows shown, it SHALL be pinned under them. Each row SHALL open the member's profile.

#### Scenario: Opening a member
- **WHEN** a member taps a row on the board
- **THEN** that member's profile opens

#### Scenario: Podium
- **WHEN** a member opens a board with five members on it
- **THEN** the first three ranks are gold medallions and the other two are plain numbers, all five as rows
