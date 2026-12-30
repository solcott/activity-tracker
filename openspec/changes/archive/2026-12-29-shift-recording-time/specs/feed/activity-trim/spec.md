# Spec Delta

## ADDED Requirements

### Requirement: A trim keeps a corrected time
Trimming an activity whose time was corrected SHALL move its recorded start by what was cut from the beginning, so that how far it was moved doesn't change, and SHALL keep saying that its time was edited.

#### Scenario: Start trimmed
- **WHEN** alice trims 5 minutes off the start of a ride moved from 12:10 to 7:10 AM
- **THEN** it starts at 7:15 AM, and Restore offers 12:15 AM
