# feed/length-editor Specification

## Purpose

Lets a swimmer correct the lengths and the pool of a recorded pool swim, says what is worked out again from them, and puts back what the watch recorded.

## Requirements

### Requirement: The Lengths strip
Edit activity on the athlete's own swim with recorded lengths, not a combined activity, SHALL offer a Lengths strip after Venue. Closed, it SHALL read the number of lengths, the pool, and how many places look miscounted. Open, it SHALL hold the pool, those places, the full list and the distance they come to.

#### Scenario: Two miscounts
- **WHEN** alice opens Edit on a recorded swim of 62 lengths of 25 m with two likely miscounts
- **THEN** the closed strip reads "62 × 25 m · 2 to check", and the open one shows both and "62 × 25 m = 1,550 m"

#### Scenario: Swim without lengths
- **WHEN** alice opens Edit on a recorded swim whose file held no lengths
- **THEN** no Lengths strip is offered

#### Scenario: Not loaded
- **WHEN** alice opens Edit offline on a swim whose lengths aren't on the device
- **THEN** the strip says they couldn't be loaded and doesn't open, and she can still change the title

### Requirement: Likely miscounts are pointed out
A length about two or three times as long as those of the same stroke around it SHALL be shown as a likely missed turn, with a button that splits it. Two lengths in a row that together take about one length's time SHALL be shown as a likely extra turn, with a button that joins them. Nothing SHALL change until the athlete acts.

#### Scenario: Missed turn
- **WHEN** length 14 took 1:02 and 37 strokes among lengths of about 0:31 and 18 strokes
- **THEN** the strip offers Split in 2 for it, and one tap leaves two lengths of 0:31, with 19 and 18 strokes

#### Scenario: Extra turn
- **WHEN** lengths 40 and 41 took 0:14 and 0:17 among lengths of about 0:31, with no rest between them
- **THEN** the strip offers Join, and one tap leaves one length of 0:31

#### Scenario: Slow length
- **WHEN** one length took twice its neighbors' time with the same stroke count
- **THEN** it isn't pointed out

#### Scenario: Too few to compare
- **WHEN** a swim has two lengths, one twice as long as the other
- **THEN** nothing is pointed out

### Requirement: The full list
The strip SHALL open a sheet listing every length and rest in order, with its number, stroke, time and stroke count. A length SHALL offer a split, a join with the next, its removal and its stroke. Done SHALL keep the changes and Cancel SHALL drop them.

#### Scenario: Canceled
- **WHEN** alice removes a length in the sheet and taps Cancel
- **THEN** the swim has the lengths it had

### Requirement: Split and join
A split into two, three or four SHALL share the length's time and stroke count evenly, the earlier parts taking what is left over, and SHALL say so. A join SHALL be offered only with the next length when no rest is between them, and SHALL add their times and stroke counts and keep the longer one's stroke.

#### Scenario: Odd seconds
- **WHEN** alice splits a length of 1:03 and 37 strokes in two
- **THEN** the parts are 0:32 with 19 strokes and 0:31 with 18

#### Scenario: Rest between
- **WHEN** a rest follows length 15
- **THEN** length 15 offers no join

### Requirement: A removed length becomes a rest
Removing a length SHALL turn it into a rest of the same time, which SHALL leave the moving time and its strokes the stroke total. The rest SHALL offer to put the length back. The last length SHALL NOT be removable.

#### Scenario: Pause counted as a length
- **WHEN** alice removes a 0:45 length from a 1,000 m swim in a 25 m pool with 24:00 of moving time
- **THEN** the swim is 975 m with 23:15 of moving time, over the same total time

### Requirement: Correct a stroke
An athlete SHALL be able to change the stroke of one length, or of several chosen together, to any stroke the app knows. Choosing SHALL work by touch, and by keyboard alone. A stroke the app doesn't know SHALL be kept until changed. Changing strokes alone SHALL NOT change the distance.

#### Scenario: Drills read as freestyle
- **WHEN** alice selects lengths 16 to 19 and picks Drill
- **THEN** those four read Drill, and the distance is the same

### Requirement: Correct the pool
The pool SHALL offer what a typed swim's does (`record/manual-entry`), within the same limits, and SHALL apply to every length.

#### Scenario: Yards pool
- **WHEN** alice changes a swim of 40 lengths from a 25 m to a 25 yd pool
- **THEN** its page shows a 25 yd pool and 914 m (1,000 yd) in the same time, at a slower pace

### Requirement: Everything follows the lengths
Correcting lengths or the pool SHALL work out again the number of lengths, distance, moving time, average and max speed, distance per stroke, lengths table and picture, distance and speed charts, each lap's distance and speed, and best efforts. The start, total time, heart rate and calories SHALL NOT change.

#### Scenario: Laps add up
- **WHEN** alice splits a length in the second of four laps of a 1,000 m swim in a 25 m pool
- **THEN** that lap is 25 m longer in the same time, the others are as they were, and the four add up to 1,025 m

#### Scenario: Weekly goal
- **WHEN** alice's week is 25 m short of its swimming goal and she splits a length in a swim that week
- **THEN** her weekly goal is met

### Requirement: The recorded lengths can be restored
While lengths or the pool are corrected, the strip SHALL show what was recorded and offer Restore, which SHALL bring back every recorded length, the pool, the distance and the moving time exactly. Later corrections SHALL NOT change what was recorded. Once restored, the activity SHALL no longer say it was edited.

#### Scenario: Restored after two edits
- **WHEN** alice splits a length, a week later changes the pool, then restores
- **THEN** the swim has its recorded lengths, pool, distance and moving time, with nothing saying it was edited

### Requirement: Edited lengths say so
A swim's page SHALL say under its stats that its lengths were edited, with the recorded distance when it differs, to every viewer given its lengths and only to them. Feed cards and links SHALL NOT.

#### Scenario: Another viewer
- **WHEN** bob opens alice's Public swim corrected from 1,500 to 1,550 m
- **THEN** its page says the lengths were edited, recorded as 1,500 m

#### Scenario: Only a stroke
- **WHEN** alice changes one length to Drill
- **THEN** the page says the lengths were edited and names no distance

### Requirement: Length edits are named and work offline
The save bar SHALL name a changed strip as "Lengths", and putting everything back SHALL take it off the count. Correcting a swim that isn't in a combined activity SHALL work offline and SHALL show at once. If the recorded lengths changed before it is sent, the lengths SHALL stay as they are, the rest of the edit SHALL be saved, and the athlete SHALL be told.

#### Scenario: Offline
- **WHEN** alice splits a length offline, then changes the title, and comes back online
- **THEN** the swim has both

#### Scenario: Trimmed on another device
- **WHEN** alice corrects lengths offline and trims the swim on another device before that is sent
- **THEN** the trimmed swim keeps its lengths, and she is told her length changes weren't saved

### Requirement: The length editor is native on iOS
On iOS the list SHALL be a system sheet, several lengths SHALL be chosen in the list's edit mode, and a length SHALL also be removed by swiping its row. A screen reader SHALL read each length as one element with its stroke, time and stroke count, and offer its actions.

#### Scenario: Accessibility text size
- **WHEN** alice opens the strip and the sheet at an accessibility text size
- **THEN** every label, value and button is readable in full, and nothing overlaps
