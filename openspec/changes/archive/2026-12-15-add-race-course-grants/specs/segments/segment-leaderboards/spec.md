## MODIFIED Requirements

### Requirement: A segment board's choices are one row of chips
The leaderboard and the Mayors screen SHALL show every choice as its own menu chip in one row fixed under the screen's bar, which scrolls sideways when it doesn't fit and never wraps, in this order: the date range, the scope (Everyone, Following), the board's type only when two or more types are listed, then the age group, the weight class and the gender, then, on a raced segment's leaderboard only, race efforts, which instead leads the row while it hides race efforts, the row scrolled back to its start so it shows on a phone. The first row of the board SHALL start directly under the chip row.

#### Scenario: Narrow screen
- **WHEN** the chips don't fit across the screen
- **THEN** the row scrolls sideways and the board's first row stays where it was

#### Scenario: One type
- **WHEN** the segment lists only the `ride` board
- **THEN** no type chip or label shows

#### Scenario: Raced segment
- **WHEN** a viewer opens the leaderboard of a segment on a granted race's course
- **THEN** the last chip reads "Race efforts shown"

#### Scenario: Race efforts hidden on a phone
- **WHEN** a viewer on a phone scrolls the chip row to its end and hides race efforts
- **THEN** the row starts with the "Race efforts hidden" chip, in view

## ADDED Requirements

### Requirement: Race efforts count on every board
An effort SHALL be a race effort when its segment is on the course of a race whose course grant an operator approved and hasn't revoked, the race isn't cancelled, and the effort started inside the race window. Race efforts SHALL count on every board as any effort does: leaderboards, activity ranks, trail leaders, Mayors, Regulars and the race board.

#### Scenario: Race day counts
- **WHEN** Maya sets the fastest Clark's time during Corner Canyon Classic
- **THEN** Clark's leaderboard ranks her first with that time, and the race board lists her race time

#### Scenario: Grant revoked
- **WHEN** an operator revokes the race's grant
- **THEN** its efforts are no longer race efforts and show unmarked

#### Scenario: No grant
- **WHEN** a race with no approved course grant runs on Clark's
- **THEN** none of its efforts is a race effort

### Requirement: A viewer can hide race efforts on a raced segment's leaderboard
A segment's leaderboard SHALL offer a race efforts chip, "Race efforts shown" by default or "Race efforts hidden", marked while hidden, only when the segment has been on a granted race's course. Hidden, the board SHALL rank each athlete by their fastest effort that isn't a race effort, with ranks, the viewer's own place and the board's types counted without race efforts. The choice SHALL be kept with the board's other choices while the screen is open, and start shown each time it opens.

#### Scenario: Hiding
- **WHEN** a viewer hides race efforts on Clark's, where Maya's race effort leads and her best other effort would place 4th
- **THEN** the board shows Maya 4th and the athletes ahead of her move up

#### Scenario: Ordinary segment
- **WHEN** a viewer opens the leaderboard of a segment no granted race has used
- **THEN** no race efforts chip shows

#### Scenario: Opened again
- **WHEN** a viewer who hid race efforts leaves the leaderboard and opens it again
- **THEN** race efforts are shown

### Requirement: Race efforts are marked on the leaderboard
A leaderboard row whose effort is a race effort SHALL carry a Race mark after its date, naming no race. The mark and the hidden board SHALL treat an effort as a race effort only for viewers who may see its activity's start time; for others it SHALL be an ordinary effort, unmarked and kept when race efforts are hidden.

#### Scenario: Marked
- **WHEN** a viewer sees Maya's race effort on Clark's leaderboard
- **THEN** its row shows the Race mark, and not the race's name

#### Scenario: Start time hidden
- **WHEN** an athlete's race effort is on a Public ride whose Start time is Only me
- **THEN** other viewers see it unmarked, and it stays on their board when they hide race efforts

### Requirement: The race efforts chip is native on iOS
The iOS leaderboard SHALL offer the race efforts chip in its board menu row and the Race mark on rows, from the same states and texts as Compose.

#### Scenario: Same chip
- **WHEN** a viewer hides race efforts on iOS
- **THEN** the chip reads "Race efforts hidden" and is marked, as on Compose
