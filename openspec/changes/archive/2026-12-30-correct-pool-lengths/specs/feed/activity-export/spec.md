# Spec Delta

## ADDED Requirements

### Requirement: Rebuilt files hold corrected lengths
A rebuilt FIT or TCX file of a swim with corrected lengths SHALL hold the corrected totals and laps, and a FIT file the corrected lengths and pool. Export SHALL say the file holds figures the athlete edited. The original file SHALL stay as imported.

#### Scenario: Corrected swim as FIT
- **WHEN** alice exports as FIT a swim corrected from 60 to 62 lengths of 25 m, and imports the file
- **THEN** the imported swim has 62 lengths, a 25 m pool and 1,550 m, with nothing saying it was edited

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, with 60 lengths
