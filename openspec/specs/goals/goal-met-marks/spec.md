# goals/goal-met-marks Specification

## Purpose

Lets an athlete show that they met a goal on the activity that met it, without its target, progress or anything else about the goal, to whoever may see that activity.

## Requirements

### Requirement: Say when it's met
A goal SHALL have a Say when it's met setting, off by default. Only a volume, sessions or event goal, or a segment time or distance time mark (`goals/goal-marks`), SHALL offer it; an FTP mark SHALL NOT. While it is on, the goal's met periods SHALL each mark one activity, past periods included. Turning it off SHALL remove every mark of that goal from the next read.

#### Scenario: Off by default
- **WHEN** the athlete adds "Run 40 km a week" without touching Say when it's met
- **THEN** no activity is ever marked for it

#### Scenario: Turning it off
- **WHEN** the athlete turns Say when it's met off on a goal that marked six runs
- **THEN** none of those runs shows the mark from the next read

#### Scenario: No switch for FTP
- **WHEN** the athlete sets "FTP 260 W"
- **THEN** the goal offers no Say when it's met setting

### Requirement: Which activity carries the mark
For a met period of a volume or sessions goal, the marked activity SHALL be the first, by start time, whose running total of the period reached the period's target, counting as the athlete's own progress counts (`goals/goal-progress`), Only me activities included. For a met event goal it SHALL be the fastest activity on its date that met it, whose time the goal page shows (the first of them on a tie). For a met segment time or distance time mark it SHALL be the activity of the first attempt that met it, counting the athlete's attempts at their activity's own tier: an attempt a narrower Map or Pace/Speed tier holds, or an implausibly fast one, SHALL NOT count, since the mark is served with the activity. A missed, skipped or paused period SHALL mark nothing.

#### Scenario: The run that crossed the line
- **WHEN** the athlete with "Run 40 km a week" runs 15 km Monday, 15 km Wednesday and 12 km Friday
- **THEN** Friday's run carries the mark, and Monday's and Wednesday's don't

#### Scenario: A skipped week
- **WHEN** the athlete skipped a week in which they ran 45 km
- **THEN** no run that week carries the mark

#### Scenario: Race day
- **WHEN** the athlete runs the Salt Lake Marathon within its target time on its date
- **THEN** that run carries the event goal's mark

#### Scenario: The ride that beat the time
- **WHEN** the athlete with "Ridge Trail under 4:00" and Say when it's met on rides it in 3:58 on Dec 9
- **THEN** that ride carries the mark

### Requirement: Marks follow the athlete's activities
A mark SHALL be derived again whenever what decides it changes: an activity of the athlete is added, imported, edited, combined, deleted or taken down, their segment efforts or an activity's best efforts change, or the goal's target, pauses, skips or setting change. A mark SHALL move to the activity that now crosses the target, and SHALL go when its period is no longer met.

#### Scenario: Deleting the run before
- **WHEN** the athlete deletes Wednesday's 15 km run from a week Friday's run met
- **THEN** Friday's run no longer carries the mark, since the week is now 27 of 40 km

#### Scenario: Importing an earlier run
- **WHEN** the athlete imports a 20 km run on Tuesday of a week Friday's run met
- **THEN** Wednesday's run carries the mark instead of Friday's

#### Scenario: Trimming the ride that beat the time
- **WHEN** the athlete trims the ride whose 3:58 effort met "Ridge Trail under 4:00", and the segment no longer matches it
- **THEN** the ride no longer carries the mark, and the goal is in progress again

### Requirement: What a mark says
A mark SHALL read as how often the goal repeats, its measure and "goal met" ("Weekly distance goal met"). A goal of one span SHALL leave out how often, a sessions goal SHALL use "sessions" as its measure, an event goal SHALL read "Event goal met", and a mark goal SHALL read as its subject alone ("Segment time goal met", "Distance time goal met"), never naming the segment or the distance.

#### Scenario: Weekly distance
- **WHEN** an activity met "Run 40 km a week"
- **THEN** its mark reads "Weekly distance goal met"

#### Scenario: Other periods and kinds
- **WHEN** activities met "Ride 10 hours a month", "Run 3 times a week", "Ride 600 km in December" and the Salt Lake Marathon goal
- **THEN** their marks read "Monthly moving time goal met", "Weekly sessions goal met", "Distance goal met" and "Event goal met"

#### Scenario: A segment time
- **WHEN** a ride met "Ridge Trail under 4:00"
- **THEN** its mark reads "Segment time goal met", with no segment name or time

### Requirement: A mark carries nothing else
A mark SHALL NOT carry the goal's name, sports, target, progress, dates, record, URI or visibility, nor its event's name or time. Two marks on one activity that read the same SHALL be served once.

#### Scenario: No numbers
- **WHEN** a viewer is served an activity that met "Run 40 km a week"
- **THEN** its mark gives no 40 km, no progress and no link to the goal

#### Scenario: Two weekly distance goals
- **WHEN** one ride meets both "Ride 150 km a week" and a weekly distance goal for every sport
- **THEN** it carries one "Weekly distance goal met"

### Requirement: Who sees a mark
A mark SHALL be served with its activity to every viewer the activity is served to, whatever the goal's own visibility, and to no one else. A mark on an Only me activity SHALL be served to the athlete alone. A viewer who may not see the goal SHALL learn nothing about it from the mark beyond its words.

#### Scenario: An Only me goal on a public run
- **WHEN** bob opens alice's public run that met her Only me goal "Run 40 km a week"
- **THEN** he sees "Weekly distance goal met", and is still served none of her goals

#### Scenario: An Only me run
- **WHEN** the run that met alice's goal is Only me
- **THEN** only alice is served its mark
