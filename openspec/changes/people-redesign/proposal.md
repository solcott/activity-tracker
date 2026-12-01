# Proposal

## Why

The profile was redesigned, but the lists that lead to and from it weren't: search, followers, requests, blocks and invites. They're stock lists, each with its own row layout, avatar size and action placement.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Athlete search (`AthleteSearchScreen`, iOS `AthleteSearchView`).
  - Follow list (`FollowListScreen`, iOS `FollowListView`).
  - Follow requests (`FollowRequestsScreen`, iOS `FollowRequestsView`).
  - Block list (`BlockListScreen`, iOS `BlockListView`).
  - Activity invites and Accept invite (`ActivityInvitesScreen`, `AcceptInviteScreen`, iOS `ActivityInvitesView`, `AcceptInviteView`).
- Add one person row to DESIGN.md (avatar, name over handle, badge and trailing action), shared by these lists.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `graph/follow-requests`, `graph/blocks`, `graph/mutes`: those lists' layouts.
- `feed/activity-invites`: the invites list and the accept page.

## Impact

`feature/search`, `feature/profile` (follow lists, blocks), `feature/invites` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
