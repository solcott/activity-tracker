# goals/goal-pauses Specification

## Purpose

Defines how an athlete skips a period of a goal or pauses goals, with an optional end date and a private note, and how skipped and paused periods are counted.

## Requirements

### Requirement: Skipping a period
The athlete SHALL be able to skip the current period of a repeating goal, and undo the skip until the period ends. A skipped period's outcome SHALL be skipped, whatever its progress. Its activities SHALL still be listed in the goal's history.

#### Scenario: Skipping a week of travel
- **WHEN** the athlete skips Dec 7–13 for "Run 40 km a week" with 22 km run
- **THEN** that week's outcome is skipped, its 22 km still shows in the goal's history, and the run of met weeks carries on

#### Scenario: Undo
- **WHEN** the athlete undoes the skip on Thursday of the same week
- **THEN** the week counts again as in progress

### Requirement: Pausing a goal
The athlete SHALL be able to pause a goal from a start date, by default today, until an optional end date. Without an end date the goal SHALL stay paused until they resume it. Activities during a pause SHALL NOT count toward the goal. A repeating goal's periods that fall wholly within a pause SHALL be paused, and a period a pause starts or ends within SHALL count only the days outside it, against its full target.

#### Scenario: Pause until a date
- **WHEN** the athlete pauses "Swim 8 km a month" from Dec 10 until Jan 4
- **THEN** the goal shows "Paused until Jan 4", its swims in that time don't count, and it counts again from Jan 4

#### Scenario: Pause with no end
- **WHEN** the athlete pauses "Climb 100,000 m in 2027" with no end date
- **THEN** it stays paused until they resume it

### Requirement: Pausing never moves a deadline
Pausing a goal that covers one span SHALL NOT move its end date. An event goal SHALL NOT be paused; the athlete SHALL change its date instead.

#### Scenario: A one-span goal
- **WHEN** the athlete pauses "Ride 600 km in December" for a week
- **THEN** the goal still ends on Dec 31

### Requirement: Pausing several goals at once
The athlete SHALL be able to pause several goals at once, choosing which with one switch each (every repeating goal on by default, one-span goals off, events unavailable with why), with an optional end date and an optional note.

#### Scenario: Injury
- **WHEN** the athlete pauses both weekly running goals until Jan 4 with the note "Shoulder"
- **THEN** both goals are paused until Jan 4, each with the note

### Requirement: A pause's note is private
A pause's note SHALL be stored in the athlete's Only me space and served only to them, whatever the goal's own visibility. Other viewers of a paused goal SHALL see that it is paused and until when, and nothing more.

#### Scenario: A follower sees a paused goal
- **WHEN** a follower views the athlete's Followers goal paused with the note "Shoulder"
- **THEN** they see "Paused until Jan 4" and no note
