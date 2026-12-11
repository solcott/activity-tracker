# goals/goal-progress Specification

## Purpose

Defines how activities count toward a goal, how periods and their outcomes are derived, how pace against the target is shown, and what progress each viewer is served.

## Requirements

### Requirement: What counts toward a goal
An activity SHALL count toward a goal when it belongs to the goal's athlete, its sport is one of the goal's sports (or the goal counts every sport), and its local start date falls in the period. A volume goal SHALL add the activity's distance, moving time or elevation gain. A sessions goal SHALL add one per activity. An activity combined from several recordings SHALL count once. A taken-down activity SHALL NOT count.

#### Scenario: Two runs and a ride
- **WHEN** the athlete with "Run 40 km a week" runs 12 km on Monday and 10 km on Wednesday and rides 30 km on Tuesday
- **THEN** the week's progress is 22 km

#### Scenario: A combined activity
- **WHEN** a run is recorded on both a watch and a phone and combined into one activity of 12 km
- **THEN** it adds 12 km once

### Requirement: Periods follow the athlete's calendar
Weeks SHALL run Monday to Sunday, and months and years SHALL be calendar ones. Each activity SHALL count on its local start date. The current period SHALL be judged against the viewer's current date when the client sends one within a day of the AppView's current date in UTC, and against the AppView's date otherwise, as club stats do.

#### Scenario: A late Sunday run
- **WHEN** the athlete starts a run at 11:30 PM on Sunday local time, which is Monday in UTC
- **THEN** it counts in the week that ends that Sunday

### Requirement: Period outcomes
Each past period of a goal SHALL have one outcome:
- met: its progress reached the period's target;
- missed: it didn't;
- skipped or paused (`goals/goal-pauses`).
The current period SHALL be in progress until it ends, and met as soon as its progress reaches the target. An event goal SHALL be met when an activity of its sport on its date covers its distance, within its target time when it has one, and missed once the date has passed without one.

#### Scenario: Met early
- **WHEN** the athlete reaches 40 km on Friday
- **THEN** the week is met from Friday, and runs on Saturday still add to its progress

#### Scenario: Race day
- **WHEN** on May 3 the athlete records a 42.3 km run in 3:27:40 against "Marathon under 3:30"
- **THEN** the event goal is met

### Requirement: Runs of met periods
A repeating goal SHALL report how many periods in a row it was met, ending with the latest period that has an outcome. Skipped and paused periods SHALL neither add to the run nor break it. The current period SHALL add to the run once it is met.

#### Scenario: A run through a skipped week
- **WHEN** the athlete met the goal for three weeks, skipped one, then met it again
- **THEN** the run is four

### Requirement: Pace against the target
For the current period of a volume or sessions goal, progress SHALL include the share of the period elapsed, so a client can show whether the athlete is ahead of or behind an even pace, and by how many days. A goal covering one span longer than a month SHALL also be served its progress by day across the span, for its cumulative chart.

#### Scenario: Ahead in December
- **WHEN** on December 10 the athlete has ridden 248 km of "Ride 600 km in December"
- **THEN** progress is 41% against 32% of the month elapsed, which the Goals page shows as "3 days ahead"

### Requirement: Progress counts only what the viewer may see
The athlete SHALL be served progress counting all their activities, Only me included. Any other viewer SHALL be served progress counting only the activities they may see. A figure in a detail category the viewer may not see SHALL count as nothing: a volume goal of distance SHALL NOT count an activity whose map and distance the viewer may not see. Progress SHALL never serve which activities counted, their dates or their figures.

#### Scenario: A follower and an Only me run
- **WHEN** a follower views the athlete's Followers goal "Run 40 km a week" in a week of a 12 km Followers run and a 10 km Only me run
- **THEN** the follower is served 12 km and the athlete 22 km

### Requirement: Recent history for a new goal
When the athlete is setting a volume or sessions goal, the AppView SHALL serve, to them alone, what the same goal would have counted in each of the last 8 periods, so the form can compare the target with their history.

#### Scenario: Checking a target
- **WHEN** the athlete enters "Run 40 km a week" in the new goal form
- **THEN** the form says their last 8 weeks averaged 36 km and they'd have met 40 km in 3
