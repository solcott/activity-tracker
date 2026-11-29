# Spec Delta

## MODIFIED Requirements

### Requirement: Each served detail says where it came from
The segment view SHALL carry, for each detail in its `trail`, its source: `community` with the number of distinct riders whose up votes adopted it, else the importer's recorded source for that attribute (`osm`, `usfs`, `nps`, `blm` or `local`), else `imported`.

#### Scenario: Imported from the Forest Service
- **WHEN** an importer segment's width came from Forest Service data
- **THEN** its view's sources give `usfs` for width

#### Scenario: Older record
- **WHEN** an importer segment's record holds no sources
- **THEN** its view's sources give `imported` for each of its details

#### Scenario: Imported from a mapped dataset
- **WHEN** an importer segment's dog rule came from Draper City's trails
- **THEN** its view's sources give `local` for dog

### Requirement: Each Trail details row shows its source
On the Segment page each Trail details row SHALL show its source under its value: "OpenStreetMap", "Forest Service", "Park Service", "BLM", "Local trail data" or "Imported", or a "Community · N riders" badge. A row with open suggestions SHALL add "N suggestions". A may-have-changed detail SHALL read "Riders report this may have changed". Above the cards, the page SHALL show when the details were last confirmed, by month, if served.

#### Scenario: Community row
- **WHEN** a segment's surface is a community value adopted by 12 riders
- **THEN** its Surface row shows "Community · 12 riders"

#### Scenario: Pending suggestion
- **WHEN** a segment's dogs value has 1 open suggestion
- **THEN** its Dogs row shows "1 suggestion"

#### Scenario: Detail from a mapped dataset
- **WHEN** a segment's served sources give `local` for dog
- **THEN** its Dogs row shows "Local trail data" under its value
