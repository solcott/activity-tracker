# Proposal

## Why

A club wants to see what it did together: kilometres ridden this week, metres climbed, who's putting in the miles. Stats are deliberately different from the feed. They are totals, not activities, so they can count more than a viewer could open, and athletes can leave them altogether. Depends on `add-clubs-core`, and shares `actor.clubPrefs` with `add-club-activity-feed`.

## What Changes

- **A Stats tab on the club page.**
  - Club totals per sport group for this week, last week, this month, this year and all time: distance, moving time, elevation gain and activity count.
  - A weekly leaderboard per sport group ranking members by distance, time or elevation.
- **What counts:** confirmed members' activities whose tier is Public, Followers or Mutuals. Only me never counts.
- **Opt-out:** "List me in club stats", all clubs or per club, in `actor.clubPrefs`. An athlete who opts out isn't on leaderboards, and their activities leave the club totals.
- **Detail categories:** only the activity's core figures are counted. A figure the athlete put in a narrower detail category (for example Pace/Speed) is never derived back from a total.
- **The athlete's own row:** members see their own row and rank even when it falls outside the top of the leaderboard.

## Capabilities

### New Capabilities
- `clubs/club-stats`: what counts, the periods and sports, leaderboard rules, the opt-out, and who may see stats.

### Modified Capabilities
- `spaces/appview-syncer`: `actor.clubPrefs` gains a stats choice, which this change reads.

## Impact

- AppView: weekly aggregates per club, sport group and member, recomputed incrementally when an activity is indexed, deleted or changes tier, and when a member joins or leaves.
- Lexicons: `club.getClubStats`, `club.getClubLeaderboard`, and a stats field in `actor.clubPrefs`.
- Clients: the Stats tab and a stats strip in Settings → Clubs.

## Later work (not in this change)

- A club filter on segment leaderboards, beside the brackets in `segments/leaderboard-brackets`.
- Club challenges: a monthly distance or elevation goal with progress, and badges.
- Club Mayors on segments.
