# goals/athlete-week Specification

## Purpose

The signed-in athlete's training this week and last week, per day and in total, which the app shells, the feed and the web's sky draw from one source so the figures agree everywhere.

## Requirements

### Requirement: The athlete's week
The app SHALL provide the signed-in athlete's week summary: this week and last week, each as seven days from Monday to Sunday in the device's time zone, and each day with its moving time, distance and number of activities, plus each week's totals. Today SHALL be marked, and the days after it SHALL be present with nothing in them. An activity SHALL count on the day it started, in the device's time zone.

#### Scenario: A Wednesday with two runs
- **WHEN** the athlete ran 40 minutes for 8 km on Monday and 30 minutes for 6 km on Wednesday, and it is Wednesday
- **THEN** this week shows Monday at 40 min, 8 km, 1 activity, Tuesday empty, Wednesday at 30 min, 6 km, 1 activity, marked today, Thursday to Sunday empty, and a total of 1 h 10 min, 14 km and 2 activities

#### Scenario: The week turns over
- **WHEN** it becomes Monday while the app is open
- **THEN** the week that just ended becomes last week and this week starts empty, without a refresh

#### Scenario: Same days as goals
- **WHEN** the athlete has a weekly goal
- **THEN** the summary's this week covers the same seven days as the Goals page's This week

### Requirement: What counts toward the week
Every activity of the signed-in athlete's SHALL count, whatever its sport and visibility, Only me included. A combined activity SHALL count once, and the activities combined into it SHALL NOT count again. An activity's time SHALL be its moving time, or its elapsed time when it has no moving time. An activity with no distance SHALL add its time and count but no distance.

#### Scenario: A combined ride
- **WHEN** a ride recorded on a watch and on a bike computer is combined into one activity
- **THEN** the week counts one activity, with the combined activity's time and distance

#### Scenario: A gym session
- **WHEN** the athlete logs a 45-minute strength session with no distance
- **THEN** that day gains 45 minutes and one activity, and its distance is unchanged

#### Scenario: An Only me activity
- **WHEN** the athlete saves an activity as Only me
- **THEN** it counts toward their week like any other

### Requirement: The week follows saves at once
An activity the athlete saves, edits or deletes SHALL change the week as soon as it is saved on the device, before it reaches the server. When the server can't be reached the app SHALL show the last week summary it had, with the saves made since counted in, and SHALL refresh it once the server answers again.

#### Scenario: Saving offline
- **WHEN** the athlete saves a 5 km manual run with no connection
- **THEN** today's figures and the week's totals include it at once

#### Scenario: Deleting an activity
- **WHEN** the athlete deletes Tuesday's ride
- **THEN** Tuesday loses its time, distance and count at once

#### Scenario: Opening offline
- **WHEN** the athlete opens the app with no connection
- **THEN** the week shows the figures it last had, not an empty week

#### Scenario: No activities yet
- **WHEN** a new athlete has no activities
- **THEN** both weeks have seven empty days and zero totals, not an error

### Requirement: The week stays the athlete's own
The week summary SHALL be built only from the signed-in athlete's own activities, SHALL be available only to that athlete on their own device, and SHALL NOT be sent anywhere. It SHALL add no record, query or stored figure on the server.

#### Scenario: Viewing someone else's profile
- **WHEN** the athlete opens another athlete's profile
- **THEN** nothing of either athlete's week summary shows on it

#### Scenario: Signing out
- **WHEN** the athlete signs out
- **THEN** the week summary kept on the device is removed with the rest of their session's data
