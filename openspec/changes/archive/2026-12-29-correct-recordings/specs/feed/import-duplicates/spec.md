# Spec Delta

## ADDED Requirements

### Requirement: A corrected distance doesn't hide a copy
When an activity's distance was typed (`feed/figure-corrections`), an imported file SHALL be compared with the distance its device recorded, or with none when it recorded none.

#### Scenario: Distance corrected since
- **WHEN** alice imports again the file of a treadmill run she corrected from 8.2 to 8.5 km
- **THEN** it is flagged as an exact copy, with Ignore selected

#### Scenario: Distance added since
- **WHEN** alice imports again the file of an indoor ride with no distance, to which she added 30 km
- **THEN** it is flagged as an exact copy, with Ignore selected
