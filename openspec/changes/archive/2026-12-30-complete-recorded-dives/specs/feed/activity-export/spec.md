# Spec Delta

## ADDED Requirements

### Requirement: Rebuilt files hold a recorded dive's typed values
A rebuilt UDDF or FIT file of a recorded dive SHALL hold its typed values wherever that format holds the figure, with gases and switches to match. Export SHALL say the file holds figures the athlete edited. The original file SHALL stay as imported.

#### Scenario: Corrected gas as UDDF
- **WHEN** alice exports as UDDF a dive corrected from Air to EAN32 with a visibility of 25 m, and imports the file
- **THEN** the imported dive has EAN32 from the start and a visibility of 25 m, with nothing saying it was edited

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, with Air
