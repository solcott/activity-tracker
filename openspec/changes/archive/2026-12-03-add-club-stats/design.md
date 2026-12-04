# Design

## Context

What exists today:

- **Club feed.** `add-club-activity-feed` gave the club page a Feed beside About, behind a two-choice segmented control. It added `actor.clubPrefs` in each athlete's `self` space, which the AppView indexes into `club_prefs` and `club_pref_hidden`. It added `club.getClubFeed`, served to a club's confirmed members, and to anyone when the club lists its members to Anyone.
- **Figures.** Every activity row in `activities` holds its tier (`visibility`) and its figures (`distance`, `moving_time`, `elevation_gain`). `started_on` holds its local start date as an epoch day, from the record's UTC offset. `recording_of` marks a second recording of another activity.
- **Figures are never narrowed.** Distance, moving time and elevation are core record fields (`DetailCategory.CORE_RECORD_FIELDS`): they always sit at the activity's own tier and never move to a narrower `feed.activityDetails`. So the old open question about narrowed figures is gone. A total built from these columns uses only what the activity's tier already holds.
- **Segment boards.** They already have:
  - period tokens (`thisWeek`, `lastWeek`, `thisMonth`, `thisYear`, `allTime`), counted by local date against the AppView's current UTC date, with weeks from Monday
  - speed caps per sport group (`SegmentSportGroup.maxSpeedMmPerS`)
  - shared rank-board pieces on both platforms: `RankRow`, `BoardChoiceChip`, `BoardChoice` and `RankBoardTexts` in Compose; `RankRow`, `BoardMenu` and `YourPlace` in `RankBoards.swift`

Decisions the user made in planning (2026-12-03):

- Stats is a third view on the page's control (Feed | Stats | About).
- The leaderboard offers every period the totals do.
- Turning off "List me in club stats" takes a member off every board **and** out of the totals.
- Earlier (2026-12-01): stats count Public, Followers and Mutuals activities whatever the viewer could open, as Strava does, with an opt-out.

## Goals / Non-Goals

**Goals:**
- One shared figure per club, sport and period: everyone who may read the club's stats sees the same totals and the same board.
- A total that leaks nothing past it: no activity, time of day, place or single-activity figure can be read back from a stat.
- An opt-out that applies at once, past activities included.
- A Stats view built from pieces the app already has (`AppStat`/`StatBlock`, the rank-board pieces), so it reads as a sibling of the segment boards.

**Non-Goals:**
- Drilling into a stat to see its activities. The feed covers that, within visibility.
- Heart rate, power, calories, or per-activity records.
- Admin-chosen metrics or a default sport (listed under later work).
- Charts of a club over time.

## Decisions

### D1. Which activities count
An activity counts in a club's stats when all of these hold:
- **Its athlete** is a confirmed member (membership and confirmation, not an app half) whose stats choice lists them in this club.
- **Its tier** is `public`, `followers` or `mutuals`. Only me (`self`) never counts.
- **It's a primary activity:** `recording_of` is null, so a combined activity counts once.
- **It's not taken down:** neither the activity nor the account carries `!takedown`.
- **Its speed is plausible:** its average speed (distance over moving time) is within its club sport's cap, when that sport has one.

Being kept off club feeds (`clubsHidden`) doesn't take an activity out of stats. Strava's "hide from feeds" works the same way, and the stats opt-out is the athlete's lever.

Each activity counts on its local start date (`started_on`). Periods are computed against the AppView's current date in UTC, as segment boards are:

| Period | Covers |
|---|---|
| `thisWeek` | Monday to today |
| `lastWeek` | the Monday-to-Sunday week before |
| `thisMonth` | the current month |
| `thisYear` | the current year |
| `allTime` | everything |

*Alternative:* counting only what each viewer may open. Every viewer would see different totals and no shared number, so this was rejected in planning.

### D2. Club sports
Stats group activity types into club sports, a mapping of its own (`ClubStatSport` in `core/lexicon`, beside `SegmentSport`). It differs from the segment groups in two ways: indoor and virtual types count, and every activity has a sport.

| Club sport | Activity types |
|---|---|
| `ride` | ride and handcycle, including indoor and virtual, but not e-bike |
| `eBike` | e-bike and e-mountain-bike rides, kept apart so they don't top the ride board |
| `run` | run, including treadmill and indoor track |
| `swim` | swim |
| `hike` | hike, walk, rucking, snowshoe |
| `paddle` | kayak, canoe, SUP, row |
| `nordic` | cross-country and backcountry skiing |
| `alpine` | resort skiing and snowboarding |
| `other` | every other type |

