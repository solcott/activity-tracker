# Design

## Context

Club stats already exist (`clubs/club-stats`). The AppView keeps `athlete_day_totals`: each athlete's counted activities summed per club stat sport and local day. `api/ClubStatsViews.kt` reads those totals over a `DayWindow`. It applies membership, listing, blocks and takedowns when it reads, and serves stats to confirmed members only.

Goals (`goal.goal`) live in the athlete's repo or tier spaces, and `GoalViews` serves them.

A club writes its own records through its group session (`ClubSignIns`): its profile in the club space, and its events in the events space. The club space follows meta's audience. It is public when meta is, and otherwise members read it.

Package layering: `:core-data-goals` sits above `:core-data-clubs`, so goals code may use the club's group session.

The design round on 2026-12-11 chose option A, "a goal like your own" (`.impeccable/mocks/decision/club-goals-a.html`, with `club-goals-shared.html`).

## Goals / Non-Goals

**Goals**
- Club goals ride on the stats day totals, so they count exactly what stats count.
- The joined goal is an ordinary `goal.goal`, so the Goals page, the feed tiles and visibility work as they already do.

**Non-Goals**
- Repeating club goals ("every month").
- Say when it's met for a club goal.
- Goals counted only from members who joined.
- Notifications when a club goal is set or met.
- Club goals on Clubs home.
- Mark-style club goals.

## Decisions

### 1. `club.goal` lives in the club space, written by the club
`app.activitytracker.club.goal` is a TID-keyed record with these fields:
- `name`
- `measure`: `distance`, `movingTime`, `elevationGain` or `count`
- `sport`: a club stat sport, or absent for every club sport
- `target`: an integer
- `start` and `end`: local dates
- `createdAt`
- `endedAt`, optional

It is written into the club's `app.activitytracker.space.club` copy through the club's group session, and the space declaration's `collections` gains it.

Why the club space:
- Its audience matches who may see a goal. A Public club's meta is public, so the record is readable by anyone, and the AppView serves the total only to signed-in viewers. A members-only club's goal is readable by members only.
- Every club has a club space. The events space exists only once events are on.
- The discussions space is members-only, so a Public club's goal couldn't be read there.

Alternatives considered:
- A repo record: it would make a members-only club's goal public.
- The events space: it is optional and members-only.

Role checks: the client offers New club goal and its menu actions only to owners and admins. The AppView indexes `club.goal` only from the club's own copy (`club-records`). Owners and admins hold the group session that writes that copy. A moderator's session can't write it, so a goal can't be set by any other role.

### 2. The joined goal is `goal.goal` of kind `club`
`goal.goal` gains:
- the `club` kind;
- a `club` object holding a `strongRef` to the `club.goal`.

A club-kind goal carries no target, measure, period or sports of its own. Views fill those in from the club goal, so a change to the club goal shows everywhere at once. The joined goal defaults to Only me and moves by visibility like any goal.

Leaving the goal deletes this record. The client allows one joined goal per club goal. The AppView serves only the oldest one if a member somehow has two.

### 3. Progress from `athlete_day_totals` over the goal's window
`ClubStatsViews`' totals helpers gain a window from a club goal's `start` to its `end`, clipped to today for progress. They also gain a measure that may sum several sports (every club sport).

Progress is computed when it's read, for the viewer. It is the club's listed members that the viewer's leaderboard shows (the stats `shownTo`), summed over the window. That is one aggregate query over day rows: at most 366 days times the members, already indexed by (did, sport, day). Nothing new is stored and nothing needs recomputing when membership, listing or blocks change.

- **Pace:** the target times the elapsed fraction of the span's days, turned into whole days ahead or behind with the same helper `goals/goal-progress` uses (moved to shared code if it isn't already).
- **Top riders:** the stats leaderboard ranking over the goal's window, with its paging and pinned own entry.
- **Share:** the viewer's own row over the same window, served only when the viewer is the goal's owner.

