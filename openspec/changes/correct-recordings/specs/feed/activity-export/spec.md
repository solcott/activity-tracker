# Spec Delta

## ADDED Requirements

### Requirement: Rebuilt files hold typed figures
A rebuilt file SHALL hold an activity's corrected and added figures wherever it holds that figure, with distances, speeds and laps to match. Export SHALL say so when the activity has any. The original file SHALL stay as imported.

#### Scenario: Corrected treadmill run
- **WHEN** alice exports as FIT a treadmill run corrected from 8.2 to 8.5 km
- **THEN** its session and last record both say 8.5 km, and Export said the file holds figures she edited

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, with 8.2 km
