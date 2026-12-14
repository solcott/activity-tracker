# Design

## Context

See proposal.md for why. What this builds on:

- **Organizations** (`clubs/organization-accounts`): an account's `actor.organization` record or a club's `club.profile#kind` declares a kind; a club acts for an account only through a counted two-way link. Brands added a kind with its own page layout through `ProfileTexts.tabs(kind)`.
- **Club events** (`clubs/club-events`): an event is a `community.lexicon.calendar.event` plus a `club.eventDetails` in the club's events space, which only members and the AppView read. The AppView indexes both into `club_events` and serves events to members, and to any signed-in viewer when the club is Public.
- **Segment boards** (`segments/segment-leaderboards`): `segment_board_efforts` already holds every effort a board may rank, after every check that is the same for every viewer: athletes who hide from leaderboards, excluded activities, speed caps, unranked kinds (lifts, snowmobile, unranked tracks), with each effort's tier and any withholding. Boards add the viewer's checks (tier, blocks, labels) at read time.
- **The `self` space** (`app.activitytracker.space.athlete`, key `self`): private choices such as `actor.leaderboardBrackets` live there, and the AppView indexes them from there only.

The user split the proposal in two during the design round. This change holds race organizers, races, the race page, the race board and the racer's choice. Course grants, windowed trail updates, keeping race-day efforts off everyday boards and their admin review move to `add-race-course-grants`, planned after this one.

## Goals / Non-Goals

**Goals:**
- A race is an ordinary club event with a course and a window, so RSVPs, the calendar, series and activity links keep working, and older clients show it as a workout.
- The race board reveals nothing a segment board doesn't: it is built from the same efforts at the same tiers, and lists only racers who chose it.
- One private record per racer and race, written from any of three places.

**Non-Goals:**
- Course closures, course grants, the grace period and the everyday-board choice (`add-race-course-grants`).
- Official timing, registration, waves and categories beyond the board's sport and bracket chips.
- Signed-out race pages: events are served only to signed-in viewers today, and races follow.
- Age data: minors are protected by the opt-in being off for everyone.

## Decisions

### 1. A race is a `race` object on `club.eventDetails`
The race lives on the event's existing details record: `race { course: [strongRef] (1–20 segments, in order), windowStart, windowEnd }`. The event stays kind `workout` and needs a sport group; every course segment must be a ranked segment of that sport group.
- **Why:** races keep RSVPs, series, Add to calendar and activity linking for free, and a client that doesn't know `race` shows a workout.
- **Alternative:** a new `club.race` record keyed by the event. Rejected: two records to keep in step, and a race without its event makes no sense.
- **Course as segments, not a segment group.** A segment group mixes directions and sport groups, and a race runs one way. The course picker lets an organizer pick from a group, which adds the group's segment in the direction and sport they choose.
- **Window:** at most 31 days, end after start. A resort's uphill challenge runs for weeks; closures, which need a short window, are capped separately in `add-race-course-grants`. The window is independent of the event's own start and end, so a meeting time can precede it.

### 2. Who may mark a race
Only the club's owners, admins and moderators, as for any event change, and only when the club is a race organizer: its kind is `raceOrganizer`, or it has a counted link to an account whose `actor.organization` kind is `raceOrganizer`. The AppView ignores the `race` object on any other club's event, which then reads as the workout it is.
- **No verification required for races.** A race grants no right over anyone's trails or data; the board is built only from what viewers may already see, of racers who chose it. Verification shows as the usual badge. Course grants, which do act on trails, will require it.

### 3. The racer's choice: `feed.raceResultsOptIn` in `self`
A record in the athlete's `self` space, key `tid`, holding the event's AT-URI and `createdAt`. Turning the choice off deletes it. The AppView indexes it from `self` only into `race_opt_ins (athlete_did, event_uri)`, never serves it except as the viewer's own `viewer.shownOnResults`, and uses it only to filter race boards.
- **Why `self`:** whether someone races is private until they choose to be listed; a repo record would publish it.
- **Why keyed by TID, not by the event:** an event's key is unique only within its club. The AppView keeps one row per athlete and event, so a stray duplicate changes nothing.
- **Off by default for everyone,** including club members who RSVP'd Going. A minor in a NICA race is never listed unless they turn it on; the app needs no age data, and NICA needs nothing beyond it (the proposal's policy question, answered here).

### 4. The race board is read from `segment_board_efforts`
A racer's finish is one activity with a board effort on each course segment, in course order (each starting no earlier than the previous one started), the first starting inside the window. Its time is the last effort's end minus the first effort's start; its tier is the narrowest of its efforts' tiers (the highest level), and it is withheld while any of them is. Each athlete's entry is their fastest finish the viewer may see, as on segment boards.

At read time, the board:
1. takes the opted-in athletes for the event,
2. reads their board efforts on the course segments from the window's start to its end plus a day (so a finish that started inside the window can end after it),
3. assembles finishes per activity, applies the viewer's tier, blocks and labels exactly as segment boards do, and ranks.

