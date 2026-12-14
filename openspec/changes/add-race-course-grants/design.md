# Design

## Context

See proposal.md for why. **This change lands after `add-race-organizers`**, which is planned but not built yet. It assumes everything that change builds: the `raceOrganizer` kind, `club.eventDetails#race { course, windowStart, windowEnd }`, the `club_event_races` and `club_event_race_course` tables (its V129), race states, the Race card in Edit event (4A), and race boards read from `segment_board_efforts`. If that change's shapes move while it is built, this plan follows them; the tasks open by checking.

What this builds on besides that change:

- **Grants** (`clubs/trail-stewards`, `clubs/organization-accounts`): `stewardships` is keyed by the organization (`org_did`), remembers the club an operator confirmed (`club_did`), and counts only while that club still acts for the organization and its domain verifies (or has failed for under 7 days). One row per organization, so it can't hold a grant per race. Decisions record `decided_by`/`decided_at`, and every admin action writes an `admin_actions` row (`AdminRoutes.action`), refusals included.
- **Trail updates** (`segments/trail-updates`, `segments/TrailStewards.kt`): `club.trailUpdate`s from a club's public trails space, in `club_trail_updates`; `stewardsOn` picks a subject's steward, then of its live updates the newest with a status, the newest with a notice, and the newest with tags. Views serve `landManager` and `stewardship` (both `#trailStewardship`) beside `officialStatus`, never merged.
- **Board efforts** (`segments/BoardEfforts.kt`): one row per rankable effort, refreshed by every writer of its inputs, by activity or by author, under `lockBoardAuthors`; `BoardEffortsTest` compares each writer with a rebuild. Leaderboards, activity ranks (`topRanks`), trail leaders and Mayors all read it; race boards (from `add-race-organizers`) do too.
- **The design round** already ran in `add-race-organizers`' round (`.impeccable/surfaces/t-activitytracker-app-club-clubeventui-kt-10f38c05.md`, choice 4A): a Course closures row with the grant's state badge in Edit event's Race card, opening a sheet naming who the course crosses; closures posted from Our trails' status sheet with the race's window filled in.

## Goals / Non-Goals

**Goals:**
- A race organizer's right over its course is per race, decided by an operator, and ends on its own: it counts only from the race window's start to 6 hours after its end.
- A closure from a race organizer ranks below a land manager and above a steward, and never outlives its window.
- Any steward can schedule an update with a start and an end.
- Race-day efforts count on every board, and a viewer of a raced segment's leaderboard can hide them, without revealing more than the board shows.
- Operators see who else's trails the course crosses before they decide.

**Non-Goals:**
- Telling land managers or stewards from the app: the operator checks with them outside it (the design round's pick).
- A course grant for a race's every trail by area, or a standing grant per organizer: one grant per race.
- Narrowing a course grant to fewer segments: approve the course as asked or reject it.
- Closing segments that aren't on the course, or paths: a race organizer's update counts only on its course's segments.

## Decisions

### 1. The request lives on the race; the decision is operator data in `course_grants`
`club.eventDetails#race` gains `courseGrant { contact, about }`: present means the club asks for a grant for this race, absent means it doesn't (or withdraws). `contact` (≤ 300 graphemes) and `about` (≤ 1000 graphemes, how the race organizer has the land managers' permission) are written for operators, as a stewardship application's text is. The AppView already reads event details from the club's events space.
- **Why on the race, not a `club.courseGrantApplication` record:** a grant makes sense only for this race's course and window, saved from the same save bar; a second record would need keeping in step.
- **Privacy:** the request's text is in the club's events space, which only members and the AppView read. The AppView serves it to no one but operators on the admin site (the Stewards page already prints application text). The grant's state goes to the club's owners, admins and moderators on the event view (`race.courseGrant.state`), as `clubView.stewardship` goes in every state to owners and admins.

Table (V131, decision 9):

```
course_grants (
  event_uri      PK,          -- the race's event: one grant per race
  org_did,                    -- the race organizer (the club, or the account it acts for)
  club_did,                   -- the club the operator confirmed
  grant_state,                -- waiting | approved | rejected | revoked
  requested_at,               -- indexed_at of the request the state answers
  window_start, window_end,   -- as decided
  course_hash,                -- the course as decided (segment URIs in order, hashed)
  decided_at, decided_by      -- null while waiting
)
course_grant_requests (event_uri PK, contact, about, indexed_at)   -- the text, dropped with the request or the event
```

