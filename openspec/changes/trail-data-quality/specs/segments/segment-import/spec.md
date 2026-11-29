# Spec Delta

## ADDED Requirements

### Requirement: An import run writes its datasets' quality
`extract` SHALL write, beside its candidates file, a quality report for the run holding each dataset's agreement, completeness, freshness and suspect-line counts (`segments/trail-data-quality`), and SHALL print a one-line summary per dataset in its log. Each candidate it writes SHALL name its dataset.

#### Scenario: Utah run
- **WHEN** an operator extracts `us-utah` with OSM, USFS, BLM and Draper
- **THEN** the run writes a quality report with a section for each of the four, and logs one summary line for each

#### Scenario: Candidate dataset
- **WHEN** `extract` writes a candidate cut from an NPS line
- **THEN** the candidate names the dataset `nps`

### Requirement: Finishing a run sends its quality report
When `stage` finishes a run, it SHALL send that run's quality report to the AppView with it, so the report replaces the region's earlier one. A run staged without a quality report SHALL finish as before and leave the region's earlier report in place.

#### Scenario: Report sent
- **WHEN** an operator stages `us-utah` with its quality report beside the candidates file
- **THEN** once the run finishes, the AppView holds that report for `us-utah`

#### Scenario: Older candidates file
- **WHEN** an operator stages a candidates file with no quality report beside it
- **THEN** the run finishes, and the AppView keeps `us-utah`'s earlier report
