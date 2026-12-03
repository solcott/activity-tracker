# Design

## Context

- **What the spec suggests.** Atmosphere Groups points to `community.lexicon.calendar.*` for events in a group space.
- **Grouping today.** `GroupPairing` already pairs two opted-in athletes' activities that overlap in time and place. It rechecks the pair rule when a pair is read, and shows a partner only at the narrowest of the tier and the Start time and Map categories.

## Goals / Non-Goals

**Goals:**
- Events another atproto calendar app can read.
- RSVPs by members.
- Honest "who went" links that never reveal more than grouping would.

**Non-Goals:**
- Paid events or ticketing.
- Events open to non-members to RSVP (later: a Public club's events with RSVP for anyone).

## Decisions

- **The space.** It is `app.activitytracker.club.events`. Admins and moderators write events, members write RSVPs, `app` reads, and it is `publicRead` when the club is Public. Events are written as the club (group session), so they belong to the club rather than to whichever organiser made them. *Alternative:* members writing events. That's allowed later through an `organiser` role.
- **Lexicons.** The community calendar `event` and `rsvp` are mirrored as-is. Fields they lack go into our `club.eventDetails` sidecar keyed like the event: pace groups, sport group, route/segment refs, kind (`ride`, `run`, `workday`…), cap. Calendar apps see a normal event, and this app sees the rest.
- **Recurrence.** A weekly series is one event per occurrence, generated 8 weeks ahead by the client when saving, sharing a `seriesId`. Editing one or all follows the usual calendar choice. This keeps each RSVP attached to a concrete event.
- **Who went.** An event match is a third pairing source: an attendee's activity whose start lies within the event window ±30 min, starting within 500 m of the meeting point or overlapping the route. The match needs the athlete's grouping choice to be Connected or Anyone and an RSVP of Going or Maybe. It is shown per viewer at the narrowest of the activity's tier and its Start time and Map categories, like a grouping partner.
- **ICS.** `/club/{did}/events.ics` serves Public clubs only, and per-member tokenised URLs serve the rest. A token is revoked on leave.
- **UI.**
  - The event row is a date block (day number over month, the value-over-label rule), then the title, time and meeting place, and the Going count as an `AppStat`.
  - The event page header is a mosaic of the route map, or the meeting-point map, and the club cover.
  - RSVP is a segmented control, the one primary interaction, with a pace group picker when there are several.
  - Cancelled events show a small badge and stay listed, struck from "Upcoming".

## Risks / Trade-offs

- [The community calendar lexicon may change] → Mirror it at a pinned commit, and tolerate unknown fields.
- [Time zones] → Store UTC plus the meeting point's IANA zone, and show times in the event's zone with the viewer's zone in a muted line when they differ.

## Open Questions

- How far ahead to generate a series (8 weeks proposed).
