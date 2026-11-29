# Spec Delta

## ADDED Requirements

### Requirement: A candidate lists the mapped features it lies along
Each candidate SHALL list, as `<dataset id>:<key>`, every mapped dataset feature whose line it lies along (by the same test that leaves out OSM candidates along an agency closure), whatever the candidate's source, in its direction of travel, at most 64. A candidate along none SHALL list none.

#### Scenario: OSM candidate on a Draper trail
- **WHEN** an OSM `ride` candidate follows the line of Draper feature `TC_7`
- **THEN** its entry lists `us-ut-draper:TC_7`

#### Scenario: Mapped candidate
- **WHEN** a Draper candidate follows features `TC_5` then `TC_7`
- **THEN** its entry lists `us-ut-draper:TC_5` and `us-ut-draper:TC_7`, in that order

#### Scenario: Outside every dataset
- **WHEN** a Vermont candidate lies along no mapped feature
- **THEN** its entry lists none
