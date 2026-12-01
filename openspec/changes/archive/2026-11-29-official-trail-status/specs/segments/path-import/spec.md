# Spec Delta

## ADDED Requirements

### Requirement: Paths carry their mapped features
Each path in the paths file SHALL list the mapped dataset features its line lies along, as candidates do, including those of an agency path it absorbs, at most 256. `publish-paths` SHALL write them as the path's `features` and refresh them as it refreshes its other fields.

#### Scenario: OSM path absorbs a Draper trail
- **WHEN** the OSM path "Oak Vista Trail" covers Draper's Oak Vista Trail, so only the OSM path is written
- **THEN** the OSM path lists `us-ut-draper:TC_7`

#### Scenario: Features refreshed
- **WHEN** a newer paths file lists a published path's features where its record has none
- **THEN** the path is rewritten under the same key with those `features`
