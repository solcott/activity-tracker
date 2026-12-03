# Design

## Context

The activities already live where they belong: Public ones in the athlete's repo, the rest in tier spaces the AppView syncs. `visibleTo` decides each viewer's access, and `getTimeline` pages over it. Club membership comes from `club_members` (`add-clubs-core`). Nothing here stores an activity in a club space.

## Goals / Non-Goals

**Goals:** a club feed that is exactly "members' activities ∩ what this viewer can see ∩ not opted out", served fast enough to page like the timeline.

**Non-Goals:** a club audience tier. That was rejected with the user: the club feed works as Strava's does. Also out of scope: ranking, and posts in the feed (`add-club-discussions`).

## Decisions

- **The feed is a filtered view, not a copy.** The query is `club_members ⋈ activities` under `visibleTo(viewer)`, minus opted-out activities. This avoids a second store of activities, and a tier change or deletion takes effect at once. *Alternative:* fan out on write into a `club_feed` table. That is faster to read, but every visibility, label and opt-out change would have to be propagated, so it is deferred unless the query is too slow at scale.
- **The per-activity flag is on the activity record itself (`clubsHidden`, public).** It reveals only "hidden from clubs", which is harmless. It travels with the activity across tiers. *Alternative:* a list in `self`. That's private, but it would need a join per activity and would drift from the activity.
- **The default is in `actor.clubPrefs` in `self`.** The AppView already indexes `self`. The client applies the default when creating an activity, and the AppView also honours a per-club `hidden` override when serving, so turning a club off hides past activities too.
- **Membership is checked at serve time.** An activity a member recorded before joining shows, as on Strava. An activity from someone who has left stops showing.
- **UI.** The club page gets Feed and About tabs under its header (About holds About, Rules and Members). Members land on Feed and non-members on About. The Feed reuses the timeline's activity card and `ui/content-loading`, and its empty state reads "No activities you can see yet". Settings → Clubs uses summary strips (DESIGN.md Strips): one strip for the default, plus one row per club with a switch. The Member menu also has "Show my activities here", the same per-club choice. Show in club feeds is a switch row inside the forms' Who sees it strip, shown only to athletes in a club. On Feed, the header folds into one identity row (avatar, name, place and members, Member menu), and a Feed | About segmented control pins under the bar as the cards scroll, on every platform (`AppSegmentedControl`; iOS a segmented `Picker`), as the profile's Activities / Posts switch is. About keeps the full header with the mosaic. The user chose all of this on 2026-12-03, picking the segmented control over underline tabs so the club page matches the profile and iOS stays native.

## Risks / Trade-offs

- [The join can be slow for big clubs] → Use `activities(author_did, sort_at)` and `(author_did, started_at)`, which already exist, and page by cursor. Measure with 5k members before considering fan-out.
- [Athletes may not realise a Public activity shows in clubs] → The first time they join a club, a one-line footer on the switch explains it.

## Open Questions

- Whether a muted member is dropped from the club feed as well as the timeline. Proposed: yes, mutes apply.
