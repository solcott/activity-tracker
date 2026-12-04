# Proposal

## Why

A club wants to see what it did together: kilometres ridden this week, metres climbed, who's putting in the miles. Stats work differently from the feed. They are totals, not activities, so they count every member's Public, Followers and Mutuals activities whatever the viewer could open, the way Strava's club leaderboards do, and an athlete can leave them altogether. Builds on `add-clubs-core` and `add-club-activity-feed` (both done), and extends the `actor.clubPrefs` record the feed introduced.

## What Changes

- **A Stats view on the club page.** The page's control becomes Feed | Stats | About, and Stats is offered to the same viewers as Feed.
  - The view opens with three figures for the chosen sport and period: distance, moving time and elevation gain, then how many activities and members they come from.
  - Below them is a leaderboard of members ranked by distance, moving time or elevation gain. The viewer's own place is pinned under it when it falls outside the rows shown.
  - Three menu chips choose the sport, the period (This week, Last week, This month, This year, All time) and what to rank by. The board and the totals always share one sport and period.
- **What counts.** An activity counts when all of these hold:
  - it belongs to a confirmed member who is listed in the club's stats
  - its tier is Public, Followers or Mutuals (Only me never counts)
  - it isn't a second recording of another activity
  - it isn't taken down
  - its average speed is within its sport's cap
  Each activity counts by its local start date. Weeks start on Monday.
- **Opting out.** "List me in club stats" is a new choice in `actor.clubPrefs`, for every club and for each club. A member who isn't listed is on no board, and their activities leave the club's totals. Being kept off club feeds (`clubsHidden`) doesn't change stats.
- **Settings → Clubs.** It gains the stats default beside the feed default. Each club becomes a summary strip holding its two switches, Feed and Stats. The Member menu gains "List me in this club's stats".
- **Privacy statement.** CLAUDE.md's data-flow paragraph says the AppView serves club totals and ranks, computed from non-public activities, to a club's readers, and nothing else of those activities.

## Capabilities

### New Capabilities
- `clubs/club-stats`: covers:
  - what counts
  - the sports, periods and figures
  - the leaderboard's rules
  - the opt-out
  - who may read stats
  - the Stats view

### Modified Capabilities
- `clubs/club-feed`: changes in three places:
  - the page's control gains Stats
  - the folded header applies on Stats too
  - Settings → Clubs and the Member menu gain the stats choice
- `spaces/appview-syncer`: the AppView also uses `actor.clubPrefs` to leave athletes out of club stats.

## Impact

- **Lexicons:**
  - `club.getClubStats` (club, sport, period → the totals and the sports the club has)
  - `club.getClubLeaderboard` (club, sport, period, rank by, limit, cursor → entries, the viewer's own entry, cursor)
  - `statsHidden` and `statsHiddenClubs` in `actor.clubPrefs`
- **AppView:**
  - a migration adding per-athlete daily and monthly totals per club sport, recomputed from `activities` whenever an athlete's activities change
  - the stats choices on `club_prefs`
  - the two views and their routes, refused to the same viewers as `getClubFeed`
- **Clients:**
  - the Stats view in `ClubUi` and `ClubPage.swift`
  - `ClubPrefsRepository`'s stats choices
  - the Settings → Clubs strips
  - the Member menu choice
  - samples, tests, screenshots and snapshots

## Later work (not in this change)

- A club filter on segment leaderboards, beside the brackets in `segments/leaderboard-brackets`.
- Club challenges: a monthly distance or elevation goal with progress, and badges.
- Club Mayors on segments.
- Letting club admins choose which sport their Stats view opens on.
