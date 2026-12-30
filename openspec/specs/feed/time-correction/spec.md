# feed/time-correction Specification

## Purpose

How an athlete moves a recorded activity to the right start time or time zone, what moves with it, how the change is marked and undone, and what it may not count for.

## Requirements

### Requirement: Edit activity corrects when a recording started
On a recorded activity of theirs, dives included, an athlete SHALL be able to change the date and start time in Edit activity's When strip. Closed, it SHALL read the day and the start and end times. Picking a time SHALL keep the recorded seconds. The strip SHALL say how far the activity moves.

#### Scenario: Clock that reset
- **WHEN** alice's bike computer saved a 1:42:06 ride at 12:10:37 AM on January 1, 2000, and she picks December 26, 2025 at 7:10 AM
- **THEN** the ride shows December 26 from 7:10 to 8:52 AM, starting at 7:10:37

#### Scenario: Unchanged
- **WHEN** alice opens When on a ride, changes nothing in it and saves a new title
- **THEN** the ride's start doesn't change, and nothing says it was edited

### Requirement: Move by an amount
The strip SHALL also let the athlete say how far off the clock was, as hours and minutes earlier or later than the recorded start, and SHALL show the start that gives.

#### Scenario: Dive computer on home time
- **WHEN** alice chooses to move by an amount and enters 7 hours later on a dive recorded at 2:10 AM
- **THEN** the strip shows it starting at 9:10 AM that day

#### Scenario: From the recorded start
- **WHEN** she opens the strip again after saving, and changes 7 hours to 8
- **THEN** the dive starts at 10:10 AM, 8 hours after it was recorded

### Requirement: Correct the time zone
The strip SHALL let the athlete pick the time zone the activity happened in. When the pick changes the clock, it SHALL ask which was right, showing the start each gives: the moment, chosen at first, or the time on the clock. The activity SHALL store that zone's UTC offset on its own date.

#### Scenario: Moment was right
- **WHEN** a run recorded at 9:00 AM at UTC−7 was in Tokyo, and alice picks Tokyo and keeps the moment
- **THEN** it reads 1:00 AM the next day, and hasn't moved among her activities

#### Scenario: Clock was right
- **WHEN** alice placed a dive log in Denver by mistake, and picks Cancun and keeps the clock
- **THEN** the dive still reads 9:10 AM, with a UTC offset of −5:00

### Requirement: The offset follows the new date
While the athlete hasn't picked a zone, a moved activity SHALL keep its UTC offset, or its lack of one. If that offset is the device's own on the recorded date, the new start SHALL be read by the device's zone on the new date instead.

#### Scenario: Winter clock, summer ride
- **WHEN** alice, in Denver, moves a ride recorded on January 1 at UTC−7 to July 12 at 7:10 AM
- **THEN** it starts at 7:10 AM at UTC−6

### Requirement: Limits of a moved start
The strip SHALL NOT accept a changed start that puts the activity's end after now, nor one before January 1, 1970, and SHALL say why under the field while Save waits. There SHALL be no other limit on how far it moves. Restoring the recorded time SHALL always be allowed.

#### Scenario: Still to come
- **WHEN** at 9:00 AM alice moves a two-hour ride to today at 8:00 AM
- **THEN** the form says it would end later than now, and Save is unavailable

### Requirement: Everything in the recording moves together
Changing the start SHALL move the whole recording. Its length, distance, laps, charts, sets, gas switches and route SHALL stay as they are, each at the same point within it. The original file and the stored full track SHALL NOT be rewritten.

#### Scenario: Laps and map
- **WHEN** alice moves a ride with four laps 7 hours later
- **THEN** its laps, charts and map look the same, and its track still lines up with its charts

### Requirement: The recorded time can be restored
While the start or time zone is corrected, the strip SHALL show the recorded date and time and offer Restore. Restoring, or setting the recorded values again, SHALL bring back the recorded start and offset exactly, and the activity SHALL then no longer say it was edited.

#### Scenario: Restored
- **WHEN** alice restores a ride she moved 7 hours later, and saves
- **THEN** it starts when it was recorded, to the second, with nothing saying it was edited

#### Scenario: Moved twice
- **WHEN** alice moves a ride to 7:10 AM, and a week later to 7:40 AM
- **THEN** the strip still says when it was recorded

### Requirement: A corrected time says so
An activity's page SHALL say that its time was edited and when it was recorded, or that only its time zone was edited, in the line that names edited figures (`feed/figure-corrections`). Every viewer shown the start time SHALL see it, and no one else. Feed cards and links SHALL NOT say it.

#### Scenario: Another viewer
- **WHEN** bob opens alice's Public ride, moved from 12:10 to 7:10 AM
- **THEN** its page says the time was edited and was recorded at 12:10 AM

#### Scenario: Hidden start
- **WHEN** Start time is Only me on that ride
- **THEN** bob sees its day alone, and nothing saying the time was edited

### Requirement: What follows a corrected time
A corrected start SHALL count wherever the activity's date does: the athlete's profile order, week, goals and gear use, club stats and club event links. Group matches SHALL be worked out again. The activity SHALL keep its address, likes and comments, and SHALL take its place in feeds by the usual rule (`feed/timeline-order`), never above when it was posted.

#### Scenario: Into the right week
- **WHEN** alice moves a 40 km ride from January 1, 2000 to this Tuesday
- **THEN** this week gains it, her weekly goal follows, and it doesn't rise above its posting time in anyone's feed

#### Scenario: Grouped with who was there
- **WHEN** alice and bob rode together, both share groups, and she moves her ride from 7 hours off to the right time
- **THEN** their rides list each other

### Requirement: Correcting the time works offline
Correcting the time of an activity on the device that isn't in a combined activity SHALL work offline and SHALL show at once in the athlete's own views and week. The move SHALL be applied once, however often it is sent, and SHALL keep a trim made meanwhile.

#### Scenario: Sent twice
- **WHEN** the connection drops after the move reached the server and the app sends it again
- **THEN** the ride has moved 7 hours, not 14

#### Scenario: Trimmed on another device
- **WHEN** alice moves a ride 7 hours later offline, and before it is sent trims 5 minutes off its start on another device
- **THEN** the ride starts 7 hours and 5 minutes after its first recorded start, still trimmed

### Requirement: Correcting the time is native on iOS
On iOS the date and start SHALL use the system's date and time pickers, the time zone a searchable list, and Restore SHALL be a button in the same section. A screen reader SHALL read the start with its recorded value.

#### Scenario: Accessibility text size
- **WHEN** alice opens When on a moved ride at an accessibility text size
- **THEN** every label, value and Restore is readable in full, and nothing overlaps
