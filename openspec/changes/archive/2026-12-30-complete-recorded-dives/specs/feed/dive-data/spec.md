# Spec Delta

## ADDED Requirements

### Requirement: A recorded dive's summary may hold typed values
A recorded dive's summary SHALL be allowed to hold values its athlete filled in or corrected (`feed/dive-editor`). Each SHALL be marked as typed, and a value it replaced SHALL be kept beside it, both as visible as the dive.

#### Scenario: Another app reads the dive
- **WHEN** alice corrects a recorded dive number from 14 to 212 on a Public dive
- **THEN** the published dive holds 212 as its number, says it was typed, and holds 14 as recorded

### Requirement: Gas switches follow a corrected gas
A switch to a recorded gas SHALL be shown as the corrected gas when every tank of that gas was corrected to the same mix. Otherwise it SHALL be shown as recorded. The stored switches SHALL NOT change.

#### Scenario: One gas
- **WHEN** alice corrects the only gas of a dive from Air to EAN32
- **THEN** the depth chart marks EAN32 at the start

#### Scenario: One of two tanks
- **WHEN** a dive has two tanks recorded as Air and alice corrects one to EAN50
- **THEN** the depth chart still marks Air, and the page lists EAN50 and Air

### Requirement: Recorded dives' typed conditions count at their site
A visibility or water temperature typed on a dive with a recorded position SHALL count in its dive site's conditions as a recorded one does, for the same viewers, and SHALL follow a later change.

#### Scenario: Visibility added
- **WHEN** alice adds a visibility of 25 m to a recorded dive placed at Blue Hole
- **THEN** Blue Hole's conditions count 25 m for that day, to viewers who may see her visit

#### Scenario: Visibility corrected
- **WHEN** she changes it to 18 m
- **THEN** the conditions count 18 m and no longer 25 m
