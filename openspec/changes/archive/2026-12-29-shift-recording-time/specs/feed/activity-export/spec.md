# Spec Delta

## ADDED Requirements

### Requirement: Rebuilt files hold the corrected time
A rebuilt file SHALL hold an activity's corrected start and UTC offset, with every point, lap and event moved to match, and Export SHALL say so. The original file SHALL stay as imported.

#### Scenario: Moved ride
- **WHEN** alice exports as GPX a ride moved from 12:10 to 7:10 AM
- **THEN** its first point is at 7:10 AM, and Export said the file holds the time she corrected

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, starting at 12:10 AM
