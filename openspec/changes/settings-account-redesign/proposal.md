# Proposal

## Why

The zone pages and threshold history inside Settings were redesigned, but the Settings root and its other pages weren't. Their rows now come from `AppListRow`, but the pages around them still use stock layouts, so Settings changes look from page to page.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Settings (`SettingsScreen`, iOS `SettingsView`).
  - Account (`AccountScreen`, iOS `AccountView`, `AccountRow`).
  - Activity defaults (`ActivityDefaultsScreen`, iOS `ActivityDefaultsView`).
  - Privacy zones (`PrivacyZonesScreen`, iOS `PrivacyZonesView`).
  - Segments & groups (`SegmentsAndGroupsScreen`, iOS `SegmentsAndGroupsView`).
  - Leave and Left elsewhere (`LeaveScreen`, `LeftElsewhereScreen`, iOS `LeaveView`, `LeftElsewhereView`).

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `ui/settings-layout`: the root list and its pages.
- `auth/account-page`, `auth/leaving`, `profile/privacy-zones`: those pages' layouts.

## Impact

`feature/settings` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