- **Speed caps.** A sport that has a segment group takes that group's cap, its indoor types included. `swim` and `other` have none.
- **What `other` offers.** It has no distance or elevation that means anything, so it offers moving time and activity count only: no distance or elevation figure, and no ranking by them.
- **Which sports the view offers.** The sports chip lists the club's sports that have any counted activity in the chosen period, busiest first.
- **Which sport it opens on.** The first of the club's own sports (from its profile) that has activity, else the busiest.

### D3. Figures
- **Each total has four figures:** distance in metres, moving time in seconds, elevation gain in metres, and activity count. It also has the number of distinct members contributing.
- **A board entry has the same four figures for one member.** It ranks by the chosen one, ties broken by the member's DID so the order is stable, and its rank is its 1-based place.
- **What's never served:** a single activity's figures, a start time, or an activity URI. Stats views carry totals only.

### D4. The opt-out
`actor.clubPrefs` gains:
- `statsHidden: boolean`: not listed in any club's stats.
- `statsHiddenClubs: did[]` (max 500): not listed in these clubs' stats.

Both are optional, and absent means listed. A member is listed in a club when `statsHidden` is false **and** the club isn't in `statsHiddenClubs`.

- **How it applies.** Unlike the feed default, which only seeds new activities, both choices apply to everything already counted, at once. Stats read the choice when they're read, so nothing needs recomputing.
- **What an unlisted member still sees.** The club's totals and board, without themselves. Their own-place row says "You're not listed" with no rank, in place of the pinned place.
- **Storage.** `club_prefs` gains `stats_hidden` (default false). A `club_pref_stats_hidden (did, club_did)` table mirrors `club_pref_hidden`. Both are indexed from `self` only, and replaced whole on each write as the feed's are.

### D5. Storage and computation
- **Per-athlete totals, not per-club.** Two tables:
  - `athlete_day_totals (did, sport, day, distance, moving_time, elevation_gain, count)`
  - `athlete_month_totals (did, sport, month, …)`
  
  Each holds only counting activities. Neither depends on club membership or the opt-out, which a read applies by joining `club_members` and the prefs. So joining, leaving and opting out change stats on the next read with no rebuild.
- **Kept true by recomputing, not by adding and subtracting.** Whenever the indexer writes or deletes an activity row, its rows change (tier change, figure edit, sport change, delete, takedown label). It then recomputes that athlete's totals for the day and month touched, before and after the change, from `activities`. The recompute is idempotent, so a replayed or reordered op can't drift a total, unlike increments.
- **How each period reads.** Week and month periods sum day rows: at most 31 per member. Year and all time sum month rows: at most 12 per member per year.

  For a 500-member club over 10 years, all time reads about 60k rows: one `GROUP BY did` over an index on `(did, sport, month)`, joined to the club's confirmed members.
- **Backfill.** A one-off job fills both tables from existing `activities` when the migration lands. Like `segment_match_jobs`, it is resumable by athlete.
- *Alternative:* a `club_member_weeks` table keyed by club, which the earlier draft proposed. It needed a rebuild on every join, leave and opt-out, and a club-by-club fan-out per activity. It also can't answer months or years, which don't align to weeks. Rejected.
- *Alternative:* computing from `activities` on every read. All time over a large club scans every activity its members ever recorded. Rejected.

### D6. Who may read stats
Stats go to exactly the viewers `club.getClubFeed` admits:
- the club's confirmed members
- anyone, when the club lists its members to Anyone

They are refused, as the feed is, for a club taken down, Limited or Unavailable. A board names members, so readers of stats must be readers of the member list (clubs/club-membership). This rule follows that one.

- **Blocks.** A board leaves out any member blocked either way with the viewer, and ranks are counted without them. Totals still include them: a total names no one.
- **Mutes.** They don't change stats.
- **Labels.** An account with `!hide` is left off boards, as in member lists.

### D7. Lexicons
- **`club.getClubStats`**
  - Params: `club` (did), `sport?` (open string; absent means the D2 default), `period` (`knownValues` as above, default `thisWeek`).
  - Output: `sport`, `period`, `total` (`#total`), and `sports`, the club sports with activity in the period, busiest first.
