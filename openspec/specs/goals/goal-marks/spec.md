# goals/goal-marks Specification

## Purpose

Lets an athlete aim for a best rather than a total: a time on a segment, an FTP, or a time over a standard distance. Defines how each is met and measured, and what each viewer is served of it.

## Requirements

### Requirement: Mark subjects
A mark goal SHALL have one subject:
- **segment time**: a segment and a target time in seconds;
- **FTP**: a target power in watts;
- **distance time**: one of the standard distances (400 m, 1 km, 1 mile, 5 km, 10 km, half marathon, marathon) and a target time in seconds, counting runs.
It SHALL count from its start date, and MAY have a date to reach it by. The subject SHALL be an open value: a client SHALL list a mark of a subject it doesn't know as "A goal from a newer version", with no current value, and SHALL NOT change or drop it.

#### Scenario: A segment time
- **WHEN** the athlete sets "Ridge Trail under 4:00 by Jan 31"
- **THEN** the goal is a mark for that segment with a target of 240 seconds and Jan 31 as its date to reach it by

#### Scenario: A distance time
- **WHEN** the athlete sets "5 km under 20:00"
- **THEN** the goal is a mark for 5,000 metres of running with a target of 1,200 seconds and no date to reach it by

### Requirement: How a mark is met
A mark SHALL be met by the first attempt on or after its start date that reaches its target:
- a segment time: an effort on the segment (`segments/segment-efforts`) at or under the target;
- an FTP: an FTP entry in the athlete's threshold history at or over the target, for cycling or for no sport;
- a distance time: a run whose best effort over the distance is at or under the target.
A mark SHALL be in progress until it is met, and missed once its date to reach it by has passed unmet. A mark with no such date SHALL stay in progress until met or ended. A taken-down activity, and an effort of one, SHALL NOT count. A mark SHALL NOT be paused or skipped.

#### Scenario: Beaten on the second try
- **WHEN** the athlete with "Ridge Trail under 4:00" rides it in 4:05 on Dec 3 and 3:58 on Dec 9
- **THEN** the goal is met on Dec 9

#### Scenario: Out of time
- **WHEN** Jan 31 passes and the athlete's best on Ridge Trail is 4:02
- **THEN** "Ridge Trail under 4:00 by Jan 31" is missed

#### Scenario: An effort before the goal
- **WHEN** the athlete rode Ridge Trail in 3:55 in October and sets the goal in December
- **THEN** October's effort doesn't count, and the goal is in progress

### Requirement: A mark's current value
A mark's progress SHALL be its current best against the target: the fastest counting attempt for a time, or the latest FTP for an FTP, with how far it is from the target ("Best 4:05 · 5 s to go", "Now 248 W · 12 W to go"). A mark with no attempt yet SHALL say so ("No attempt yet"). A mark's page SHALL be served its attempts over time, each as a date and a value.

#### Scenario: Close to the line
- **WHEN** the athlete's fastest Ridge Trail effort since setting the goal is 4:05
- **THEN** its progress reads "Best 4:05 · 5 s to go"

### Requirement: Best efforts are saved with the activity
When the app saves an activity from a recording, an import or a combination, or trims one, it SHALL work out from its distance and time the activity's fastest elapsed time over each standard distance it covers, and save them with the activity's Pace/Speed details, at that category's visibility. An activity saved before this, or with no distance stream, SHALL have none, and SHALL NOT count toward a distance time.

#### Scenario: A 12 km run
- **WHEN** the athlete saves a 12 km run whose fastest 5 km took 21:30
- **THEN** its best efforts hold 400 m, 1 km, 1 mile, 5 km and 10 km, with 5 km at 1,290 seconds

#### Scenario: Pace kept Only me
- **WHEN** the athlete saves a Public run with Pace/Speed set to Only me
- **THEN** its best efforts are stored in their Only me space with its other Pace/Speed details

### Requirement: The AppView keeps FTP history from every tier
The AppView SHALL index the FTP entries of each athlete's threshold history from their public profile and from their private details in each tier space, and nothing else of those private details. It SHALL use them only to judge and serve FTP marks, and SHALL drop them when the details change or their space stops being readable.

#### Scenario: FTP kept for followers
- **WHEN** the athlete keeps their training at Followers and logs an FTP of 255 W
- **THEN** the AppView judges their FTP mark with 255 W, and serves no other detail of their training

### Requirement: What each viewer is served of a mark
The athlete SHALL be served their mark's current value, outcome and attempts from everything of theirs. Any other viewer the goal's visibility admits SHALL be served them counting only attempts they may see:
- segment efforts as the segment efforts spec serves them to that viewer;
- FTP entries kept at a tier that admits them;
- best efforts of runs whose Pace/Speed details they may see.
A viewer who may see none of a mark's attempts SHALL be served the goal with "No attempt yet" and an outcome judged on nothing.

#### Scenario: A follower and an Only me effort
- **WHEN** a follower views the athlete's Followers goal "Ridge Trail under 4:00" whose only attempts are a 4:05 Followers ride and a 3:58 Only me ride
- **THEN** the follower is served "Best 4:05 · 5 s to go" and in progress, and the athlete is served met

#### Scenario: FTP kept Only me
- **WHEN** a follower views the athlete's Public goal "FTP 260 W" while the athlete's training is Only me
- **THEN** the follower is served the goal with no current value

### Requirement: A corrected distance changes best efforts
When an athlete corrects or restores a recorded run's distance (`feed/figure-corrections`), its best efforts SHALL be worked out again from the rescaled distance and time, and SHALL count toward distance times as any run's do.

#### Scenario: Meets the target
- **WHEN** alice's goal is 5 km in 25:00, and she corrects an even 25:20 treadmill run from 5 to 5.2 km
- **THEN** its 5 km best effort is about 24:22 and meets the goal

#### Scenario: Restored
- **WHEN** she restores its recorded distance
- **THEN** its best effort is 25:20 again, and the run no longer meets the goal
