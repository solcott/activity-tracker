# Proposal

## Why

A club is mostly about seeing what its members are out doing. As on Strava, a club's feed shows a viewer only the member activities they could already see, so joining a club never widens anyone's audience. Athletes can also keep their activities off club feeds. Depends on `add-clubs-core`.

## What Changes

- **A Feed tab on the club page.** It shows confirmed members' activities, newest first. Each activity is filtered by the existing per-viewer rules (`visibleTo`: tier, detail categories, blocks, mutes, labels). Nothing is shown that the viewer couldn't already open from the member's profile.
- **Per-activity opt-out.** A "Show in club feeds" switch on the activity's edit form and on the save screen.
- **Default opt-out.** A "Show my activities in club feeds" setting, kept in a new `actor.clubPrefs` record in the athlete's `self` space, can be set for all clubs or per club. A new activity takes it as its default.
- **Members only.** A club feed is served only to the club's members, or to anyone when the club's members are listed to Anyone.

## Capabilities

### New Capabilities
- `clubs/club-feed`: which activities a club feed holds, to whom, in what order, and the two opt-outs.

### Modified Capabilities
- `feed/activity-visibility`: an activity gains its club-feed choice, which never widens its tier.
- `spaces/appview-syncer`: `actor.clubPrefs` is indexed from `self`.

## Impact

- Lexicons: a `clubsHidden` flag on `feed.activity`, and `actor.clubPrefs` (default and per-club overrides).
- AppView: a `getClubFeed` query that joins club members with the activity tables under `visibleTo`.
- Clients: the club page's Feed tab, which reuses the timeline card and paging, the switch on the activity form, and a Clubs section in Settings.

## Later work (not in this change)

- Filtering the club feed by sport.
- A "this week in the club" digest.
