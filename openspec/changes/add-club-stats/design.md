# Design

## Context

The AppView holds Public activities from repos, and Followers and Mutuals activities from tier spaces. Each activity's figures sit on the record, or in `feed.activityDetails` when the athlete narrowed a detail category. Strava's club leaderboards count every non-private activity, whatever the viewer's follow status. The user chose that model: stats are handled differently from the feed, with an opt-out.

## Goals / Non-Goals

**Goals:**
- Totals and leaderboards no viewer can turn back into a hidden activity.
- An opt-out that applies at once.
- Weeks that follow each athlete's own week start.

**Non-Goals:**
- Per-activity drill-down from a stat. The feed covers that, within visibility.
- Heart rate or power stats.

## Decisions

- **Which activities count.** Public, Followers and Mutuals count, and Only me never does.
  - Leaderboards show a member's weekly total, never an individual activity, its time or its place.
  - *Alternative:* counting only what the viewer can see. Each viewer would see different totals, and a club would have no shared number. The user rejected that.
- **Detail categories.** A figure in a category narrower than the activity's tier is left out of the totals: distance for Map or Pace/Speed narrowed, elevation for Map narrowed. Otherwise a total could reveal what the athlete hid. The leaderboard footnote reads "Totals count only figures members share".
- **Opt-out.** `actor.clubPrefs.stats` takes `listed` (the default) or `hidden`, with per-club overrides. Hidden removes the member from every board and their activities from every total. The member still sees the club's totals.
- **Storage.** A `club_member_weeks` table keyed by club, member, sport group and ISO week (Monday, UTC), incremented and decremented by the indexer on activity changes and rebuilt for a member on join, leave or opt-out change. Club totals are sums over it.
  - *Alternative:* computing on read. That's too slow for "all time" in large clubs.
- **Who may see stats:** the same people who may see the club's members (clubs/club-membership).
- **UI.**
  - The hero row is three `AppStat`s for the selected period and sport, value over label.
  - Period and sport chips sit above.
  - The leaderboard is a list card of rows: rank, avatar, name and the value, with tabular figures. The viewer's own row is tinted as the "you" marker (DESIGN.md Interactive highlight), and podium ranks use the amber that DESIGN.md allows for a podium.

## Risks / Trade-offs

- [Totals reveal Followers activity volume to non-followers] → This is intended and matches Strava. The opt-out sits one tap from the Stats tab, and the first-join explainer names it.
- [Week boundaries differ by time zone] → Use the activity's local start date, which is already stored for start-time display.
- [Abuse: fake distance to top the board] → Speed caps per sport group (already used by segment leaderboards) exclude implausible activities.

## Open Questions

- Whether club admins can choose which metrics lead their club's Stats tab.
