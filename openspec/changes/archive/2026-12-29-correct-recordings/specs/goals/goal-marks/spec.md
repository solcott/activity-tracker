# Spec Delta

## ADDED Requirements

### Requirement: A corrected distance changes best efforts
When an athlete corrects or restores a recorded run's distance (`feed/figure-corrections`), its best efforts SHALL be worked out again from the rescaled distance and time, and SHALL count toward distance times as any run's do.

#### Scenario: Meets the target
- **WHEN** alice's goal is 5 km in 25:00, and she corrects an even 25:20 treadmill run from 5 to 5.2 km
- **THEN** its 5 km best effort is about 24:22 and meets the goal

#### Scenario: Restored
- **WHEN** she restores its recorded distance
- **THEN** its best effort is 25:20 again, and the run no longer meets the goal
