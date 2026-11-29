# Spec Delta

## ADDED Requirements

### Requirement: Admins see each dataset's quality
The Segments page SHALL have a Datasets view listing every dataset with imported lines: its fit with fitted and unfitted line counts, its correction rate per trail detail, and, from the latest quality report of each region it was imported in, its agreement with other datasets, completeness, freshness, suspect-line counts and that report's date. It SHALL NOT show any athlete count below `SEGMENT_ACTIVE_ATHLETES`, any single effort's distance, or any voter.

#### Scenario: Draper row
- **WHEN** an admin opens the Datasets view after a `us-utah` run with Draper
- **THEN** Draper's row shows its fit, correction rates, agreement with OSM, completeness, freshness, suspect lines and the run's date

#### Scenario: No fit yet
- **WHEN** no Draper line has enough athletes for a fit
- **THEN** Draper's row says it has no fit yet, and shows no athlete count

### Requirement: Admins see a dataset's worst-fitting segments
From a dataset's row, admins SHALL open its published segments with a fit, worst fit first, paged at most 50 a page, each showing its fit and linking to its segment page. Only segments the AppView would serve to a signed-out viewer SHALL be listed, and staged candidates SHALL NOT be listed.

#### Scenario: Worst first
- **WHEN** an admin opens Draper's worst-fitting segments
- **THEN** the segment with the largest fit is first, and each row links to its segment page

#### Scenario: Withheld segment
- **WHEN** a Draper segment is taken down by a label
- **THEN** it isn't listed
