# Spec Delta

## MODIFIED Requirements

### Requirement: Only the owner can trim, and only activities that can be trimmed
The activity page's ⋯ menu SHALL offer "Trim start or end" only to the activity's owner. It SHALL NOT be offered for:
- a combined activity;
- an activity that is a member of a combined activity;
- a multisport activity;
- a dive;
- an activity with no samples and no track, such as a manual entry;
- a workout with any set that has a recorded start.

Every other activity SHALL be trimmable: one with GPS, one with distance but no GPS, and a recorded workout whose sets were all typed by hand.

#### Scenario: Owner's ride
- **WHEN** an athlete opens the ⋯ menu on their own GPS ride
- **THEN** the menu offers "Trim start or end"

#### Scenario: Someone else's activity
- **WHEN** an athlete opens the page of another athlete's activity
- **THEN** no trim action is offered

#### Scenario: Combined activity
- **WHEN** an athlete opens the ⋯ menu on their own combined activity, or on one of its members
- **THEN** the menu doesn't offer a trim

#### Scenario: Dive
- **WHEN** an athlete opens the ⋯ menu on their own dive
- **THEN** the menu doesn't offer a trim

#### Scenario: Workout recorded by a watch
- **WHEN** an athlete opens the ⋯ menu on their own workout whose sets a watch timed
- **THEN** the menu doesn't offer a trim

#### Scenario: Workout with typed sets
- **WHEN** an athlete opens the ⋯ menu on their own recorded workout whose sets were all typed
- **THEN** the menu offers "Trim start or end"

#### Scenario: Manual entry
- **WHEN** an athlete opens the ⋯ menu or Edit activity on their own manual entry
- **THEN** no trim is offered, and Edit activity offers When and Figures instead

#### Scenario: Import with only totals
- **WHEN** an athlete imports a file that holds an activity's totals and no samples or track
- **THEN** no trim is offered before or after saving it

### Requirement: Trim by time or distance
A Time | Distance choice SHALL set the trim profile's axis and the readouts. Distance SHALL be offered only when the activity has distance. In distance mode a handle placed at a distance SHALL also cut any standing time at that point.

#### Scenario: Trim by distance
- **WHEN** the athlete chooses Distance and moves the start handle to 0.4 km
- **THEN** the start readout shows 0.40 km, and the kept range starts at the last point at or before 0.4 km

#### Scenario: Manual entry
- **WHEN** an athlete looks for a trim on a manual entry
- **THEN** none is offered, so there is no profile, Time | Distance choice or handles for it

#### Scenario: Recording without distance
- **WHEN** an athlete trims a recorded yoga session that has heart rate and no distance
- **THEN** Distance is shown disabled with the reason that no distance or GPS was recorded, and the handles move the start and end times

### Requirement: Each end accepts an exact value
Tapping a readout SHALL open an exact value for that end, which the athlete can type or step. A step SHALL be 10 seconds in time mode and 0.1 km (or 0.1 mi in imperial units) in distance mode. A value outside the activity, or one that would leave less than one minute, SHALL be clamped to the nearest allowed value.

#### Scenario: Type an exact start
- **WHEN** the athlete taps the start readout in distance mode and enters 1.2
- **THEN** the kept range starts at 1.2 km and the start readout shows 1.20 km

#### Scenario: Step the end back
- **WHEN** the athlete steps the end value back once in time mode
- **THEN** the kept range ends 10 seconds earlier

### Requirement: Each end can be nudged in small steps
Each end SHALL have buttons beside its readout that move it earlier or later by one small step, for corrections too small to drag. A step SHALL be 1 second in time mode and 0.01 km (or 0.01 mi in imperial units) in distance mode. A screen reader SHALL name each button by its end and direction ("Start later").

#### Scenario: Nudge the start
- **WHEN** the athlete taps the start's later button once in time mode
- **THEN** the kept range starts 1 second later

### Requirement: Holding a nudge button speeds it up
Holding a nudge button SHALL repeat it, and the step SHALL grow while it is held: in time mode to 10 seconds from the 9th step and to 1 minute from the 21st; in distance mode to 0.1 and then 1 km or mi.

#### Scenario: Hold to move further
- **WHEN** the athlete holds the end's earlier button
- **THEN** the end moves back a second at a time, then 10 seconds, then a minute at a time

### Requirement: Totals show before and after
The trim screen SHALL show the activity's totals over the kept range, each next to its value before the trim:
- distance;
- moving time;
- elapsed time;
- elevation gain when it has altitude, else average speed or pace.

When the kept range would cut part of a segment effort the activity has, the screen SHALL name the segment and say its effort will be removed.

#### Scenario: Totals update while dragging
- **WHEN** the athlete drags the end handle back to 1:44:30 on a 45.1 km ride
- **THEN** distance shows the kept distance with "was 45.1 km" beneath it, and elapsed time shows 1:44:30

#### Scenario: Effort in the cut
- **WHEN** the kept range ends before an effort on Ridgeline Climb ends
- **THEN** the screen says the effort on Ridgeline Climb will be removed
