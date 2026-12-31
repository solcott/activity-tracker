# Bolder leaderboards

## Why

A leaderboard is where an athlete finds out they won, and today first place looks like sixth: the same row, the same small time, with only the rank number in amber. Seven boards draw from the same row: segment leaderboards, Mayors, dive site Regulars, races, a race event's results, club stats and club goals. One change lifts them all.

## What Changes

- The full boards (segment leaderboards, Mayors, Regulars and races) open with the winner's band: first place on the app's dusk violet, with their picture, name, and their time or count in large gold type.
- Second and third show their rank on a gold medallion. Boards inside another page (club stats, a club goal's top riders, a race event's results) use medallions for all three places and no band.
- On boards ranked by time, every row says how far it is behind first.
- A viewer in first place is marked "You" in the band. The pinned Your place bar stays as it is.
- A Mayors board still has one Mayor and one crown, now in the band. A Regulars board has a leader and no crown.
- A best-lap board moves the lap count beside the day, so the gap can sit under the lap.

Out of scope: how efforts are ranked, what a viewer may see, the filter chips, the leader block on segment, trail and site pages, a climbing route's ascents (rows without ranks), and every other use of amber.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `segments/segment-leaderboards`: the winner's band, medallions and gaps, which the other boards follow, and the best-lap board
- `segments/segment-mayors`: the Mayor leading the board
- `segments/race-boards`: the race board's podium and gaps
- `clubs/race-events`: the top three on a race's Results
- `sites/site-regulars`: the Regulars board's leading entry
- `goals/club-goals`: the goal's board
- `clubs/club-stats`: the club's board

## Impact

- **Shared:** `RankBoards` and `RankBoardTexts` (the band's entry, gaps to first for listed rows).
- **Compose:** `RankRow` and `RankBoardScreen` in `:app-common-ui` and a new `WinnerBand`, used by the leaderboard, Mayors, Regulars, race board, club stats and club goal screens.
- **iOS:** `RankBoards.swift` and the views that use it.
- **Design:** a "Winner's band" section in DESIGN.md, and a named exception to dusk staying outside a page's content.
- No lexicon, AppView, database or permission change: gaps come from the entries already loaded.
