# segments/segment-mayors

## MODIFIED Requirements

### Requirement: The Mayors screen is native on iOS
On iOS a segment's Mayors board SHALL be drawn with the system's own list and navigation bar, titled "Mayors of" the segment's name, listing in the shared screen's words the Mayor in the winner's band with a gold crown, then each other entry's plain rank, picture, name, "Reached" with a day ("Mayor · Reached" for the Mayor), and count, opening the athlete's profile; the viewer's own place under "Your place"; and the empty message, page by page following `ui/content-loading`.

#### Scenario: Two entries
- **WHEN** a viewer opens a Mayors board where Bob has 14 efforts and Alice 9
- **THEN** the band shows Bob with a crown read as "Mayor", with "Mayor · Reached" and a day and "14 efforts", and 2 Alice, unaccented, with "Reached" and a day and "9 efforts"

#### Scenario: Opening an athlete on iOS
- **WHEN** the viewer taps Alice's entry
- **THEN** Alice's profile opens, as from the shared screen

#### Scenario: No efforts in the window
- **WHEN** no one has an effort in the chosen window
- **THEN** it reads "No one has an effort here in this period"

### Requirement: The Mayors screen crowns its Mayor
On every platform the Mayors screen SHALL show the entry ranked 1st in the winner's band (`segments/segment-leaderboards`), with a gold crown leading its count. Assistive technology SHALL read the crown as "Mayor". That entry's line SHALL read "Mayor · Reached" with the day it reached its count. Every other entry SHALL show its rank number, unaccented as before, and SHALL NOT be crowned.

#### Scenario: Crowned first entry
- **WHEN** a viewer opens a Mayors board where Bob has 14 efforts, reached on 3 November, Alice 14, reached on 9 November, and Cy 11
- **THEN** the band shows Bob with a crown beside 14, read as "Mayor", and the line "Mayor · Reached Nov 3", and Alice's and Cy's rows show 2 and 3

#### Scenario: No efforts, no crown
- **WHEN** no one has an effort in the chosen window
- **THEN** the screen shows its empty message and no crown

### Requirement: The viewer's crowned row is their own
On the Mayors screen, when the viewer is the Mayor, the band SHALL also mark the entry as their own.

#### Scenario: The viewer is Mayor
- **WHEN** the viewer is ranked 1st
- **THEN** the band shows their name with a "You" tag and the crown, and no place is pinned
