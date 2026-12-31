# segments/race-boards Specification

## Purpose

Lists the racers who chose to be shown on a race's results, by their time over the race's full course inside its window, built only from efforts the viewer may already see; and lets each racer make that choice privately, per race.

## Requirements

### Requirement: A racer chooses to be shown, per race
An athlete SHALL be listed on a race's board only while they have a `feed.raceResultsOptIn` naming that race in their `self` space. The choice SHALL be off by default for everyone, whatever their RSVP. Turning it off SHALL delete the record. The AppView SHALL index it from `self` only, SHALL use it only to filter race boards, and SHALL serve it only to the athlete as their own choice.

#### Scenario: Going but not shown
- **WHEN** maya answered Going and finished the course in the window, but never chose to be shown
- **THEN** no one's board lists her, herself included

#### Scenario: Shown
- **WHEN** maya turns on Show me on this race's results
- **THEN** a `feed.raceResultsOptIn` naming the race is written to her `self` space, and boards list her once it is indexed

#### Scenario: A minor
- **WHEN** a 15-year-old NICA racer finishes the course and never turns the choice on
- **THEN** no board lists them, and the app has asked nothing about their age

### Requirement: A finish is the full course in one activity, started in the window
A racer's finish SHALL be one activity with a ranked effort on each course segment in course order, each starting no earlier than the one before, the first starting inside the window. Its time SHALL be from the first effort's start to the last effort's end.

#### Scenario: Full course
- **WHEN** an activity has efforts on all four course segments in order, the first starting at 7:12 AM inside the window
- **THEN** it is a finish timed from that start to the end of the fourth effort

#### Scenario: Missed a segment
- **WHEN** an activity has efforts on three of the four segments
- **THEN** it isn't a finish

#### Scenario: Before the window
- **WHEN** an activity's first course effort starts at 6:50 AM, before the 7:00 AM window
- **THEN** it isn't a finish

### Requirement: The board shows only what the viewer may see
A race board SHALL be built only from efforts a segment board would rank for the viewer (`segments/segment-leaderboards`): a finish SHALL be shown only when the viewer may see every one of its efforts, and never across a block. Athletes who hide from leaderboards, activities excluded from leaderboards and implausibly fast efforts SHALL be left out as on segment boards. Each listed athlete's entry SHALL be their fastest finish the viewer may see.

#### Scenario: Followers-only ride
- **WHEN** a listed racer's only finish is on a Followers ride
- **THEN** their followers see them on the board, and others don't

#### Scenario: Hides from leaderboards
- **WHEN** a racer who chose to be shown hides from leaderboards in settings
- **THEN** no board lists them

#### Scenario: Blocked
- **WHEN** a listed racer has blocked the viewer
- **THEN** the viewer's board doesn't list them

### Requirement: Board filters
A race board SHALL offer the segment board's filters: activity type (the busiest by default), Following, and age group, weight class and gender for viewers who chose brackets, filtering by the racers' brackets from `actor.leaderboardBrackets`.

#### Scenario: Age group
- **WHEN** a viewer picks Age 15–16
- **THEN** the board lists only listed racers whose bracket is 15–16

### Requirement: The viewer's own finish
The race board and the race's event view SHALL give the viewer, and no one else, their own fastest finish in the window and whether they are shown. When they have a finish and aren't shown, the board SHALL lead with a notice "You're not on the results" saying their time and that only racers who choose it are listed, with Show me.

#### Scenario: Not shown yet
- **WHEN** theo finished in 1:58:30 and opens the board without having chosen
- **THEN** the board's notice names his time and offers Show me, which writes his choice

### Requirement: The choice wherever the racer is
"Show me on this race's results" SHALL be offered:
- under the RSVP bar's answer, for a member while the race isn't cancelled
- as the board's notice, for a viewer with a finish who isn't shown
- on the athlete's own activity that finished a race they may see, as a Race card naming the race and the time, with the switch

All three SHALL write and delete the same record, and each SHALL show its current state.

#### Scenario: From the activity
- **WHEN** theo opens his own ride from May 16
- **THEN** it shows a Race card "Corner Canyon Classic · Finished in 1:58:30" with the switch off

#### Scenario: Another viewer
- **WHEN** someone else opens theo's ride
- **THEN** it shows no Race card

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

### Requirement: A moved recording is no finish
An activity whose start was moved to another moment (`feed/time-correction`), and a combined activity holding one, SHALL NOT be a finish in any race, whichever way it was moved. Correcting the time zone alone SHALL NOT matter. Restoring the recorded time SHALL let it count again.

#### Scenario: Moved into the window
- **WHEN** theo moves last month's ride of the full course to 7:12 AM on race day
- **THEN** it isn't a finish, and his results choice shows nothing for it

#### Scenario: Only the time zone
- **WHEN** theo's finish started inside the window and he corrects only its time zone
- **THEN** it is still a finish

### Requirement: The athlete is told why it doesn't count
When a viewer's own activity would be a finish but for its moved start, the race board SHALL tell them, and no one else, that a ride whose time was changed doesn't count. Edit activity SHALL say, once the start is changed, that race results leave the activity out.

#### Scenario: Wrong clock on race day
- **WHEN** theo raced with a bike computer an hour off, and corrects it
- **THEN** the board tells him why his ride isn't in the results, and other racers see nothing about it
