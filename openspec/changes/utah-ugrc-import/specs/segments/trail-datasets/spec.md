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
