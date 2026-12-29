# Spec Delta

## ADDED Requirements

### Requirement: A trim keeps corrections
A trim SHALL keep which figures were typed. A corrected distance's recorded value SHALL shrink by the same share as the distance. Typed calories SHALL be scaled as a device's are, and other typed figures SHALL stay as typed.

#### Scenario: Corrected run trimmed
- **WHEN** alice trims the last tenth of the distance off a treadmill run corrected from 8 to 9 km
- **THEN** it shows 8.1 km, and Restore offers 7.2 km

#### Scenario: Typed heart rate
- **WHEN** alice trims a ride whose average heart rate of 142 she typed
- **THEN** it still shows 142 bpm, marked as added