- **Why reuse board efforts:** every rule that keeps an effort off a segment board (hiding from leaderboards, an excluded activity, speed caps, labels, unranked kinds) then keeps it off the race board with no new code, and the race board can never show an effort a segment board wouldn't.
- **Why at read time, not a stored table:** a race has at most 20 segments, a bounded window and only opted-in athletes, so the read is small. No cache at first; the e2e task measures the query.
- **No splits.** Each split would be one more effort shown from the activity; the time alone is enough (round 2A).
- **Filters:** the segment board's chips: activity type (the busiest default), Following, and the bracket chips from `actor.leaderboardBrackets`.

### 5. Who may see a race and its board
Exactly who may see the event: its club's members, and any signed-in viewer when the club is Public. `club.getRaceBoard` refuses everyone else as `club.getEvent` does. Course segments are public records, so the race page's course map adds nothing private.

### 6. Race state is computed, not stored
Upcoming before `windowStart`, live until `windowEnd`, then results; a cancelled event is cancelled whatever its window. The event view carries the state and the window, and the client updates the band's words at the boundaries from its clock (`NoSystemClockInUi`: through the presenter's clock).

### 7. The viewer's own finish
`club.getRaceBoard` and the event view give the viewer their own fastest finish in the window whether or not they're listed, so the board can say "You're not on the results" with Show me. The athlete's own activity view gains `viewer.races`: the races (that they may see) whose course this activity finished in the window, each with the time and whether they're shown. Both are served to the athlete alone.

### 8. Lexicons and storage
- `actor.organization#kind` and `club.profile#kind` gain `raceOrganizer`. Older clients read an unknown kind as a trail organization (account) or club, which is acceptable for a page that only lists races.
- `club.eventDetails#race`; `club.defs#eventView` gains `race` (course segments as small views, window, state, listed count, `viewer.shownOnResults`, `viewer.finish`).
- `feed.raceResultsOptIn` (record, `self` only).
- `club.getRaceBoard` (event, type, following, brackets, cursor, limit) and `club.getRaces` (an organization's races the viewer may see, upcoming then past, paged).
- `feed.defs#activityView` gains `viewer.races`.
- All in generated namespaces (`club`, `feed`, `actor`), so `:tools-lexicon` writes the Kotlin; `LexiconMirrorTest` checks it.
- Flyway (one migration, the next number after V126; indoor-venues, planned in parallel, may claim one too, so the parent session assigns the order): `club_event_races (event_uri PK, club_did, window_start, window_end)`, `club_event_race_course (event_uri, position, segment_uri)` and `race_opt_ins (athlete_did, event_uri, record_rkey, indexed_at)`. The indexer writes the race rows with the event details and drops them when the `race` object goes or the club stops being a race organizer (re-checked when a profile or organization record changes).

### 9. Client surfaces (surface brief `t-activitytracker-app-club-clubeventui-kt-10f38c05`)
- **Race page (1A):** the event page keeps its order; a race adds the state band under the title, a Course card of the segments in order, and a Results card (top three, the viewer's place, All results). The map draws the course with its start and finish.
- **Race board (2A):** a new `RaceBoardScreen` drawn with the leaderboard screen's rows, chips and pinned place, and a muted footnote.
- **The choice (3B):** a switch under the RSVP bar's answer for members; an `AppNotice` on the board for a viewer whose finish isn't listed; a Race card on the athlete's own activity. All three write and delete the same record through a `RaceOptInRepository` in `:core-data-clubs`, through the outbox.
- **Marking a race (4A):** "This is a race" in Edit event opens a Race card of rows: Course (a picker adding segments in order, from search or a segment group's member) and Window. Saved with the event from its save bar.
- **Organizer page:** `ProfileTexts.tabs(raceOrganizer)` gives Races and Posts, Races listing event cards, upcoming then past. A club that is a race organizer shows its races in its Events tab as today, each with the Race badge.
- **Events tab and Coming up:** a race's event card adds a Race `MarkBadge` and, while live, a Live `StatusBadge`.

## Risks / Trade-offs

- [A racer whose ride missed one course segment (GPS drift) has no finish] → The board lists only full-course finishes, as the proposal says; the Course card shows each segment so a racer can see which one their activity lacks. Matching tolerance is the segment matcher's, unchanged.
- [Read-time assembly slows on a big race] → Bounded by 20 segments, the window and opted-in athletes; measured in the e2e task; a stored finishes table is the fallback, behind the same query.
- [A club declares `raceOrganizer` to label any ride a race] → Harmless: a race lists only racers who chose it, from efforts already visible. Club moderation and reports apply as to any event.
- [The opt-in reveals that someone raced] → Only once they choose it, and only to viewers who may see both the event and the efforts.
- [Older clients show a race as a workout without its course] → Acceptable; the event still reads correctly.

## Migration Plan

One Flyway migration adds the three tables. The indexer fills race rows as event details are indexed; existing events have no `race` object, so nothing backfills. A repo reindex of a club's events space rebuilds the rows. Rollback: the tables are unused by older code.

## Open Questions

- Whether `club.getRaceBoard` needs a per-event cache once real races run; decided from the e2e measurement without changing the query's shape.
