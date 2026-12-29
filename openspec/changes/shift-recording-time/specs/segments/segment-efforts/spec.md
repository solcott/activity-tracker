# Spec Delta

## ADDED Requirements

### Requirement: Efforts move with their activity
When an activity's start or UTC offset is corrected (`feed/time-correction`), its efforts SHALL keep their times and take their date from the new start. Period leaderboards, Mayors, first times and personal records SHALL count them on that date.

#### Scenario: Into this month
- **WHEN** alice moves a ride from January 1, 2000 to this month
- **THEN** its efforts have the same times and rank on this month's leaderboards

#### Scenario: Record in the right order
- **WHEN** the moved ride's best climb is faster than any of hers before its new date, and she has since beaten it
- **THEN** it was a personal record on its day, and her later effort still is one
