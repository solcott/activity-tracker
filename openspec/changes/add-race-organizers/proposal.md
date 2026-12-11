# Proposal

## Why

Races and event series (a trail-running series, a gravel race, a resort's uphill challenge, a NICA league's race weekend) already run on trails and segments the app knows. Today they have no way to appear as themselves, close their course for race day, or show who rode it. Club events, the activities linked to them, and segment groups already cover most of a race. What's missing is an organizer kind, a time-boxed right over the course, and a board for race day. `add-organization-accounts` built the organization, its two-way club link and grants, and left races for this change.

## What Changes

- **Race organizers are a new organization kind.** An account or club declares `raceOrganizer`. It is verified like any organization: a domain handle, a class from a registry-gated domain, or an operator's review.
- **A race is a club event with a course.** The linked club's organizers mark an event as a race. They give it a course (an ordered list of segments, or a segment group) and a race window (start and end). Races keep everything club events already have: RSVPs, the calendar, linking recorded activities.
- **Course grants are per race and time-boxed.** An organizer applies for a course grant naming the race. An operator approves it, and the land manager or steward whose jurisdiction the course crosses may also be asked. While the window is open, the organizer may post course closures and notices on the course's segments, using the existing trail-update record with a start and an end. A closure ranks below a land manager's status and above a steward's. The grant ends with the window, plus a short grace period.
- **A race board.** Each race has a board of efforts on the full course that started inside the window. It is built only from efforts the viewer may already see, at their usual tiers. Blocks apply, and athletes who hide from leaderboards are left out.
- **Racers opt in to the board, per race.** No one is listed until they choose "Show me on this race's results" for that race, from their RSVP or their linked activity. The choice is private, in their `self` space. It is off by default for everyone, so a minor in a NICA race is never listed unless they choose it, and the app needs no age data.
- **Race-day efforts and the everyday boards.** By default, efforts inside a race window still count on the course segments' normal leaderboards. An organizer can choose to keep them off those boards for the window, for races where neutral zones or course marshals would skew them.
- **Race pages.** The event page leads with the course map, the window and the race state (upcoming, live, results). An organizer's page lists its races.

Out of scope: official timing or chip results imported from timing companies, registration and payment, wave or category starts beyond the board's existing sport and bracket filters, and standing grants that are not tied to a single race.

## Capabilities

### New Capabilities
- `clubs/race-events`: a race as a club event with a course and a window, race states, and the race page.
- `segments/race-boards`: the race board, the per-race opt-in to results, and the race window's effect on everyday leaderboards.

### Modified Capabilities
- `clubs/organization-accounts`: the `raceOrganizer` kind, and its course grants under "Grants need a club".
- `clubs/club-events`: an event may be marked a race, which only organizers of an organization's linked club may do.
- `segments/trail-updates`: an update may carry a start and an end, and a race organizer's closure counts only inside its grant's window and ranks between land managers and stewards.
- `segments/segment-leaderboards`: efforts inside a race window may be left off the everyday boards when the organizer chooses.
- `admin/segment-tools`: the review queue covers course grants and shows the land managers and stewards whose jurisdiction the course crosses.

## Impact

- **Lexicons:**
  - A `raceOrganizer` value on `actor.organization#kind` and `club.profile#kind`.
  - A `race` object on `club.eventDetails`: the course, the window and the everyday-board choice.
  - `startsAt` and `endsAt` on `club.trailUpdate`.
  - A new private `feed.raceResultsOptIn` record in the athlete's `self` space, keyed by the event.
  - A `getRaceBoard` query.
- **AppView:**
  - Index race details from club events spaces.
  - Course grants on the existing grant tables, with a window, via a Flyway migration.
  - Rank windowed updates.
  - Build race boards from existing efforts, with the opt-in read from `self`.
  - Update `privacy-model.md`: the opt-in, and which efforts a race board serves to whom.
- **Admin site:** course-grant review.
- **Clients:**
  - Marking an event a race, and picking a course.
  - The race page and its board.
  - The results opt-in on the RSVP bar and the activity page.
  - The race list on an organizer's page.
- **Policy:** decide whether a NICA league needs anything beyond per-race opt-in (see `add-delegated-verifiers`).
- **Design round:** when this change is proposed in full (design, specs, tasks), its client surfaces go through an Impeccable design round before the specs are written.
