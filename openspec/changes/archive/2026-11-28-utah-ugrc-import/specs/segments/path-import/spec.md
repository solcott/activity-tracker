# Spec Delta

## ADDED Requirements

### Requirement: An agency path covered by an earlier dataset's path is dropped
When at least 90% of an agency trail path's length follows a single agency trail path from a dataset its region preset lists earlier, and no OSM path covers it, extract SHALL write only the earlier dataset's path, open to the sport groups of both.

#### Scenario: Draper and UGRC map the same trail
- **WHEN** `us-utah` lists `us-ut-draper` before `us-ut-ugrc`, both map the Sadler Trail along the same line, and OSM doesn't
- **THEN** the paths file holds only Draper's "Sadler Trail" path, crediting Draper City GIS Division

#### Scenario: UGRC opens a group Draper doesn't
- **WHEN** Draper's path is open to `run` and `hike`, and UGRC's along it to `ride`, `run` and `hike`
- **THEN** Draper's path is open to `ride`, `run` and `hike`
