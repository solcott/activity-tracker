# Proposal

## Why

The activity page was redesigned, but the forms that change an activity weren't. DESIGN.md's Read and edit rule says a read view and its edit form share an anatomy, and Edit activity doesn't follow it yet. Trim, combine and adding people are also stock screens.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Edit activity (`EditActivityScreen`, iOS `EditActivityView`, `ActivityFormSections`, `VisibilityFormSections`), as strips that mirror the activity page.
  - Trim (`TrimScreen`, iOS `TrimActivityView`).
  - Combine picker (`CombinePickerScreen`, iOS `CombinePickerView`, `EditCombinationSheet`).
  - Add people (`AddPeopleScreen`, iOS `AddPeopleView`).

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `feed/activity-text`, `feed/activity-visibility`, `feed/detail-visibility`: the edit form's layout.
- `feed/activity-trim`, `feed/combined-activities`, `feed/activity-invites`: those screens' layouts.
- `ui/card-pages`: Read and edit gets its activity case.

## Impact

`feature/edit`, `feature/trim`, `feature/detail` (combine picker), `feature/invites` UIs, the shared details form in `app/common`, the matching iOS screens, fixtures, screenshots and snapshots.
