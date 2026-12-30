# Spec Delta

## ADDED Requirements

### Requirement: The recorded start is Start time data
The recorded start and UTC offset of an activity whose time was corrected SHALL be in the Start time category. They SHALL be stored and served only at its tier, and SHALL move with it when its visibility changes. A wider record SHALL hold nothing that says the time was changed.

#### Scenario: Hidden start
- **WHEN** alice moves a Public ride whose Start time is Only me from December 25 to December 26
- **THEN** its public record says December 26 with no time, and only her Only me space says when it was recorded

#### Scenario: Hidden later
- **WHEN** alice changes Start time from Public to Only me on a ride she moved
- **THEN** its public record no longer holds the recorded start
