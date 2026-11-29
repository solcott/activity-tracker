# Spec Delta

## ADDED Requirements

### Requirement: Colorado has a region preset
The repository SHALL keep a `us-colorado` preset naming Geofabrik's Colorado extract, the box from 109.06°W 36.99°N to 102.04°W 41.00°N, the Forest Service, Park Service and BLM, the mapped datasets `us-co-jeffco-open-space` and `us-co-denver-trails`, and the language `en`.

#### Scenario: Import Colorado by name
- **WHEN** an operator runs the import script with only `us-colorado`
- **THEN** it fetches Colorado's OpenStreetMap extract, its Forest Service, Park Service and BLM trails, Jefferson County's and Denver's trails and the terrain tiles over its box, and then extracts, stages, publishes and refines `us-colorado`

#### Scenario: Jefferson County candidate credited
- **WHEN** `publish` publishes a ridden candidate from Jefferson County's open space trails
- **THEN** its `feed.segment` has `source` `agency`, `license` `public-domain` and the attribution "Jefferson County"
