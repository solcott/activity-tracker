# segments/segment-leaderboards

## ADDED Requirements

### Requirement: A board opens on its leader
A segment's leaderboard, a segment's Mayors board, a site's Regulars board and a race's board SHALL open with a band holding the first entry the board lists, in place of that entry's row: the athlete's picture, their name, the entry's day line, and its time or count as the largest figure on the screen.

#### Scenario: The fastest rider
- **WHEN** a viewer opens a leaderboard Bob leads with 3:50, set on May 31
- **THEN** the band shows Bob's picture, "Bob", "May 31" and 3:50 in gold, and the first row under it is ranked 2

#### Scenario: One entry
- **WHEN** a board lists one athlete
- **THEN** the band shows them and no row follows

#### Scenario: Tied first
- **WHEN** Bob and Carol share 1st at 3:50 and Bob's effort was earlier
- **THEN** the band shows Bob, and Carol's row under it is ranked 1 with a medallion and no gap

#### Scenario: An empty board
- **WHEN** a board lists no one
- **THEN** no band shows, and the empty message does

#### Scenario: Another filter
- **WHEN** a viewer narrows the board to 35–44
- **THEN** the band leaves with the old rows and returns with the 35–44 board's first entry

### Requirement: The winner's band at every size
The band SHALL be drawn on the app's dusk with white words and the figure in gold, the same in light and dark. It SHALL run from edge to edge on a phone, scroll with the rows, and open what the entry's row opens. In a window at least 600dp wide it SHALL keep to the list's width with the figure at the trailing edge, on the picture's line.

The figure SHALL never wrap or be cut off: it SHALL shrink to fit. At large text sizes the name SHALL wrap. A screen reader SHALL read the band as one element with the rank, name, figure and day.

#### Scenario: Phone and wide window
- **WHEN** the same board opens on a phone and in a 1200dp window
- **THEN** the phone's band spans the screen with the time under the name, and the wide one is as wide as the rows with the time at its trailing edge

#### Scenario: Long name at the largest text size
- **WHEN** Erin Castellanos-Whitfield leads and the text is at its largest size
- **THEN** her name wraps and 1:42:18 stays on one line inside the band

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the band of a board Bob leads
- **THEN** it reads the rank, "Bob", the time and the day as one element that opens his activity

### Requirement: Podium ranks are gold medallions
A rank a board accents SHALL show in its row as a medallion: the number in dark ink on a filled gold circle, the same in light and dark. Every other rank SHALL be a plain number, on the same centre line.

#### Scenario: Second, third and fourth
- **WHEN** a leaderboard lists four athletes
- **THEN** ranks 2 and 3 are gold medallions and 4 is a plain number

### Requirement: Rows say how far behind first they are
On a board ranked by time, each row whose time is behind the first entry's SHALL show the gap under its time, in the muted ink, as "+0:15", or to the tenth on a best-lap board ("+3.4"). The gap SHALL be to the first entry of the board as filtered. A screen reader SHALL hear it in words ("15 s behind 1st"). The pinned place's own line SHALL stay as it is, and SHALL NOT repeat the gap under the time.

#### Scenario: Behind first
- **WHEN** the leader's time is 3:50 and Alice's 4:05
- **THEN** Alice's row reads 4:05 over "+0:15"

#### Scenario: An hour behind
- **WHEN** a time is 1 h 2 min 5 s behind the leader's
- **THEN** its row reads "+1:02:05"

#### Scenario: Level with first
- **WHEN** an athlete's time equals the leader's
- **THEN** their row shows no gap

## MODIFIED Requirements

### Requirement: The leaderboard screen is native on iOS
On iOS a segment's leaderboard SHALL be drawn with the system's own list, segmented control, menus and navigation bar, titled with the segment's name, and SHALL list what the shared screen lists, in the same words: the winner's band, then each other entry's rank, the athlete's picture and name, the day of the effort and its time over its gap to first, opening the activity, the viewer's own place pinned as the shared screen pins it, and the empty message. It SHALL load page by page following `ui/content-loading`.

#### Scenario: Three entries
- **WHEN** a viewer opens a leaderboard where Bob rode it in 3:50, Alice in 4:05 and Carol in 4:22
- **THEN** the band shows Bob and 3:50, and under it are 2 Alice 4:05 and 3 Carol 4:22 with gold medallions, each with the day of the effort

#### Scenario: Opening an entry
- **WHEN** the viewer taps the band
- **THEN** the activity his effort came from opens, as from the shared screen

#### Scenario: Own place pinned on iOS
- **WHEN** a viewer ranked 140th opens the leaderboard
- **THEN** their own entry shows under "Your place" in a bar at the bottom of the screen, with their gap to first

#### Scenario: An empty board
- **WHEN** no one the viewer may see has an effort for the chosen filters
- **THEN** it reads "No one is on this leaderboard yet"

### Requirement: A ranked board's rows line up
Each row under the winner's band of a segment's leaderboard, a segment's Mayors board and a dive site's Regulars board SHALL show, in order, the rank in a column of one width, the athlete's picture, their name with the row's date under it, and the row's value (a time or a count) at the trailing edge, heavier than the name and in figures of equal width. At the largest text sizes the name SHALL wrap while the value stays whole.

#### Scenario: Times line up
- **WHEN** a leaderboard lists 4:05, 4:22 and 12:22 under the band
- **THEN** the three times end at the same trailing edge, each digit taking the same width

#### Scenario: Long name at a large text size
- **WHEN** an athlete with a long name is listed at the largest text size
- **THEN** their name wraps onto a second line and their time stays whole at the trailing edge

### Requirement: A ranked board's rows keep each platform's marks
Which ranks a ranked board accents SHALL stay as each board defines them. On iOS a row, and the winner's band, SHALL end with a disclosure chevron; Android, desktop and web SHALL show none.

#### Scenario: Chevron on iOS only
- **WHEN** the same leaderboard is opened on iOS and on Android
- **THEN** the band and each row end with a chevron on iOS, and neither does on Android

### Requirement: A ranked board marks the viewer's own row
Wherever the viewer's own entry shows on a ranked board, among the loaded rows or in the pinned bar, it SHALL be marked as theirs. In the winner's band the mark SHALL be a "You" tag beside the name, and the band SHALL keep its colour.

#### Scenario: Own row among those loaded
- **WHEN** the viewer is ranked 2nd and the first page is shown
- **THEN** their row is marked as theirs and no "Your place" bar shows

#### Scenario: The viewer leads
- **WHEN** the viewer is ranked 1st
- **THEN** the band shows their name with a "You" tag on the same dusk ground, and no "Your place" bar shows

### Requirement: The best-lap board on screen
A ranked track's leaderboard screen SHALL be titled "Best laps", show each entry's best lap to the tenth ("52.8", "2:58.1") with the session's laps after the day ("May 31 · 18 laps") and the gap to first under each lap but the leader's, both in the muted ink, and give the pinned place's gap behind first to the tenth ("3.4 s behind 1st", "1:05.2 behind 1st"). The native leaderboard SHALL show the same.

#### Scenario: Kart-length laps
- **WHEN** a viewer opens a ranked cycle circuit's board led by a 2:58.1 lap from an 18-lap session
- **THEN** the band reads "2:58.1" with "18 laps" after its day, under the title "Best laps"

#### Scenario: Gap in tenths
- **WHEN** the viewer's best lap is 3:01.5 and the leader's 2:58.1
- **THEN** the pinned bar reads "3.4 s behind 1st"
