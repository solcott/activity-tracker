# Spec Delta

## ADDED Requirements

### Requirement: Published segments carry their mapped features
A segment the importer publishes SHALL hold its candidate's mapped features in `features` when it has any. Refining SHALL replace a published segment's `features` with its candidate's when they differ, and remove them when the candidate has none. The AppView SHALL index `features` only from the importer's records.

#### Scenario: Segment written with features
- **WHEN** `publish` publishes a candidate listing `us-ut-draper:TC_7`
- **THEN** its `feed.segment` holds `features` with `us-ut-draper:TC_7`

#### Scenario: Already published OSM segment
- **WHEN** an OSM segment in Corner Canyon was published before Draper was imported, and a later `refine` finds its candidate lying along `us-ut-draper:TC_7`
- **THEN** the segment is rewritten under the same key with those `features`
