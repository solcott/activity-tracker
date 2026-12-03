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
- **RSVP:** Going, Maybe or Not going, per pace group. Attendees are listed to whoever may see members.
- **Interoperability:** events and RSVPs use the community calendar lexicons (`community.lexicon.calendar.event`, `community.lexicon.calendar.rsvp`), so other atproto calendar apps can show them.
- **Afterwards:** "Who went" links each attendee's activity that overlaps the event in time and place, using grouping's matching and consent rules. Each link shows only to viewers who may see that activity.
- **Calendar export:** add an event to your calendar (ICS) and subscribe to a club's calendar.
- **Work days:** an event kind of `workday` (trail work, a clean-up) that `add-trail-stewards` can show on trail pages.

## Capabilities

### New Capabilities
- `clubs/club-events`: events, RSVPs, pace groups, recurrence, cancellation, who sees what, export, and linking recorded activities.

### Modified Capabilities
- `clubs/club-hosting`: clubs gain the events space and its grants.
- `feed/group-activities`: an activity may be linked to a club event under the same consent rules.
- `spaces/appview-syncer`: club events spaces are synced.

## Impact

- Lexicons: the community calendar records (mirrored), `club.getEvents`, `club.getEvent` and `club.getEventActivities`, plus our pace-group and kind extensions in a sidecar record.
- AppView: events and RSVP tables, an ICS endpoint, and event-to-activity matching as a `group` job variant.
- Clients: the Events tab, the event page, the create/edit sheet with a meeting-point picker on the shared map, and RSVP controls.

## Later work (not in this change)

- Reminders and notifications.
- Carpooling.
- A post-event photo album shared from attendees' activities.
