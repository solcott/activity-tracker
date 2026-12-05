# Proposal

## Why

Clubs shipped (add-clubs-core) after most of the app was redesigned, and it was built on the stock pieces. The app's other redesigns gave it one vocabulary: strips, mosaic-led cards, person rows, the Inbox and notices (DESIGN.md). Clubs home and club search are the way into clubs, and they don't use that vocabulary yet. This is group 10 of the redesign tracker (`.impeccable/redesign-status.md`).

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction this change's Impeccable decision round chooses:
  - Clubs home (`ClubsHomeScreen`, iOS `ClubsHomeView`): your clubs, waiting invites, Near you, Create club. It also makes room for `add-club-events`' Coming up.
  - Club search (`ClubSearchScreen`, iOS `ClubSearchView`).
- The club row, now drawn on both, becomes one shared piece.
- The look may change, so long as it stays consistent with the app's other redesigns and DESIGN.md.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `clubs/club-page`: the Clubs tab's layout (its "A Clubs tab" requirement).
- `clubs/club-search`: the search screen's layout.
- `clubs/club-invites`: how waiting invites show on Clubs home.

## Impact

`feature/club` UIs (`ClubsHomeUi`, `ClubSearchUi`), the matching iOS screens, fixtures, screenshots and snapshots, and DESIGN.md for any new shared piece. Behaviour (what loads, who sees what, joining) is unchanged.
