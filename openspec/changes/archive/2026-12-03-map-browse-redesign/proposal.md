# Proposal

## Why

The pages a map opens into were redesigned (trail, segment, boards), but the maps themselves weren't. Segment browse, dive site browse, the segment map, starred segments and the full-screen route map each have their own sheet, list and controls.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Segment browse (`SegmentBrowseScreen`, iOS `SegmentBrowseView`, `MapBrowse`, `SegmentsMapView`).
  - Segment map (`SegmentMapScreen`, iOS `SegmentMapView`).
  - Starred segments (`StarredSegmentsScreen`, iOS `StarredSegmentsView`).
  - Dive site browse (`DiveSiteBrowseScreen`, iOS `DiveSiteBrowseView`).
  - Route map (`RouteMapScreen`, iOS `ActivityRouteMapView`, `RouteMapView`).
- Add one map browse pattern to DESIGN.md (the sheet, the list beside the map and the filters) that every map page follows.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `segments/segment-browse`, `segments/path-filters`, `segments/segment-favorites`, `segments/segment-map-viewer`: browse and map layout.
- `dive-sites/site-browse`: the same pattern for dive sites.
- `feed/route-map-viewer`: the full-screen route map.

## Impact

`feature/segment`, `feature/divesite`, `feature/map` UIs, the shared map in `app/common/ui`, the matching iOS screens, fixtures, screenshots and snapshots.
