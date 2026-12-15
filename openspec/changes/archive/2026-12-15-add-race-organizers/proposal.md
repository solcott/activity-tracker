# Proposal

## Why

Races and event series (a trail-running series, a gravel race, a resort's uphill challenge, a NICA league's race weekend) already run on trails and segments the app knows. Today they have no way to appear as themselves, close their course for race day, or show who rode it. Club events, the activities linked to them, and segment groups already cover most of a race. What's missing is an organizer kind, a time-boxed right over the course, and a board for race day. `add-organization-accounts` built the organization, its two-way club link and grants, and left races for this change.

## What Changes

- **Race organizers are a new organization kind.** An account or club declares `raceOrganizer`. It is verified like any organization: a domain handle, a class from a registry-gated domain, or an operator's review. Its page lists its races.
- **A race is a club event with a course.** The linked club's organizers mark an event as a race. They give it a course (segments in order, picked one by one or from a segment group) and a race window (start and end, at most 31 days). Races keep everything club events already have: RSVPs, the calendar, linking recorded activities.
- **A race board.** Each race has a board of finishes on the full course that started inside the window. It is built only from efforts the viewer may already see, at their usual tiers. Blocks apply, and athletes who hide from leaderboards are left out.
- **Racers opt in to the board, per race.** No one is listed until they choose "Show me on this race's results" for that race, from their RSVP, the board or their own activity. The choice is private, in their `self` space. It is off by default for everyone, so a minor in a NICA race is never listed unless they choose it, and the app needs no age data.
- **Race pages.** The event page adds the race state (upcoming, live, results), the course and the results.

Split out to `add-race-course-grants`, planned after this change: course grants per race with a grace period, trail updates with a start and an end, a race organizer's closures ranking between land managers and stewards, keeping race-day efforts off everyday leaderboards, and the admin review of course grants.

Out of scope: official timing or chip results imported from timing companies, registration and payment, wave or category starts beyond the board's existing sport and bracket filters, and signed-out race pages.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/add-race-organizers-*.html`; they're working material and aren't committed.

- **Surfaces:** the race page (the course map, the window, and the upcoming, live and results states), the race board, the racer's "Show me on this race's results" choice, and the organizer's flow for marking an event a race and asking for a course grant, on Compose and iOS.
- **Builds on** the event page (`ClubEventUi.kt`, iOS `ClubEventPageView`) with its RSVP bar, Edit event (`ClubEventEditUi.kt`, iOS `ClubEventEditView`), the leaderboard screen (`SegmentLeaderboardUi`, iOS `SegmentLeaderboardView`), Our trails' status sheet, and the organization page's tabs (`ProfileTexts.tabs(kind)`).
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `ClubEventUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `clubs/race-events`: a race as a club event with a course and a window, race states, the race page, marking an event a race, and an organizer's races.
- `segments/race-boards`: the race board and the per-race opt-in to results.

### Modified Capabilities
- `clubs/organization-accounts`: the `raceOrganizer` kind and its page.
- `clubs/club-events`: an event may be marked a race, which only organizers of a race organizer's club may do; race badges on event cards.

## Impact

- **Lexicons:**
  - A `raceOrganizer` value on `actor.organization#kind` and `club.profile#kind`.
  - A `race` object on `club.eventDetails`: the course and the window; `race` on `club.defs#eventView`.
  - A new private `feed.raceResultsOptIn` record in the athlete's `self` space, naming the event.
  - `club.getRaceBoard` and `club.getRaces` queries; `viewer.races` on the athlete's own activity view.
- **AppView:**
  - Index race details from club events spaces, and the opt-in from `self`, via one Flyway migration.
  - Build race boards at read time from the segment boards' efforts, with the opt-in.
  - Update `privacy-model.md`: the opt-in, and which finishes a race board serves to whom.
- **Clients:**
  - Marking an event a race, and picking a course and window.
  - The race page and its board.
  - The results choice on the RSVP bar, the board and the activity page.
  - The Races tab on an organizer's page.
- **Policy:** a NICA league needs nothing beyond the per-race opt-in, which is off for everyone (design.md, decision 3).
