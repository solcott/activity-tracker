# Design

## Context

Every board draws the shared `RankRow` (iOS `RankRow` in `RankBoards.swift`). Four are whole screens on `RankBoardScreen`: a segment's leaderboard, its Mayors, a site's Regulars and a race's board. Three sit inside another page: a club's stats, a club goal's top riders and a race event's results. What is accented, how a value reads and the pinned place's gap are already shared Kotlin (`RankBoardTexts`, `BoardGapTexts`, `SegmentBoardTexts`, `RaceTexts`, the states' getters).

The user chose layout A (the winner's band) over a stepped podium and a finish line on Dec 30, 2026, then turned down its pale amber and brown and chose dusk and gold from five colour directions. Sketches: `.impeccable/mocks/decision/boards-options.html` and `boards-colours.html` (column A2).

## Goals / Non-Goals

**Goals:**
- First place reads as a win before a number is read.
- One band and one medallion for every board, on every platform.
- A board of one, a tie, a long name and the largest text look finished.

**Non-Goals:**
- New ranking data, a query change or splits.
- A celebration or motion when the viewer takes first. The band is still.
- New looks for `LeaderCard`, the activity page's medals or a climbing route's ascents.

## Decisions

### D1. The band takes the first entry's place
The band replaces the first listed row, so no one is listed twice and rank 2 follows. It is an item of the list, not part of the fixed header: it scrolls away and leaves the chips and rows. Items that lead the list today (a race's day line and notices, the Mayors rule, the Regulars' filters) stay above it. *Alternative:* a fixed band. Rejected: it takes a quarter of a phone from the rows.

It shows for the first entry the board returned, also when it shares 1st. The tied row under it keeps its 1 medallion.

### D2. Dusk and gold

| Piece | Light | Dark |
|---|---|---|
| Band | dusk `#2B2140` | dusk `#2A2140` |
| Name | white | white |
| Day line | the header's muted white | the same |
| Figure, crown, "You" tag's fill | gold `#F5B83D` | the same |
| Medallion | gold with `#271900` | the same |

White on dusk is 15.1:1, gold on dusk 8.5:1, `#271900` on gold 9.6:1. All of it exists: dusk is `ShellPalette`'s, and gold is Blaze Amber's dark step, the only one that reads on dusk. The light theme's brown amber stays for likes and medals elsewhere. The band draws in `HeaderColors` with the dusk ground given, so the web uses dusk too, not its sky. The gold and its ink become named colours beside the header's, never literals in a screen.

DESIGN.md says dusk never reaches into a page's content. The band is a named exception, for a board's leader only.

### D3. The band's layout
- **Phone:** the 72dp picture beside the name (titleLarge, semibold) and day line; under them the figure at 56sp, bold, tabular. 16dp at the sides, 20dp above and below, square corners, edge to edge past the list's margin.
- **From 600dp of width:** the list's width with 12dp corners, the figure at the trailing edge on the picture's line.
- **Figure:** one line, shrinking to fit the width. Its text scale is capped at 1.2, since 56sp is already the largest type on the page.
- **Count boards:** the unit follows the figure ("14 efforts"), and the Mayors' crown leads it.
- **iOS:** the same parts in Dynamic Type styles, as a full-bleed list row without separators, with the row's chevron.

### D4. Whole boards get the band, embedded ones don't
A club's stats sit under the club's coloured header, and a club goal's riders and a race's results are groups among others. A second dusk field there would fight the page's own head. They take the medallions for 1 to 3 and keep first place as a row.

### D5. Gaps on rows
Shared Kotlin gives each listed entry a gap in short form ("+0:15", "+1:02:05", tenths on best laps) and its spoken form, from the first loaded entry. A row level with first, and every count board, has none. A race's pinned place keeps "+16:12" and a segment's keeps "51 s behind 1st", so neither repeats the gap under the time. Results on the race's event page show no gaps, since three rows are read at a glance.

The gap takes `RankRow`'s `valueLabel`, which best-lap boards use for "of 18 laps". The laps move to the day line there.

### D6. Accents keep their meaning
`accents(entry)` still says which ranks each board accents, and an accented rank now draws as a medallion. Regulars and Mayors accent only first, which the band holds, so their rows stay plain. `CrownMedallion` goes, as a crowned entry is always first.

## Risks / Trade-offs

- [The first row starts about 130dp lower on a phone] → the band scrolls, and the viewer's own place stays pinned.
- [The band on every board could wear thin] → it is a leader's only, and embedded boards stay quiet.
- [In dark mode dusk is close to the page's ground] → the gold figure and white picture ring carry it. Checked in the first look, before Compose follows.
- [Gold's meaning widens] → it stays the podium's: DESIGN.md's Amber Is Kudos Rule already names podium ranks and the crown, and gains the leader's figure.

## Open Questions

None.
