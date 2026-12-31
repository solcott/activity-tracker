# sites/site-regulars Specification

## Purpose

The Regulars board of a dive site: which athletes have dived it most, counted from visits the viewer may see.

## Requirements

### Requirement: Only active sites have Regulars
`feed.getSiteRegulars` SHALL return a board only while the site is `active`, and no entries otherwise. A site that isn't indexed or isn't served SHALL be `NotFound`.

#### Scenario: Proposed site
- **WHEN** a viewer asks for the Regulars of a proposed site
- **THEN** the AppView returns no entries

### Requirement: Regulars count visits the viewer may see
A board SHALL count, per athlete, their visits to the site in the window that the viewer may see under the effort rule (`segments/segment-efforts`), labels included, leaving out athletes who chose not to appear on leaderboards and activities excluded from leaderboards. It SHALL order athletes by count, most first, the athlete who reached their count on an earlier date first, with equal counts reached on one date sharing a rank.

#### Scenario: Hidden athlete
- **WHEN** an athlete with the most dives at a site has chosen not to appear on leaderboards
- **THEN** the board leaves them out, to everyone, themselves included

#### Scenario: Hidden by a label
- **WHEN** one of bob's three dives at a site carries `!hide`
- **THEN** another viewer sees bob with a count of two, and bob sees three

#### Scenario: Private dives
- **WHEN** bob has six visits, four from Only me dives
- **THEN** another viewer sees bob with a count of two

### Requirement: Regulars boards take a window and scope
A board SHALL cover all time by default, or this or last calendar year, by the dive's local date. It SHALL cover everyone, or only the viewer and the athletes they effectively follow; asking for the latter signed out SHALL be refused. It SHALL be paged, at most 100 entries, with a cursor, ranks counting the whole board, and include the signed-in viewer's own entry.

#### Scenario: Following scope
- **WHEN** a signed-in viewer asks for this year's following board
- **THEN** it lists only them and those they effectively follow who dived the site this year

### Requirement: The site screen shows its Regulars
The screen of an `active` site SHALL show its top regular for all time with their count, and open the full board, where the viewer chooses window and scope and more pages load as they scroll.

#### Scenario: Opening the board
- **WHEN** a viewer taps the top regular on an active site
- **THEN** the Regulars screen opens on all time, everyone

### Requirement: The Regulars screen is native on iOS
On iOS a site's Regulars board SHALL be drawn with the system's own list and bar, titled "Regulars of" the site's name, with the scope as a segmented choice and the window (All time, This year, Last year) as a menu, listing in the shared screen's words the top regular in the winner's band, without a crown, then each other diver's plain rank, picture, name, "Reached" with a day, and dives, opening their profile; the viewer's place under "Your place"; and the empty message, paged per `ui/content-loading`.

#### Scenario: A regular
- **WHEN** a viewer opens a site's Regulars where Bob has 3 dives
- **THEN** the band shows Bob and "3 dives" with "Reached" and the day he reached them

#### Scenario: Choosing last year
- **WHEN** a viewer on the all-time board chooses Last year from the window menu
- **THEN** the all-time entries leave the screen, and last year's board shows from its first page once it answers

#### Scenario: No dives in the window
- **WHEN** no one has dived the site in the chosen window
- **THEN** it reads "No one has dived here in this period"

### Requirement: The Regulars screen pins the viewer's place
While the viewer is on a site's Regulars board but not among the entries loaded, their entry SHALL show in a bar fixed to the bottom of the screen under "Your place", which stays while the list scrolls, and the list SHALL leave room so the bar never covers its last row. The bar SHALL add no gap line. A viewer not on the board SHALL see no bar.

#### Scenario: Far down the Regulars
- **WHEN** a viewer ranked 40th opens a site's Regulars
- **THEN** a bar at the bottom shows their row, with no line about the leader

#### Scenario: Among the first page
- **WHEN** the viewer is ranked 3rd
- **THEN** their row in the list is marked as theirs and no bar shows

### Requirement: Regulars and visits narrow to a sport
`feed.getSiteRegulars` and `feed.getSiteVisits` SHALL accept an optional sport. Given one, they SHALL count and list only visits from activities of that sport, under the same rules as without it. An unknown sport SHALL match nothing.

#### Scenario: Lap swimmers at a rec centre
- **WHEN** a viewer asks for the Regulars of a venue with pool swims and hockey games, with sport `swim`
- **THEN** the board ranks only athletes' visible swims there

#### Scenario: No sport given
- **WHEN** a viewer asks for a site's Regulars without a sport
- **THEN** the board counts every sport's visits, as before
