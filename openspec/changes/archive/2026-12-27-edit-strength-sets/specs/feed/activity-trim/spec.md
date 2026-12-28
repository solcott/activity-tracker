# Spec Delta

## MODIFIED Requirements

### Requirement: Only the owner can trim, and only activities that can be trimmed
The activity page's ⋯ menu SHALL offer "Trim start or end" only to the activity's owner. It SHALL NOT be offered for:
- a combined activity;
- an activity that is a member of a combined activity;
- a multisport activity;
- a dive;
- a workout with any set that has a recorded start.

Every other activity SHALL be trimmable: one with GPS, one with distance but no GPS, a manual entry, and a workout whose sets were all typed by hand.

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

### Requirement: A trim keeps what it doesn't cut
A trim SHALL NOT change the activity's title, description, photos, gear, sport, devices, visibility or each detail category's visibility. Sets with no recorded start SHALL all be kept.

#### Scenario: Followers activity with an Only me heart rate
- **WHEN** an athlete trims a Followers activity whose heart rate is Only me
- **THEN** the trimmed heart rate is still only in the Only me space, and the rest stays at Followers

#### Scenario: Typed sets
- **WHEN** an athlete trims the last 20 minutes off a workout with 8 typed sets
- **THEN** the workout still has its 8 sets
