# Proposal

## Why

A club's page grew tab by tab (Feed, Discussions, Stats, About), each built when its change landed. `add-club-events` adds Events and a scrolling view row. The page as a whole was never designed against the app's redesigned vocabulary (DESIGN.md), and its header, tabs and thread page read as separate pieces. This is group 11 of the redesign tracker (`.impeccable/redesign-status.md`).

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction this change's Impeccable decision round chooses:
  - The club page (`ClubScreen`, iOS `ClubPage` and `ClubDiscussions`): the header, the main action by membership state, and the Feed, Discussions, Stats and About views. The Events view is taken as `add-club-events` designed it.
  - The thread page (`ClubThreadScreen`, iOS `ClubThreadPageView`).
- The look may change, so long as it stays consistent with the app's other redesigns and DESIGN.md.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `clubs/club-page`: the page's content and its states.
- `clubs/club-membership`: where the join, request, invite and member controls sit.
- `clubs/club-feed`: the header and view row.
- `clubs/club-stats` and `clubs/club-discussions`: their views' layouts.

## Impact

`feature/club` UIs (`ClubUi`, `ClubFeedUi`, `ClubStatsUi`, `ClubDiscussionsUi`, `ClubThreadUi`, `ClubSection`), the matching iOS screens, fixtures, screenshots and snapshots, and DESIGN.md's "A page's views". Behaviour is unchanged. This change should land with or after `add-club-events`, so the view row is built once.
