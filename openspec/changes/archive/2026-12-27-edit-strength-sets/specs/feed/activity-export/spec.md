# Spec Delta

## MODIFIED Requirements

### Requirement: FIT carries a workout's sets
A FIT export of an activity with stored sets SHALL carry a set message per stored set, with whether it was active or a rest, and its start, time, exercise category and name, reps and weight where stored. Every set message SHALL have a start time and a duration, which Garmin Connect requires. A set with no stored start SHALL be written at the activity's start, with a duration of 0 unless it is a hold, and importing it SHALL give back a set with no start.

#### Scenario: Strength workout as FIT
- **WHEN** an athlete exports as FIT a strength workout of three bench press sets with rests between
- **THEN** the file holds three active set messages with the bench press exercise, reps and weight, and the rests between them

#### Scenario: Typed sets as FIT
- **WHEN** an athlete exports as FIT a workout of three typed squat sets and a typed 45-second plank, and imports the file
- **THEN** the imported workout has the same four sets in order, none with a start, and only the plank with a time
