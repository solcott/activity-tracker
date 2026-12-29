# Spec Delta

## ADDED Requirements

### Requirement: A moved recording is recognized
A file SHALL also be compared with the recorded start of an activity whose time was corrected (`feed/time-correction`). There it SHALL count only as an exact copy, and otherwise the corrected start SHALL be used alone. The log search SHALL find an activity by either start, and by its recorded one only for its own athlete.

#### Scenario: Same file again
- **WHEN** alice moved a ride from January 1, 2000 to December 26, 2025, and imports its file again
- **THEN** it is flagged as an exact copy, with Ignore selected

#### Scenario: The other device's file
- **WHEN** she then imports her watch's file of the same ride, recorded at the right time
- **THEN** it is flagged as a duplicate, with Combine selected

#### Scenario: Something else at the wrong time
- **WHEN** she moved a ride away from Sunday at 9:00 AM, and imports a run she did then
- **THEN** the run isn't flagged as a duplicate of the ride

#### Scenario: Another athlete asks
- **WHEN** bob asks for alice's activities on January 1, 2000
- **THEN** the moved ride isn't among them
