# Proposal

## Why

Clubs want shared targets, such as "10,000 km in December", that members work toward together and watch grow. Club stats already count members' activities without revealing any of them, so a club goal can be built on those stats. This builds on `add-goals`.

## What Changes

- **Setting a goal.** A club's owners and admins set a goal for the club from the club page, through a form with the usual save bar. A goal has:
  - a name;
  - a measure: distance, moving time, elevation gain or activity count;
  - one of the club's sports, or every club sport;
  - a target;
  - one span, with a start date and an end date.
  The goal is written by the club, so it stays with the club when the admin who set it leaves.
- **Who sees it:**
  - Members see every goal of their club.
  - For a Public club, anyone signed in also sees the goal and the club's total.
  - Only members see who gave what and how many joined.
- **Progress** is the club's stats total over the span, counted by the stats rules: no Only me activities, no members who left the club's stats, and blocks applied. It also shows how it stands against an even pace ("1 day ahead").
- **Joining.**
  - A member joins from the club page or the empty Goals page.
  - Joining saves a goal of their own, of kind `club`, that names the club goal and is Only me by default. It changes nothing in the club's total.
  - Their share ("You gave 214 km") is their own total under the same rules, and only they are served it.
- **Where it shows** (design round option A, "a goal like your own"):
  - The Goals page gains a Club card. Each joined goal is drawn like a Distance & time goal, with its cumulative chart against the dashed pace line, plus a "You gave" tile.
  - The empty Goals page offers the clubs' goals to join.
  - The feed's goal tiles include joined club goals.
  - The club page's This week card holds a row for each goal in progress, with Join.
  - A Public club shows non-members a goal card.
  - A club goal's page shows the chart, You gave, Riders counted, Joined and the top riders, with your own row pinned.

## Capabilities

### New Capabilities
- `goals/club-goals`: who sets a club goal, how it's stored and served, its progress, a member's share, the top riders, joining, and the club goal's page.

### Modified Capabilities
- `goals/goal-records`: the `club` kind.
- `goals/goals-page`: the Club card, the clubs' goals on the empty page, and club goal tiles in the feed.
- `clubs/club-page`: club goals in the This week card, the non-member's goal card, and New club goal for owners and admins.
- `clubs/club-records`: the club space also holds `club.goal`, and the AppView indexes it.

## Impact

- **Lexicons:**
  - New: the `app.activitytracker.club.goal` record in the club space, with the club space declaration allowing it.
  - The `club` kind and a `club` reference on `goal.goal`.
  - The club goal view, plus `getClubGoals` and `getClubGoal` queries.
- **AppView:**
  - Indexes club goals from the club space.
  - Sums the stats day totals over a goal's span.
  - Serves a member's share, the joined count and the top riders by tier.
  - Adds `privacy-model.md` entries.
- **Client:**
  - On Compose and iOS: the Club card, joining, the club goal page, the club page's rows and card, New club goal, and the empty page's From your clubs.
  - `ClubGoalRepository` writes through the club's group session.
