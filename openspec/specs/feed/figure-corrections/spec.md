# feed/figure-corrections Specification

## Purpose

Which figures of a recorded activity its athlete can fill in or correct, how a typed figure is marked and undone, and what follows it.

## Requirements

### Requirement: Fill in what a device didn't record
On a recorded activity of theirs, with or without GPS, an athlete SHALL be able to enter elevation gain, average temperature, average and max heart rate, average power and calories where the device recorded neither the figure nor its chart. A recorded 0 SHALL count as not recorded, except for temperature. The limits and units SHALL be a manual entry's (`record/manual-entry`).

#### Scenario: Ride without a strap
- **WHEN** alice enters an average heart rate of 142 on a GPS ride recorded without a heart rate strap
- **THEN** its page shows 142 bpm, and its distance and speed are as recorded

#### Scenario: Trainer that writes zeros
- **WHEN** alice opens Edit on an indoor ride whose file says 0 kcal
- **THEN** Calories is offered and empty

### Requirement: Recorded figures stay
A figure the device recorded SHALL NOT be offered, except a distance under "Correct a distance recorded without GPS". Elapsed and moving time SHALL never be offered on a recording.

#### Scenario: Heart rate recorded
- **WHEN** alice opens Edit on a run with a heart rate chart
- **THEN** neither average nor max heart rate is offered

#### Scenario: Nothing missing
- **WHEN** a GPS ride has every figure recorded
- **THEN** Edit offers no Figures

### Requirement: Correct a distance recorded without GPS
An athlete SHALL be able to correct or enter the distance of a recording with no stored track, no route line, no recorded pool lengths and no more than one leg. On any other recording distance SHALL NOT be offered. A recorded distance SHALL NOT be cleared.

#### Scenario: Treadmill run
- **WHEN** alice corrects a 45:12 treadmill run from 8.2 to 8.5 km
- **THEN** its page shows 8.5 km at 5:19 /km, over the same 45:12

#### Scenario: GPS run
- **WHEN** alice opens Edit on a run with a track
- **THEN** its distance isn't offered

#### Scenario: Pool swim
- **WHEN** alice opens Edit on a pool swim with recorded lengths and no heart rate
- **THEN** heart rate is offered and distance isn't

### Requirement: Charts and laps follow a corrected distance
Correcting a distance SHALL rescale the activity's distance and speed charts, its laps' distances and speeds and its max speed by the same share, and SHALL work out average speed, pace and best efforts again. Times, heart rate, power, cadence and elevation SHALL NOT change.

#### Scenario: Laps add up
- **WHEN** alice corrects a treadmill run of four equal laps from 8 to 8.4 km
- **THEN** each lap reads 2.1 km in the time it had, and the distance chart ends at 8.4 km

### Requirement: The recorded distance can be restored
While a distance is corrected, the form SHALL show the recorded one and offer Restore. Restoring, or typing the recorded distance, SHALL bring back the recorded total exactly, and the charts and laps to within a centimeter and a millimeter per second a sample. The activity SHALL then no longer say it was edited.

#### Scenario: Restored
- **WHEN** alice restores a run she corrected from 8.2 to 8.5 km, and saves
- **THEN** it shows 8.2 km at its recorded pace, with nothing saying it was edited

#### Scenario: Corrected twice
- **WHEN** alice corrects a run from 8.2 to 8.5 km, and a week later to 8.4 km
- **THEN** the form still says it was recorded as 8.2 km

### Requirement: Typed figures stay editable
A figure the athlete filled in SHALL stay theirs to change or clear, and clearing it SHALL leave the activity without it. A figure that couldn't be read SHALL NOT be offered as missing: the strip SHALL say it couldn't be loaded and SHALL NOT open, and the rest of the form SHALL still save.

#### Scenario: Cleared later
- **WHEN** alice clears the calories she added last week and saves
- **THEN** the activity has no calories, and Edit offers them again

#### Scenario: Not loaded
- **WHEN** alice opens Edit offline on a recording whose charts aren't on the device
- **THEN** Figures says it couldn't be loaded, and she can still change the title

### Requirement: Typed figures say so
An activity's page SHALL say under its stats which figures were edited or added by hand, and a corrected distance's recorded value, to every viewer given those figures and only to them. Feed cards and links SHALL NOT.

#### Scenario: Another viewer
- **WHEN** bob opens alice's Public run, corrected from 8.2 to 8.5 km with calories added
- **THEN** its page says the distance was edited, was recorded as 8.2 km, and that calories were added by hand

#### Scenario: Hidden figure
- **WHEN** alice added an average heart rate that is Only me on a Public ride
- **THEN** bob sees neither the figure nor anything saying one was added

### Requirement: What follows a corrected distance
A corrected distance SHALL count wherever the activity's distance does: the athlete's week, goals, gear use and club stats. Segment efforts and leaderboards SHALL NOT change. The activity SHALL keep its address, likes, comments and place in feeds.

#### Scenario: Weekly goal
- **WHEN** alice's week is at 39.8 km of 40 and she corrects a treadmill run in it from 8.2 to 8.5 km
- **THEN** her weekly goal is met

### Requirement: Corrections work offline
Correcting an activity on the device that isn't in a combined activity SHALL work offline, and SHALL show at once in the athlete's own page, charts and week. If the device's own figure or a track has reached the activity by the time the change is sent, what was recorded SHALL stay.

#### Scenario: Offline
- **WHEN** alice corrects a distance offline, then the title, and comes back online
- **THEN** the run has both, and its charts match the distance

### Requirement: Correcting is native on iOS
On iOS each figure SHALL be a row with its value trailing, and Restore a button in the distance's section. A screen reader SHALL read the distance with its recorded value.

#### Scenario: Accessibility text size
- **WHEN** alice opens Figures on a corrected run at an accessibility text size
- **THEN** every label, value and Restore is readable in full, and nothing overlaps
