# Proposal

## Why

The profile was redesigned, but the lists that lead to and from it weren't:
- **Search, Followers and Following** are bare rows of an initial, a name and a handle. Nothing says how you're connected or what the person does.
- **Follow requests and Activity invites** are two separate pages, each with two pill buttons on every row.
- **Join activity** is a stock form with a paragraph about what accepting copies.

## What Changes

The direction is chosen: lists by relationship, plus one Inbox. It applies on Compose (Android, desktop, web) and SwiftUI.

- **One person row, everywhere a person is listed:**
  - avatar, name, handle;
  - a quiet relationship badge (Mutual, Follows you, You follow) where the list isn't already sectioned by it;
  - the sports they list, as icons;
  - their latest activity the viewer may see (sport, when, distance);
  - an inline Follow / Following (Requested for an approve-followers account).
- **Search** (`AthleteSearchScreen`, iOS `AthleteSearchView`):
  - before typing, recent searches (people searched for or opened lately, kept on this device only, with Clear and a remove per row);
  - results sectioned You follow and Others.
- **Followers and Following** (`FollowListScreen`, iOS `FollowListView`): sectioned by relationship (Followers: Mutual, Follows you; Following: Mutual, You follow), each with its count. Removing a follower stays as today.
- **Inbox** (replaces the profile's separate Follow requests and Activity invites entries):
  - one entry on the athlete's own profile with the combined count;
  - a page leading with how many are waiting, then Follow requests and Activity invites as decision cards: the person row, what they ask, Decline and Approve or View;
  - each kind's Declined list folded at the end.
  - Declines stay private, as today.
- **Join activity** (`AcceptInviteScreen`, iOS `AcceptInviteView`): who added you, then the shared activity form (`record-import-redesign`). Your-own-copy text is one line with More, and Decline is a quiet text action.
- **Block list** (`BlockListScreen`, iOS `BlockListView`, blocked and muted): person rows with Unblock or Unmute in place of Follow, and no recent activity.
- **DESIGN.md** gains three rules: the person row, relationship sections, and the Inbox as where everything someone asks of the athlete waits.

## Capabilities

### New Capabilities
- `graph/people-inbox`: the Inbox page and entry, combining follow requests and activity invites, its count and its decision cards.
- `graph/recent-searches`: recent athlete searches kept on the device.
- `graph/people-lists`: what a listed person shows (relationship, sports, latest activity the viewer may see, the follow action), how follow lists are sectioned, and the AppView serving the latest activity with each listed person.

### Modified Capabilities
- `graph/follow-requests`: requests are answered in the Inbox, and the profile's entry is the Inbox's.
- `feed/activity-invites`: invites are answered in the Inbox; Join activity uses the shared activity form.

## Impact

- **AppView:** the actor views used by search, the follow lists, requests and the block lists need the latest activity the viewer may see (sport, start, distance), checked through `visibleTo`. That means a new `profileViewBasic` field with its lexicon, Kotlin model, indexer query and views, following the `lexicon-change` skill. Sports are already served (`profileView.sports`).
- **Client:** recent searches in local storage per account (DataStore or Room).
- **UI:** `feature/search`, `feature/profile` (follow lists, requests, block list) and `feature/invites` UIs. An Inbox screen with its link (`app/links`). Profile entries on both platforms.
- **Shared parts:** a shared person row in `:app-common-ui` and `iosApp/iosApp/Design`.
- **Tests:** fixtures, Android screenshots and iOS snapshots.

Mockups (not committed): `.impeccable/mocks/decision/ppl-compare.html`.