- **Keyed by the event**, since the stewardship tables allow one grant per organization.
- **Indexing:** a request on a valid race of a verified race organizer's club inserts `waiting` with `requested_at`, or keeps the row. A rewrite that changes the window or the course (`course_hash`) after a decision sets the row back to `waiting` with the new `requested_at`: an operator approved a course and a window, not whatever the event says next. A rewrite changing only the text keeps the decision. Removing `courseGrant`, the `race`, or the event deletes both rows (the request is the club's, so the club can withdraw it); a cancelled event's grant stops counting (decision 2).
- **Decisions:** `CourseGrantDecisions` (beside `StewardshipDecisions`): approve and reject while waiting, revoke while approved. Each is refused when the request was indexed again since the operator's page loaded (`seen`, as for stewardships), and when the race's window has already ended plus 6 hours (nothing left to grant). The row keeps the latest decision; the audit trail is the `admin_actions` row each action writes (`courseGrants.approve`, `.reject`, `.revoke`, with the event URI as target).
- **Alternatives:** rows in `stewardships` keyed by event URI (rejected: every reader of `stewardships` assumes an organization, and a grant's area, boundary and lapse rules don't fit a race); narrowing (rejected for now: a narrowed course is a different race, which the organizer can save and ask again for).

### 2. When a course grant counts
A course grant counts while all of these hold, decided when read, as for stewardships:
- `approved`, and the event is still a race (`club_event_races` row, from `add-race-organizers`: the club is a race organizer, the course and window are valid), not cancelled, with the decided window and course;
- the organization is **verified**: its domain handle verifies (the organization's, `ClubDomains`), or it has an operator class (`org_classes`) or a counted outside verification (`identity/outside-verifications`), the same evidence as for a race organizer's badge;
- the club the operator confirmed still acts for the organization (a broken link ends it at once, as for stewardships);
- now is within the **grant window**: `window_start` to `window_end + 6 h` (the grace, decided in the design round).

An organization that isn't verified can't ask: the Course closures row says to verify first, and the AppView keeps no request from it (it is read again when the organization verifies, from the event details it holds).

**No cap beyond the race's own:** a course grant covers the race's whole window, up to `add-race-organizers`' 31-day limit, plus the 6-hour grace (the user's pick, Dec 14, 2026). A resort's weeks-long uphill challenge can hold one; the operator sees the window's length in the review and decides.

### 3. Trail updates may carry a start and an end, for any steward
`club.trailUpdate` gains optional `startsAt` and `endsAt` (datetimes). With them, the update's **status** applies only from `startsAt` to `endsAt`; its notice and tags show as today, from when it was posted until `expiresAt`, so a steward can announce "Closed Sat 7:00 AM – 2:00 PM" ahead of time.
- `startsAt` absent reads as when it was posted; `endsAt` absent as `expiresAt`. `endsAt` after `expiresAt` reads as `expiresAt`; `endsAt` not after `startsAt` drops the window, so the update carries no status. `startsAt` more than 90 days ahead is read as no status too.
- With `endsAt`, `reopensAt` is ignored and served as `endsAt` (the closure says when it ends).
- **Which status leads within one club:** of its updates whose status is in effect now, a windowed one leads over unwindowed ones, newest first within each. So a scheduled closure isn't erased by an "Open" posted the day before it starts, and once it ends the steward's standing status shows again.
- Stored as `club_trail_updates.starts_at`, `ends_at` (nullable BIGINT).
- **Status sheet:** Our trails' status sheet gains a "Schedule" row (off by default) opening Starts and Ends pickers, for any steward. The status served to clients gains `startsAt`/`endsAt` (`#stewardStatus`) so pages read "Closed until 2:00 PM".
- Older clients writing an update without the fields behave as today; an older client reading a windowed closure that is in effect sees "Closed" (what it shows only while in effect).