- **`club.getClubLeaderboard`**
  - Params: `club`, `sport`, `period`, `rankBy` (`distance`, `movingTime`, `elevationGain` or `count`; default `distance`, or `movingTime` for `other`), `limit` (default 50) and `cursor`.
  - Output: `entries` (`#entry`: rank, the member's `profileViewBasic` and figures), `own?`, and `cursor`.
  - `own` is the viewer's entry, or `{ listed: false }`. It's absent for a non-member.
- **`club.defs`** gains `#total` and `#entry`.
- **Routes** share the feed's admission check (D6).

### D8. Client data
- **`ClubStatsRepository`** (a repository of its own beside `ClubRepository`, `data/clubs`) has `clubStats(club, sport, period)` returning `Outcome<ClubStats>`, and `clubLeaderboardPage(club, sport, period, rankBy, cursor)` returning `Outcome<Page<ClubLeaderEntry, ClubOwnPlace?>>`. The board's own place rides in the page's metadata, as segment boards carry theirs.
- **`ClubPrefsRepository`** gains `setStatsHidden(all)` and `setClubStatsHidden(club, hidden)`. They write `clubPrefs` whole through `writeSelfRecord`, as the feed choices do.

### D9. The Stats view (design brief, from the impeccable shape pass)

**Job and audience.** Operate mode. A member checks in after a ride, Monday morning or mid-week: "how's the club doing, where am I". A prospective member of a club open to Anyone reads how active it is before joining. The view is read in seconds, on a phone, in the club surface's Trailhead Board world (`.impeccable/surfaces/activitytracker-app-club-clubui-kt-7c1d0a52.md`). The direction contract stands as written. This view adds no colour and no new component family.

**Outcome.** The member reads the club's three figures and their own place without scrolling, and can switch sport, period or ranking in one tap each.

**Structure, phone (top to bottom):**
1. **Folded header and control.** The Feed view's folded identity row, then the control, now Feed | Stats | About. It pins under the bar once scrolled, exactly as on Feed (DESIGN.md "A page's views"). Three one-word choices fit a segmented control at large text, and Events and Discussions will need their own answer when they come (see Risks).
2. **Choice row.** Three `BoardChoiceChip`s (iOS `BoardMenu`s in a wrapping `FlowRow`), built from Kotlin `BoardChoice`s as the segment board's are:
   - Sport: the club sport's icon and name, from D2.
   - Period: This week, Last week, This month, This year, All time.
   - Rank by: Distance, Time, Elevation, Activities; `other` offers Time and Activities only.
   
   Each chip names its current choice. There's no "All sports": totals mix units of effort across sports (a ski day's distance next to a run's) into a number that means nothing.
3. **Totals card.** One card. Its title line names the period's span in ink muted ("This week · Dec 1 – 7"). Below that, three `AppStat`s (iOS `StatBlock`) in equal thirds, value over label: Distance, Time, Elevation (for `other`: Time and Activities). Under them, one muted line: "48 activities · 17 members".

   Not a figure strip: it doesn't open. Not tappable either: it opens nothing, so it takes no highlight.
4. **Board.** A section heading "Leaderboard" outside the card, then a card of `RankRow`s, split by hairlines and filling the card (Card rows). Each row shows:
   - the rank
   - the 32px avatar and name
   - its detail line: the other two figures in ink muted
   - the ranked figure trailing in tabular figures, kept whole while the name wraps
   
   How rows are marked:
   - Ranks 1–3 take the amber podium accent DESIGN.md allows ("a podium rank"). No crown: that's the Mayor's.
   - The viewer's own row keeps the faint violet "you" tint (Interactive highlight, Fills).
   - A row opens the member's profile.
   
   The board pages with `LoadMoreAtEnd` / iOS `PagedList`, 50 at a time.
   In Compose the rows are list rows with hairlines, as the segment board draws them, since a lazy list can't wrap paged items in one card; iOS's `PagedList` section draws them as a card.
5. **Own place.** When the viewer's row isn't among the rows shown, their place pins under the board (`YourPlace` on iOS; Compose as the segment board pins it). An unlisted member sees "You're not listed in this club's stats" there, with a text button "List me" that sends the per-club choice. A non-member sees nothing there.
6. **Footer.** Under the board, an `AppSectionFooter`, at most two lines:
   - for a member: "Members' Public, Followers and Mutuals activities count. Only me never does." It stays every visit, since the counting is what a member consents to by staying listed.
   - for a non-member: the first sentence only.

**Wide window.** As on Feed, the identity sits in the 400dp side pane, and the control heads the content pane. The totals card and the board stack in the one readable column (720dp). They are never side by side, since the board is a list.

**States and ranges:**
- **Loading.** The first load shows `ContentStateLayout`'s spinner under the chips. A choice change keeps the old totals and board, with the refresh status, until the new ones arrive (`KeepItems`), so the page never blanks between chips.
- **Failed.** The error with Retry in place of the card and board. A failed page shows the footer's retry.
- **Empty period.** The totals read "0 km", "0h" and "0 m", and the board is replaced by one muted line, "No activities this week yet". A Monday morning reads honestly, not as broken. `lastWeek` is one tap away.
- **Club with no counted activity ever.** No chips, and one line: "Stats appear once members record activities". The view stays, so the control doesn't jump.
- **Ranges.** From 1 member to thousands. Names up to two lines; figures to 5 digits of km and 4 of hours, with Format's units.
- **Units.** Each reader's own units (metric or imperial). The board ranks in metres and seconds, so the order is the same in both.

**Interaction.** There's no motion beyond the platform's own. The control and chips switch views in place, and the pinned control never moves (iOS keeps its overlay copy in the bar material).

**Anti-goals:**
- no charts
- no badges or crowns on the board
- no "you're up 3 places" deltas
- no violet or amber on figures
- no filled buttons on rows
- no per-activity drill-down

### D10. Settings → Clubs and the Member menu
- **Defaults card.** Two summary strips:
  - "Show my activities in club feeds", as today.
  - "List me in club stats", explained as "Your weekly totals and place on each club's leaderboard". Its open state says what counts and that Only me never does.
- **Your clubs.** Each club becomes a summary strip:
  - its summary names both choices ("In feed · In stats", "In feed · Not in stats")
  - opened, it holds two `AppListRow` switches, Feed and Stats
  - while the stats default is off, a club's Stats switch is dimmed, with "Off for every club" under it (Choices in a strip: unavailable choices stay, with why)
  - each switch saves at once and reverts with what failed, as today
- **Member menu.** On the club page, it gains a check item "List me in this club's stats" under "Show my activities here".

## Risks / Trade-offs

- **[Totals reveal Followers and Mutuals activity volume to non-followers]** → This is intended and matches Strava. It's limited to totals, never an activity. It's stated in the footer every visit, and the opt-out is in the Member menu. CLAUDE.md's privacy paragraph records it.
- **[A one-member sport reads as that member's totals]** → That member is named on the board anyway while listed, and unlisted members leave totals, so the total says nothing the board doesn't.
- **[Timezone edges: a Sunday-night run in UTC−8 counts on Sunday]** → Local dates are what the athlete sees. The current-week boundary is UTC, as on segment boards, so a board can turn over a few hours before or after a reader's midnight. Accepted, and the same as segment boards.
- **[Recompute cost on a bulk import of hundreds of activities]** → The indexer batches the days and months it touches per athlete and per transaction, so a batch of 300 recomputes each touched day once.
- **[Implausible figures topping a board]** → Speed caps drop implausible activities. A takedown label removes an activity at once.
- **[The control's growth]** → Feed | Stats | About fits. Events and Discussions (`add-club-events`, `add-club-discussions`) would make five, which breaks DESIGN.md's limit on segmented controls. Those changes must decide then, for example a scrolling tab strip, or folding Stats into About. This change doesn't pre-empt them.

## Migration Plan

1. A Flyway migration (next free number after V86) creates both totals tables, `club_prefs.stats_hidden` and `club_pref_stats_hidden`.
2. Deploy the AppView. The backfill job fills the totals, and until it finishes, a club's stats read as what's filled so far.
3. Ship the clients.

   `AtJson` ignores unknown keys, so a client without the stats fields that rewrites `clubPrefs` would drop them, and its athlete would be listed again. No such client exists in the wild: `actor.clubPrefs` arrived with `add-club-activity-feed`, which hasn't shipped. So this change and that one ship together, and from then on the fields are optional and kept.

Rollback: drop the routes. The tables are additive.

## Open Questions

- None blocking. Admin-chosen default sport and metrics are left for later work.
