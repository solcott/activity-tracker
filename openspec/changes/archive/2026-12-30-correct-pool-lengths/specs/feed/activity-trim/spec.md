# Spec Delta

## ADDED Requirements

### Requirement: A trim keeps corrected lengths
Trimming a swim with corrected lengths SHALL cut both the corrected and the recorded lengths to the kept range. Its recorded distance SHALL be that of the recorded lengths left. When the two are then the same, the swim SHALL no longer say it was edited.

#### Scenario: Correction kept
- **WHEN** alice splits length 14 of a 40-length swim in a 25 m pool, then trims the last 4 lengths off
- **THEN** the swim has 37 lengths, and Restore brings back 36 and 900 m

#### Scenario: Correction trimmed away
- **WHEN** alice splits the last length of a swim, then trims both halves off
- **THEN** nothing says its lengths were edited
