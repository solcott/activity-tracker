# Proposal

## Why

Group rides, runs and ski days are the heart of most clubs: a time, a meeting point, a route and who's coming. Afterwards, the club wants to see who actually went and how it went. Depends on `add-clubs-core`, and reuses grouping (`feed/group-activities`) to link the activities people recorded.

## What Changes

- **An Events tab on the club page.** Upcoming events first, then past events.
- **An event has:**
  - a title and description
  - a start time and estimated duration
  - a meeting point on a map
  - an optional route or segment
  - a sport group, and optional pace or level groups ("No-drop 25 km/h", "Fast 32 km/h")
  - an optional attendee cap
  - repeats (weekly)
  - cancelled and changed states
- **Who sees events:** a Public club's events are shown to anyone signed in, and served as a public calendar feed. Other clubs show their events only to members.
- **RSVP:** members only, answering Going, Maybe or Not going, with a pace group. Attendees are listed only to members, and the waitlist fills past an event's cap.
- **Organisers:** owners, admins and moderators create and edit events as the club.
- **Interoperability:** events and RSVPs use the community calendar lexicons (`community.lexicon.calendar.event`, `community.lexicon.calendar.rsvp`), so other atproto calendar apps can show them.
- **Afterwards:** "Who went" links each attendee's activity that overlaps the event in time and place, using grouping's matching and consent rules. Each link shows only to viewers who may see that activity.
- **Calendar export:** add an event to your calendar (ICS) and subscribe to a club's calendar.
- **Work days:** an event kind of `workday` (trail work, a clean-up) that `add-trail-stewards` can show on trail pages.

## Capabilities

### New Capabilities
- `clubs/club-events`: events, RSVPs, pace groups, recurrence, cancellation, who sees what, export, and linking recorded activities.

### Modified Capabilities
- `clubs/club-hosting`: clubs gain the events space and its grants.
- `clubs/club-records`: the AppView indexes and keeps events and RSVPs.
- `clubs/club-feed`: the club page's control gains Events.
- `feed/group-activities`: an activity may be linked to a club event under the same consent rules.
- `spaces/appview-syncer`: club events spaces are synced.

## Impact

- Lexicons: the community calendar records (mirrored), the `space.clubEvents` space, the `club.eventDetails` and `club.rsvpDetails` sidecars, and `club.getEvents`, `club.getEvent`, `club.getEventActivities`, `club.getUpcomingEvents`, `club.getCalendarFeed` and `club.resetCalendarFeed`.
- AppView: events, RSVP, event-link and calendar-token tables, ICS endpoints, and event-to-activity matching as a `group` job variant. The privacy statement names the RSVPs, links and tokens.
- Clients: a scrolling view row on the club page, the Events tab, the event page with its RSVP bar, the create/edit sheet with a meeting-point picker on the shared map, Clubs home's Coming up, and the calendar feed in Settings.

## Later work (not in this change)

- Reminders and notifications.
- Carpooling.
- A post-event photo album shared from attendees' activities.
