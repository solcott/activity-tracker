# Spec Delta

## ADDED Requirements

### Requirement: A mapping may require values before any group opens
A mapping MAY list field values a feature SHALL hold before any of its open tables apply, such as `Status = EXISTING`. A feature without them SHALL be a trail for no group. Its closures SHALL still apply.

#### Scenario: Proposed trail
- **WHEN** UGRC's mapping requires `Status` `EXISTING`, and a feature has `Status` `PROPOSED` and `DesignatedUses` `Multiuse`
- **THEN** it gives no candidate

#### Scenario: Closed trail still closes
- **WHEN** a UGRC feature has `Status` `CLOSED`, which the mapping lists as closing every group, and an OSM `hike` candidate follows its line
- **THEN** it gives no candidate, and the OSM `hike` candidate is left out

### Requirement: A mapping may leave out features by a field's value
A mapping MAY list, per field, text that leaves a feature out when the field contains any of it, ignoring case, and whether a blank or missing field leaves it out. A left-out feature SHALL give no candidate, path, closure or unmatched value, and extract SHALL report how many features each dataset left out.

#### Scenario: Source copied from OpenStreetMap
- **WHEN** UGRC's mapping leaves out `DataSource` containing `OSM`, and a feature has `DataSource` `OSM [MMP]`, `Status` `CLOSED`
- **THEN** it gives no candidate and closes nothing, and extract reports "Left out 1 us-ut-ugrc features by their mapping"

#### Scenario: Blank source
- **WHEN** UGRC's mapping leaves out a blank `DataSource`, and a feature has `DataSource` ` `
- **THEN** it gives no candidate