### 4. A race organizer's updates rank between land managers and stewards
- **Posting:** a club holding a course grant (approved, even before the window) has the race's course segments in Our trails under the race's name, and its owners, admins and members with the `steward` role post from the same status sheet, with Schedule on and Starts/Ends filled with the race window, clamped to the grant window. Updates are ordinary `club.trailUpdate`s in the club's trails space: no new record.
- **What counts:** an update from a race organizer's club counts as the race organizer's on a subject only when the subject is one of a counting grant's course segments (directly named: no path aliases, no box), and only while now is in that grant window. Its status applies only inside both its own window (decision 3) and the grant window; its notice and tags only inside the grant window. Outside, the AppView ignores it as a race organizer's; it may still count as a steward's if the same organization holds a stewardship (a club can be both).
- **Precedence:** land managers (datasets and updates) first, then race organizers, then stewards; within a rank, the stricter leading, as today. Views serve `raceOrganizer` (a `#trailStewardship` with `role: raceOrganizer`) beside `landManager`, `stewardship` and `officialStatus`. When two races' grants cover a segment at once, the earlier approved grant is the one served.
- **The race itself:** `#trailStewardship` gains optional `race { name, windowEnd, event }`, with `event` (the event URI) only for viewers who may see the event (`clubs/club-events`). Anyone sees "Closed for a race, per Wasatch Trail Series"; the race's name only reaches viewers who may see the event. The closure itself is public (it is a public record in the trails space, which the organizer chose to post).
- **Why not a new rank in `stewardsOn`:** `stewardsOn` picks one steward per subject from stewardships. Race grants are per event and time-boxed, so `raceOrganizersOn(subjects, now)` reads `course_grants` and its course rows directly and reuses `sayingsOf` for the update choice.

