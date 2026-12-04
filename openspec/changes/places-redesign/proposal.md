# Proposal

## Why

The trail page was redesigned, but the dive site page, the other place page, wasn't, so the two disagree. Creating a segment or dive site, the trail reports list and the trail photos page are also stock screens.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Dive site (`DiveSiteScreen`, iOS `DiveSitePage`), matching the trail page's anatomy.
  - Create dive site (`CreateDiveSiteScreen`, iOS `CreateDiveSiteView`).
  - Create segment (`CreateSegmentScreen`, iOS `CreateSegmentView`).
  - Trail reports (`TrailReportsScreen`, iOS `TrailReportsView`).
  - Trail photos (`TrailPhotosScreen`, iOS `TrailPhotosView` in `TrailReportsView.swift`).
  - Place names (iOS `PlaceNamesSection`, `ProposePlaceNameSheet`) where they appear on these pages.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `dive-sites/site-records`, `dive-sites/site-conditions`, `dive-sites/site-names`, `dive-sites/site-creation`: the dive site page and its form.
- `segments/segment-creation`, `segments/trail-reports`: those screens' layouts. (`segments/path-media` has no screen requirement, so it is unchanged.)

## Impact

`feature/divesite`, `feature/segment` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
