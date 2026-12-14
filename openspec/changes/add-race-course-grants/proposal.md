# Proposal

## Why

`add-race-organizers` gives races a course, a window and a board, but an organizer still can't close the course for race day or keep race efforts from skewing the everyday boards. This change adds a time-boxed right over a race's course. It was split from `add-race-organizers` during that change's design round (Dec 13, 2026).

## What Changes

- **Course grants are per race and time-boxed.** A race organizer's club asks for a course grant from its race's Race card in Edit event. An operator decides it; the review shows the land managers and stewards whose jurisdiction the course crosses, and the operator checks with them outside the app (decided in the design round). The organizer must be a verified organization with a linked club, as for any grant.
- **Closures in the window.** While the window is open, and for 6 hours after it ends (decided in the design round), the organizer may post closures and notices on the course's segments, using the existing trail-update record with a start and an end. A closure ranks below a land manager's status and above a steward's.
- **Trail updates may carry a start and an end**, for any steward, not just races.
- **Race-day efforts and the everyday boards.** By default, efforts inside a race window still count on the course segments' normal leaderboards. An organizer with an approved grant can keep them off those boards for the window.
- **Admin review.** The review queue covers course grants.

## Design round

The surfaces were drawn and chosen in `add-race-organizers`'s round (`.impeccable/surfaces/t-activitytracker-app-club-clubeventui-kt-10f38c05.md`, choice 4A): a Course closures row with the grant's state badge in Edit event's Race card, opening a sheet naming who the course crosses, and posting closures from Our trails' status sheet with the race's window filled in. The tasks close with the Impeccable finish review against that brief.

## Capabilities

### Modified Capabilities
- `clubs/organization-accounts`: course grants under "Grants need a club".
- `clubs/race-events`: the Race card's Course closures and everyday-boards rows.
- `segments/trail-updates`: a start and an end; a race organizer's closure counts only inside its grant's window and ranks between land managers and stewards.
- `segments/segment-leaderboards`: efforts inside a race window may be left off the everyday boards when the organizer chooses.
- `admin/segment-tools`: the review queue covers course grants and shows the land managers and stewards whose jurisdiction the course crosses.

## Impact

- **Lexicons:** `startsAt` and `endsAt` on `club.trailUpdate`; the course-grant request and the everyday-board choice on `club.eventDetails#race`.
- **AppView:** a `course_grants` table keyed by the event (the stewardship tables allow one grant per organization), windowed update ranking, and a race-window flag on board efforts, via a Flyway migration; `privacy-model.md`.
- **Admin site:** course-grant review.
- **Clients:** the Race card's closures row and sheet, and the status sheet's race window.
