# Proposal

## Why

Gear's lists, item pages and editors are stock screens. They don't use the strips, stat order or Read and edit anatomy that the redesigned profile and zone pages use, though gear usage (distance, time, activities) is just the kind of figure the Stat Block was made for.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Gear list (`GearListScreen`, iOS `GearListView`).
  - Gear item (`GearScreen`, iOS `GearItemView`, `GearItemSheets`).
  - Edit gear (`EditGearScreen`, iOS `EditGearView`, `GearEditorSheets`).
  - Gear collection and its editor (`GearCollectionScreen`, `EditGearCollectionScreen`, iOS `GearCollectionView`, `EditGearCollectionView`, `GearCollectionsSection`).
  - Ignored sensors (`IgnoredSensorsScreen`, iOS `IgnoredSensorsView`).

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `gear/gear-items`, `gear/gear-collections`, `gear/gear-usage`, `gear/gear-components`, `gear/gear-sensors`: the presentation each one specifies.

## Impact

`feature/gear` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