### 4. Who is served what
| Viewer | Goal and total | Top riders, joined count | Share |
|---|---|---|---|
| Confirmed member | yes | yes | own only |
| Signed-in non-member, Public club | yes | no | no |
| Anyone else, or the club taken down, Limited or Unavailable | refused | refused | refused |

- **The joined count** counts indexed club-kind goals naming the club goal, across every tier. It is a count derived from private data, which `privacy-model.md` allows as totals and counts.
- **A club-kind goal on someone's profile** is served by its own tier. Its embedded club goal view is included only when the viewer passes the table above.

### 5. Queries and views
New queries:
- `app.activitytracker.club.getClubGoals(club)`: the club goals in progress, upcoming and ended in the last 30 days, each a `clubGoalView`.
- `app.activitytracker.club.getClubGoal(uri, cursor?)`: one `clubGoalView` with `riders`, a page of ranked entries plus the viewer's own entry, served to members.

`clubGoalView` carries:
- `uri`, `cid` and the basic club;
- the record's fields;
- `total`, `contributors`, `paceDays` and `status` (`upcoming`, `inProgress`, `met`, `missed`, `ended`);
- `joined`, for members only;
- `viewer`, holding the viewer's joined goal URI, `share` and `listed`.

`goal.defs#goalView` gains an optional `clubGoal` (a `clubGoalView`) for the `club` kind, with `removed` or `notMember` states when it can't be served.

These are generated namespaces (`club`, `goal`), so the Kotlin comes from `:tools-lexicon`.

### 6. Client
Repository:
- `ClubGoalRepository` lives in `:core-data-goals`. It reads the two queries.
- It writes `club.goal` through the club's group session, the way `ClubRepository` writes the profile.
- Joining and leaving go through `GoalRepository`'s outbox as any goal write.

Screens in `feature/goals`:
- `ClubGoalScreen(uri)`, the club goal's page;
- `NewClubGoalScreen(club, uri?)`, the form, which also handles Change.
- The Goals page's Club card and the empty page's From your clubs come from the presenter already there, reading `getClubGoals` for each of the athlete's clubs on the empty page only.

Feature `club`:
- the This week card's goal rows and the non-member card;
- New club goal in the member menu;
- Set a club goal in the card.
All of these open the goals screens through `feature/goals/api`.

The rows reuse the goals module's pace bar and cumulative chart. Those move to `:app-common-ui` and `iosApp/iosApp/Design` once the club page draws them, as the Clubs brief asks for anything drawn a second time.

### 7. Indexing
A new `ClubGoalIndex` follows `ClubEventIndex`:
- it accepts `club.goal` only from the club's own copy of its club space;
- it upserts on create and update and deletes on delete;
- it validates the input: the name's length, a span of at most 366 days, a sport among `ClubStatSport.all`, and "other" with time or count only.

Migration V117 adds `club_goals`: `uri`, club `did`, `rkey`, `cid`, the fields above, and `indexed_at`. The `goals` table gains `club_goal_uri`, indexed, for the joined count and the lookup.

## Risks / Trade-offs

- **A member-heavy club over a year-long span makes a sum over many day rows.** → It is one grouped query on the existing primary key. Cap spans at 366 days. Measure on the local stack with a seeded club of 500 members and add a per-request cache of the shown members if needed.
- **A Public club's goal record is readable by anyone in its space, though the AppView serves the total only to signed-in viewers.** → The record holds only the name and target, which the club chose to publish. The total is derived and served only by the AppView.
- **An admin can lower the target after the span ends to turn a miss into a met.** → An ended goal's target is frozen: the form refuses changes after `end`, and the AppView judges an ended goal against the target its record had at `end` (it keeps `target_at_end`).
- **Joined goals pointing at a deleted club goal pile up.** → They say "This club goal was removed" with Delete, and their own Goals card lists them under Ended.

## Migration Plan

All additive:
1. Lexicons, with the club space declaration republished.
2. The AppView: migration V117, the index and the queries.
3. Clients.

Older clients list a club-kind goal as "A goal from a newer version" (`goal-records`), and older AppViews ignore `club.goal`. Rollback leaves the records in place, unserved.