### 5. Race efforts on the boards: counted everywhere, a viewer's chip to hide them
Race-day efforts count on every board by default: leaderboards, the board type list, activity ranks, trail leaders, Mayors, Regulars and the race board (the user's pick, Dec 14, 2026). The organizer has no say. The choice belongs to the viewer of a segment's leaderboard, who can hide race efforts.

- **What a race effort is:** an effort on a segment of a race's course that started inside the race window (`window_start` to `window_end`, no grace), where the race's course grant was approved and hasn't been revoked, and the race is still a race and not cancelled. The grant is the gate, so no club can mark efforts without an operator's approval. Verification and link lapses after approval end the closures (decision 2), but they don't unmark a past race's efforts: marking needs no ongoing right, and an operator's Revoke is the remedy for a grant that shouldn't have been.
- **Storage:**
  - A derived table `course_board_holds (event_uri, segment_uri, starts_at, ends_at)`, one row per course segment of each such race, written only by `refreshCourseHolds(event)`. Approved grants are therefore kept for as long as their race exists (decision 9); only rejected and revoked grants are pruned.
  - `segment_board_efforts` gains `race_tier SMALLINT` (null for an ordinary effort). It is set when a hold's window holds the effort's `started_at`, and it is the narrowest of the row's `tier` and the activity's Start time category tier (privacy below).
- **The chip:**
  - `getSegmentLeaderboard` gains `raceEfforts` (`shown`, the default, or `hidden`). Its output gains `raced` (the segment has a hold, past or present, so it offers the chip) and `entry.race` (the shown effort is a race effort the viewer may know as one).
  - The leaderboard's chip row adds a last chip after the brackets: a `BoardChoice` of "Race efforts shown" / "Race efforts hidden" (`RankBoardTexts.raceEfforts`). It is marked while hidden, offered only when `raced` is true, and on iOS goes in the same `BoardMenu` row. Mayors, Regulars and the race board offer no chip.
- **Hidden re-ranks:** the hidden board is a filter in `placesOn`'s grouped subquery, as brackets are. Each athlete's entry becomes their fastest effort that isn't a race effort, and ranks are counted over that board. The viewer's own place and the board type list follow the same filter. Only dropping the rows would leave gaps in the ranks and drop racers who also have everyday times.
- **Remembered per board, for the visit:** the choice lives in `BoardFilters` with the period, scope, type and brackets, saved while the screen is on the stack and reset when it's opened again.
  - **Why:** every chip on the row behaves this way, and the chip only appears on race-marked segments.
  - **Why not app-wide:** a remembered "hidden" would quietly change boards the viewer opens weeks later, with nothing on the screen saying why until they spot the chip.
- **The row's mark:** a leaderboard row whose effort is a race effort shows the Race `MarkBadge`, which `add-race-organizers` adds for event cards, after its date. So with race efforts shown, the viewer sees which entries the chip would drop.
  - The mark doesn't name the race.
  - The mark doesn't link to the race.
  - No new visual element is added, so no Impeccable round is needed (recorded in the races brief).
- **No `notRanked: race`:** race efforts are ranked, so the athlete's own activity says nothing new.
- **Writers** (the list in `BoardEfforts.kt` gains one input, holds, and one writer):
  - Every existing writer computes `race_tier` with the row. New efforts, tier changes, rebuilds and an activity's Start time category changing (`activityChanged`, by activity) therefore need nothing more.
  - `refreshCourseHolds(event)` replaces the event's holds and refreshes `race_tier` for the efforts on those segments within the old and new windows (a new scope: by segment and time range), under `lockBoardAuthors` for the authors it touches. It is called by:
    - an operator's decision (approve, revoke);
    - indexing or deleting the event details (race, window, course, cancellation);
    - the club no longer being a race organizer, which drops its race (`club_event_races`) through the organization and club profile rechecks that `add-race-organizers` adds.
  - `BoardEffortsTest` gains each of these writers, compared with a rebuild.
- **Why a stored flag, not a read-time join:** every board reads `segment_board_efforts` in one planned statement (dev/appview-read-path). Holds change rarely and on few segments.
- **Privacy:**
  - An approved course grant's organization, course and window are public, as other grants are, and the closures it allows are public records. Its race's name and event are not, and the mark carries neither.
  - The effort is already visible to the viewer at its tier. But its date alone doesn't say whether it fell inside a window of hours, which its Start time category may keep narrower. So the mark, the `entry.race` flag and the hidden filter apply only at `race_tier`, which includes Start time.
  - A viewer who may not see an effort's start time sees it unmarked, and a hidden board keeps it, as though it were an ordinary effort. Neither answer tells them more than the board already does.

### 6. Admin review: Course grants on the Stewards page
The Stewards page (`admin/StewardsPage.kt`) gains a Course grants section above decided stewardships, and its summary tile counts waiting course grants. Each entry: the race organizer (handle, domain and whether it verifies, class, counted outside verifications and vouches as evidence), its club, the race's name, window (with its length) and state, the course drawn on the map with its segments in order, the request's contact and about, and **who the course crosses**: for each course segment, the land managers (grants and datasets' `officialStatus.org`) and stewards whose grant covers it (`activeStewards` by role, `heldBy`), each with its organization's contact, grouped by organization with the segments it covers. Actions: Approve, Reject, Revoke (`confirm`), refused as decision 1 says. A decided grant stays listed until its grant window has ended.
- Built from the admin view kit (`badge`, `dataTable`, `at`, `actionForm`) and the Stewards page's existing map and evidence pieces: no new visual language, so no Impeccable round (the admin site has no surface brief; recorded in the surface brief).
- Added to `AdminPrivacyTest`'s pages with probes: it shows record content only from the club's request, as the stewardship application does.

### 7. Clients (surface brief `t-activitytracker-app-club-clubeventui-kt-10f38c05`, 4A)
- **Race card in Edit event** gains one row under Course and Window:
  - **Course closures**, with a state badge: Not asked, Waiting, Approved, Declined, Revoked, or "Changed · waiting" after a course or window change. Opens a sheet naming who the course crosses (from `club.getCourseCrossings`, decision 8), the grant window ("Sat, May 16 · 7:00 AM – 8:00 PM, 6 hours after the race"), the Contact and About fields, and Ask for a course grant (or Withdraw). Saved with the event from the save bar. Not offered while the organization isn't verified (the row says why).
- **Segment leaderboard:** on a raced segment, the last chip, Race efforts shown / hidden (decision 5), in `BoardFilters` and `BoardChoice`, drawn by `SegmentLeaderboardUi`'s chip row and iOS's `BoardMenu`; the Race mark on rows whose effort is a race effort.
- **Our trails:** a club holding a grant lists the course segments under the race's name; the status sheet opens with Schedule on, Starts and Ends filled with the race window. For any steward, the status sheet's Schedule row (decision 3).
- **Segment and Trail pages:** the race organizer's line between the land manager's and the steward's ("Closed for a race until 2:00 PM, per Wasatch Trail Series"), and a scheduled closure as "Closed Sat 7:00 AM – 2:00 PM" ahead of it.
- **Data:** no new repository. The request is a field of the race, saved with the event through the event repository; the crossings are one read on the clubs repository.
- iOS: the same rows and sheet in `ClubEventEditView`, the Schedule row in Our trails' status sheet, the race organizer's line in the segment and path pages, from the Kotlin states and texts only.

### 8. Lexicons
All in generated namespaces (`club`, `feed`), so `:tools-lexicon` writes the Kotlin and `LexiconMirrorTest` checks it.
- `club.eventDetails#race`: `courseGrant { contact, about }` (`#courseGrantRequest`).
- `club.defs#raceView` (from `add-race-organizers`): `courseGrant { state, windowEnd }`, to the club's owners, admins and moderators only; `state` known values `waiting`, `approved`, `rejected`, `revoked`.
- `club.trailUpdate`: `startsAt`, `endsAt`.
- `feed.defs#stewardStatus`: `startsAt`, `endsAt`. `#trailStewardship.role` gains `raceOrganizer`; `#trailStewardship.race` (`name`, `windowEnd`, optional `event`). Segment, path and crag views gain `raceOrganizer`.
- `feed.getSegmentLeaderboard`: the `raceEfforts` parameter (`shown`, `hidden`; unknown values refused), `raced` in its output, and `race` (boolean) on `#leaderboardEntry`. `feed.defs#effortView.notRanked` is unchanged.
- `club.getCourseCrossings` (a course of 1–20 segment URIs → per organization: its view, role and the segments it covers). Public data (grants are public), served to any signed-in viewer.

### 9. Storage and migration
One Flyway migration, **V131** (V127 venues and V128 amenities on `web-shell-next`; V129 `add-race-organizers` and V130 `whitewater-sections` are planned; the tasks check again before writing it):
- `course_grants`, `course_grant_requests`, `course_board_holds` (decisions 1 and 5);
- `club_trail_updates.starts_at`, `ends_at`;
- `segment_board_efforts.race_tier SMALLINT` (null when not a race effort), with an index on `(segment_uri, board, race_tier)` if the e2e timing asks for one.

`course_grant_requests` and the course rows go with the event and the club's events space (`HELD_ROWS`-style deletes with `club.eventDetails`, `dropSpace` of the events space); `course_grants` is operator data like `stewardships`: an approved grant stays while its race exists, since it marks the race's efforts; a rejected or revoked one is pruned by the maintenance worker 30 days after its window (its `admin_actions` rows keep the audit for 395 days). Existing updates have no window; existing board rows default to no race, and no race has a grant yet, so nothing backfills.

## Risks / Trade-offs

- [An organizer uses a course grant to close trails it has no permission for] → Operators decide each grant after checking with the land managers and stewards the review names; the grant is time-boxed to the race; a land manager's status still leads; Revoke ends it at once.
- [A closure posted in a members-only club's name reveals the race to everyone] → Only the closure, which the organizer chose to post publicly; the race's name and event go only to viewers who may see the event.
- [Two races on one segment at once] → The earlier approved grant's update is served; both races' holds mark efforts.
- [A scheduled closure and an "Open" posted after it disagree] → Decision 3: the windowed one leads while in effect, then the standing status returns.
- [`refreshCourseHolds` misses a writer and the flag drifts] → `BoardEffortsTest` compares each writer with a rebuild; the Health page's drift check and rebuild cover `race_tier` too.
- [Efforts marked as race efforts for a race nobody ran] → Only behind an operator's approval; revoking unmarks them at once, and the marks hide nothing unless a viewer chooses.

## Migration Plan

V131 adds the tables and columns. The indexer fills requests and grants as event details are indexed; the first deploy needs no backfill or requeue. Rollback: the new tables are unused by older code; older code ignores `race_tier` and `raceEfforts` (and so shows race efforts unmarked, which is the default anyway) and `starts_at`/`ends_at` (and so applies a windowed status for its whole life), which is acceptable for a rollback.

## Open Questions

None: the user settled the plan's two defaults on Dec 14, 2026 (no cap beyond the race window, decision 2; race efforts count everywhere and a viewer's chip hides them, decision 5).
