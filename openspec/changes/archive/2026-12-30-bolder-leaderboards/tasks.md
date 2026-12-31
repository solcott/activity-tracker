# Tasks

## 1. Shared rules

- [x] 1.1 Add the listed row's gap, short and spoken, to `BoardGapTexts` and the leaderboard's and race board's states; verify under a minute, over a minute, over an hour, tenths on best laps, level with first, a filtered board and none on count boards
- [x] 1.2 Move a best-lap board's laps to its day line; verify one lap and several
- [x] 1.3 Give each board's state what the band says (name, day line, figure and unit, crown, own, spoken line); verify a tie for first, one entry, no entries and the viewer first
- [x] 1.4 Name the band's gold and its ink beside the header colours in Compose and iOS; verify contrast tests at 4.5:1 on dusk and on gold, light and dark
- [x] 1.5 Add samples to `:app-fixtures`: two entries, one entry, tied first, the viewer first, a long name, a time over an hour, a best-lap board

## 2. iPhone, then a look together

- [x] 2.1 Build the band and the medallion in `RankBoards.swift` and use them on the leaderboard, Mayors, Regulars and race views; verify snapshots light, dark and at an accessibility size
- [x] 2.2 Use the medallions in club stats, the club goal and the race's results; verify their snapshots, and that a climbing route's ascents don't change
- [x] 2.3 Run the leaderboard and Mayors on the iPhone simulator, light and dark, with VoiceOver's order read, and show the user before group 3

## 3. Android, desktop and web

- [x] 3.1 Add `WinnerBand` to `:app-common-ui` and let `RankBoardScreen` draw the first entry with it; verify UI tests for the order of rows, a tie, one entry, an empty board, the "You" tag and what a tap opens
- [x] 3.2 Draw accented ranks as medallions and gaps as the value's label in `RankRow`, and remove `CrownMedallion`; verify names still line up and that values stay whole at the largest text size
- [x] 3.3 Lay the band out from 600dp; verify at 400, 610 and 900dp, and the web under its sky heading
- [x] 3.4 Check keyboard focus and the pressed highlight on the band; verify the ring reads on dusk

## 4. Finish

- [x] 4.1 Update DESIGN.md: a "Winner's band" section, rank rows, the leader's figure in the Amber Is Kudos Rule and the dusk exception; verify `impeccable context` reports no stale map
- [x] 4.2 Re-record the changed Android references and iOS snapshots and look at every one
- [x] 4.3 Run the finish review, then the full `check` and `scripts/ios-test.sh`
