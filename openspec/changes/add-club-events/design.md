# Design

## Context

- **What the spec suggests.** Atmosphere Groups points to `community.lexicon.calendar.*` for events in a group space. Those lexicons (MIT) were last changed at `lexicon-community/lexicon` commit `91c50cbd` (2026-05-18, `rsvpExpected`). That repository is now archived and development has moved to Tangled (`lexicon.community/lexicons`).
  - `calendar.event` is keyed by TID and needs only `name` and `createdAt`. Its optional fields are `description`, `startsAt`, `endsAt`, `mode`, `status`, `locations`, `uris` and `rsvpExpected`. `status` takes `planned`, `scheduled`, `rescheduled`, `cancelled` or `postponed`. `locations` is a union of a URI, an address, a Foursquare place, a WGS84 `geo` (latitude and longitude as strings) and an H3 cell.
  - `calendar.rsvp` is keyed by TID and holds a `subject` strong ref and a `status` of `interested`, `going` or `notgoing`.
  - Neither lexicon declares any length limit.
- **How discussions settled club spaces** (`add-club-discussions`, archived 2026-12-04):
  - A club's modality space is created by the club with `org.atgrp.policy` grants per role, never with `publicRead`. The group host keeps the members space members-only (`MembersSpaceFixed`), and club spaces follow it.
  - Records written as the club are indexed only from the club account's copy, as `club.pin` is.
  - Member writes go through the user's `space:` scope. A session without it is refused before writing.
  - Existing clubs get the space through "Turn on" for owners and admins. A group session without the widened `CLUB_SCOPE` reports scope missing.
  - The AppView syncs the space through `ClubSpaceTypes` (`index/ClubIndex.kt`) and drops its records 24 hours after it stops being readable.
- **Who sees inside a club today** (`api/ClubViews.kt`):
  - Confirmed members, through `readsMembers` with `access == FULL`.
  - A club is Public when its `meta` is readable by anyone and its profile isn't `unlisted`, the same test `searchClubs` uses.
- **Grouping today.** `GroupPairing` (`segments/GroupPairing.kt`, a `group` job in `SegmentJobs`) pairs two opted-in athletes' activities from their groupable segment tracks (`groupableTracks()`). A pair is rechecked when read, and a partner is shown only at the narrowest of the activity's tier and its Start time and Map categories.
- **Routes.** The app has no route records. An event's route is a segment (`feed.segment`) or a trail path (`feed.path`).

## Goals / Non-Goals

**Goals:**
- Club events and RSVPs in the club's own space, in the community calendar's shapes, so another Atmosphere calendar app admitted to the club can read them.
- Public clubs can show their events to anyone. Members-only and invite-only clubs show them only to members.
- Honest "who went" links that never reveal more than grouping would.

**Non-Goals:**
- Paid events or ticketing.
- RSVPs from non-members, even on a Public club's events.
- Members creating events. That would come later through an `organiser` role.
- Reminders and notifications, carpooling, and photo albums (proposal: later work).
- Moderating events and RSVPs, which belongs to `add-club-moderation`.

## Decisions

- **One space per club: `app.activitytracker.space.clubEvents`, key `self`.** This mirrors `space.clubDiscussion`. The proposal called it `app.activitytracker.club.events`, but space types live under `space.*`. Its policy:

  | Role | Grants |
  |---|---|
  | `member` | read; write (RSVPs in their own copy) |
  | `moderator`, `admin`, `owner` | the same, plus permission to write `calendar.event` and `club.eventDetails` as the club |
  | `app` | read |

  There's no `publicRead`, for the reason discussions gave. A Public club's events reach non-members through the AppView only (below). So another calendar app sees them only if the club admits it. That falls short of the proposal's interop goal, and the trade is accepted.
- **Events are written as the club.** An organiser (owner, admin or moderator) writes events through the club's group session, as pins are written. The event belongs to the club, so it stays when its organiser leaves. The AppView indexes `calendar.event` and `club.eventDetails` only from the club account's copy. The same records in a member's copy are ignored.
- **Records.**
  - **`community.lexicon.calendar.event`**, mirrored as-is in `core/lexicon` under its own package and pinned to `91c50cbd`. Unknown fields are kept. We write:
    - `name`: 1–120 graphemes. This is our limit, checked by the client and when indexed.
    - `description`: at most 3000 graphemes.
    - `startsAt` and `endsAt`, both required by us.
    - `mode` `inperson`.
    - `status` `scheduled`, or `rescheduled` once the time changes after RSVPs exist, or `cancelled`.
    - `locations[0]`: a `geo` meeting point, with its `name`.
    - `rsvpExpected: true`.
  - **`app.activitytracker.club.eventDetails`**, a sidecar keyed with the event's rkey. It holds what the calendar lexicon lacks:
    - `kind` (open enum): `workout` (default), `workday` or `social`
    - `sportGroup`: a segment sport group, required for `workout`
    - `route`: an optional strong ref to a segment or path
    - `paceGroups`: 0–6 groups of `{id, name ≤ 40 graphemes, pace?}`
    - `cap`: optional, 1–500
    - `timeZone`: the meeting point's IANA zone
    - `seriesId`: optional
    
    Calendar apps see a normal event, and this app sees the rest. An event without a sidecar reads as a `workout` with no sport group, a cap or pace groups, in UTC.
  - **`community.lexicon.calendar.rsvp`**, in the member's copy, keyed with **the event's rkey**. That gives each member one RSVP per event, so changing an answer is a `putRecord` of the same key. `interested` shows as Maybe.
  - **`app.activitytracker.club.rsvpDetails`**, keyed like the RSVP. It holds `paceGroup`, the chosen group's id.
  - The AppView ignores an RSVP:
    - whose subject isn't an event of that club
    - that isn't keyed with the event's rkey
    - from an author with no membership row in the club
- **Who sees what.**

  | Viewer | Events (time, place, details, Going count) | Attendees, "who went", RSVP |
  |---|---|---|
  | Confirmed member | yes | yes |
  | Signed-in non-member, Public club | yes | no |
  | Signed-out (ICS only), Public club | yes, through the public feed | no |
  | Anyone else | refused | refused |

  A club that isn't `FULL`, or is taken down, is refused as it is for its feed. Blocks apply: a blocked attendee is left out of the attendee list and counts.
- **Cap.** Going RSVPs are ordered by when they were first indexed. The first `cap` are Going and the rest are Waitlist. When one of the Going changes their answer, the next on the waitlist moves up. The AppView decides this when the event is read, so no client has to enforce it.
- **Recurrence.** A weekly series is one event per occurrence, created 8 weeks ahead when the organiser saves, all sharing a `seriesId`.
  - Opening the club as an organiser tops the series up to 8 weeks ahead, so a series never runs dry. The write is idempotent through rkeys derived from `seriesId` and the date.
  - Edit and cancel offer "This event" or "This and following".
  - Ending a series deletes its future occurrences that have no RSVPs, and cancels the ones that do.
- **Time zones.** `startsAt` and `endsAt` are stored in UTC, with the meeting point's IANA zone in the sidecar. Times show in the event's zone. When the viewer's zone differs, their own time is added as a muted line.
- **Who went.** An event link is a third pairing source, beside matched and invite pairs, stored in its own `club_event_activities` table. An activity is linked to an event when all of these hold:
  - its athlete has a Going or Maybe RSVP
  - its athlete is a confirmed member
  - its athlete's grouping choice is Connected or Anyone, so the track is groupable
  - the event is a `workout`, isn't cancelled, and has a sport group
  - the activity is in that sport group and isn't `groupExcluded`
  - it starts between 30 minutes before and 30 minutes after `startsAt`
  - either its shown track comes within 500 m of the meeting point in its first 15 minutes, or it has an effort on the event's route segment

  There's no follow rule, because an event link joins an athlete to the club's event rather than to another athlete. The job runs as a `group` job variant (`event`):
  - when a groupable track is indexed for an athlete with a recent RSVP
  - when an RSVP or event changes
  
  The link is rechecked when read and dropped with any of its conditions. Showing it to a viewer needs all of these:
  - the viewer is a confirmed member
  - neither has blocked the other
  - the viewer may see the activity at the narrowest of its tier and its Start time and Map categories, as for a grouping partner
- **ICS.**
  - **Single event.** "Add to calendar" builds the event's `.ics` on the device and shares it, with no server round trip.
  - **Public club feed.** `GET /club/{did}/events.ics` serves a Public club's events from 30 days back to 8 weeks ahead, without attendees. It needs no sign-in.
  - **Member feed.** A member asks for their own feed URL with `club.getCalendarFeed`. That creates or returns a random 32-byte token, of which the AppView stores only the SHA-256, one per member per club. `club.resetCalendarFeed` replaces it.
    - `GET /club/{did}/events.ics?t=…` serves the feed while the token's owner is a confirmed member and the club is `FULL`. Otherwise it answers 404.
    - Leaving the club or resetting the feed revokes the token. The token row is deleted when its owner leaves.
  - This is new private data, and the privacy statement names it.
- **Existing clubs.** "Turn on events" shows on the Events tab for owners and admins, exactly as for discussions. New clubs get the space in `ClubRepository.create`, which stays idempotent.
- **Scopes.**
  - `CLUB_SCOPE` gains creating `space.clubEvents` and writing `calendar.event` and `club.eventDetails` there.
  - The user `space:` scope gains `space.clubEvents` with `calendar.rsvp` and `club.rsvpDetails`.
  - Moderators act as the club only for events, through the group session their role signs in to. The host maps the moderator's grant.
- **Series in the list.** `club.getEvents` with `when: upcoming` returns each series once, at its next date that isn't cancelled, with `moreDates` (its other upcoming dates). `club.getEvents` with a `series` id returns that series' upcoming dates, cancelled ones included. Grouping in the query keeps paging honest: a page never splits a series. `when: past` doesn't group.
- **Coming up.** `club.getUpcomingEvents` (cursorless, limit 3) returns the next upcoming, uncancelled events across the viewer's clubs where they are a confirmed member, each with its club and the viewer's own answer. It answers with the same admission as `getEvents`, so the AppView serves nothing new.

## UI

Shaped with Impeccable on 2026-12-04 and confirmed by the user. The layout was chosen the same day from three phone sketches (seed:3f1eae6ef4864006): the user picked the Ride notice board over the Meeting-point map and Weekly rides first, taking series grouping from the latter and keeping the map for the event page. It stays inside the Trailhead Board (DESIGN.md) and the Clubs surface brief.

### Job and audience
- **Mode:** Operate.
- **The member** opens the club on a phone, often the evening before or the morning of. They want to know: when, where to meet, who's coming, am I in? After the ride they come back to see who went.
- **The organiser** (owner, admin or moderator) sets up a weekly ride once and adjusts single dates, more often on a phone than a desk.
- **A non-member of a Public club** browses events to decide whether to join.

### Outcome
- The member's main act is answering Going, Maybe or Not going, in one tap, with a pace group when there are several.
- Success means they never hunt for the meeting point or the time, and see their own answer on every surface that shows the event.
- What only this app can show: "Who went" is built from recorded rides under each viewer's privacy rules, not from who said they'd come.

### Direction
- **Thesis:** an event reads like a ride notice pinned at the trailhead. A date you can see from across the room, the meeting point on a map, the pace groups, and one way to say you're in.
- **Focal moment:** the RSVP bar.
- **Violet** marks only the member's chosen answer and New event.
- **Badges:** Cancelled, Time changed, Full, Waitlist and the answer badges are neutral `MarkBadge`s, never violet or amber.
- **Map:** the meeting point is a pin in ink on the static map. A route segment is drawn in the chart violet, as the viewer's own route is, never in trail-sign colours.
- **Anti-goals:**
  - a month calendar grid as the main view
  - countdown timers
  - attendee avatars stacked on rows or over the map
  - an amber "hot event"
  - a filled button on any event row

### The club page's view row
- Feed, Events, Discussions, Stats and About become `AppViewRow` (`ui/adaptive`): the segmented control's pills, with the selected one filled Dusk Slate Container with a check. They are never underline tabs.
- **Compact widths:** the row scrolls horizontally and snaps the selected pill into view, with a fade at the trailing edge when more pills are off screen.
- **Medium and wider:** all five sit in one row, like the segmented control today.
- **iOS:** capsules in a horizontal `ScrollView`, since the system's segmented `Picker` can't scroll.
- It pins under the bar exactly as the current control does.
- DESIGN.md's "A page's views" records that a page with more than four views scrolls them this way.

### Events tab
A list view: the header folds and the row pins.
- New event is the region's one filled pill, for organisers only.
- An "Upcoming" heading over event cards. Each card has:
  - **The date block:** 56dp, on a tonal tile, weekday over day number over month, the number largest.
  - The name, two lines at most.
  - The time ("6:30 – 8:30 AM"), and under it, muted, the viewer's own time when their zone differs.
  - The meeting place.
  - Trailing: the Going count as an `AppStat` ("8" over "going"), and the member's own answer as a small badge ("You're going", "Maybe").
  - Under the title, the badges Cancelled (the name dims to ink muted), Time changed and Full.
  
  The card opens the event page and holds no action of its own.
- **Series grouping.** A weekly series shows in Upcoming once, at its next date that isn't cancelled, so a club's Tuesday ride never fills the list eight times.
  - Its card adds a line under the place: a repeat icon, "Every Tuesday", and a text link "7 more dates".
  - The link opens the series' dates as a list of compact rows: date, time, Going count and the member's answer. Each row opens that date's event page.
  - A cancelled date of a series stays in that list with its badge.
  - One-off events list as ordinary cards between the series by date.
  - Past ungroups: each date that has passed is its own card.
- A "Past" heading follows with the same cards, paged, with muted date blocks.
- **States:**
  - loading and failed
  - "No upcoming events", plus New event for organisers
  - the members' off line
  - the admins' "Turn on events", and its sign-in-as-the-club note

### Event page (`ClubEventScreen`)
- **Header:** the club header's mosaic form. The map is the big tile, beside the club cover:
  - the meeting point as an ink pin labelled "Meet here"
  - the route segment or path in the chart violet when there is one
  
  The map leads the page, since this is where the meeting point matters. With no map, it's a plain title card.
- **Title block:**
  - the name in headline
  - a large date line ("Sat, Dec 6 · 6:30 – 8:30 AM MST"), with the viewer's own time muted under it
  - the meeting point as a place row that opens directions in Maps
  - the sport icon with the kind, as one muted line ("Workout · Ride")
  - the badges
- **Pace groups:** one card with a row per group, holding the name, the pace, and its Going count trailing. The member's own group takes the "you" tint.
- **Description:** a text card.
- **Who's coming** (members): person rows grouped by pace group, with Maybe under each group's Going and Waitlist last under its own heading. The first 8 show, then "All 23" opens the full list.
- **Who went** (past events, members): the linked rides as feed cards, then one muted line saying only rides people let you see are shown. With none, that line alone.
- **Add to calendar:** a text button at the end.
- **The ⋯ menu:** Edit, Cancel event and Delete for organisers. Delete confirms with an outlined destructive action.
- **Deleted:** "This event isn't available".

### RSVP bar
For members, while the event is upcoming and not cancelled.
- It's pinned to the bottom, as a thread's comment field is, and holds a three-way segmented control (Going, Maybe, Not going) that is the page's one choice.
- With pace groups, a menu chip beside it names the chosen group ("Fast ▾"). Answering Going or Maybe with no group chosen opens the picker first.
- The answer applies at once, with saving progress in the bar.
- A refusal undoes the selection and shows the sign-in-again note above the bar.
- When the event is full, the bar says "Full · you'll be on the waitlist" before the answer is sent. A waitlisted member sees "Waitlist · 2nd".
- On a cancelled event the bar is replaced by a muted "This event was cancelled".
- A non-member sees no bar.
- Wide windows move the bar to the top of the 400dp side pane beside the details, as the Save bar does.

### Create and edit sheet
- A form of summary strips, as Create club is, with the Save bar's publish form: "Posts the event" over its parts ("Sat, Dec 6 · 2 pace groups · for members").
- **Strips:**
  - Title and Description
  - Kind and sport
  - When: date, start time and duration; on iOS the system pickers
  - Meeting point: the shared map picker with a pin and place search; the time zone is shown muted by its full name, with Change opening its picker (it defaults to the device's zone rather than coming from the pin)
  - Route: optional, starred segments and nearby paths
  - Pace groups: up to 6, each a name and an optional pace
  - Cap: optional, a stepper
  - Repeats weekly: a toggle; when on, its line reads "8 weeks ahead, kept topped up"
- Editing a series asks "This event / This and following" in a dialog when Save is tapped, not up front.

### Elsewhere
- **Clubs home "Coming up":** a section above "Your clubs", shown only when something is coming. It holds up to 3 events across the member's clubs as compact event cards, with the club's avatar in place of the meeting place and the member's answer badge. There's no "See all": each club's Events tab holds its own list.
- **Activity page:** a muted line under the author line, "Lone Peak Riders · Saturday dawn patrol", where both names are links.
- **Settings → Clubs → Calendar feed:** per club, with Copy and Reset. Reset is outlined and asks first, saying old subscriptions stop.

### Shared pieces and text
- **Shared pieces:**
  - `AppViewRow` goes in `ui/adaptive`.
  - `EventDateBlock` and `ClubEventCard` go in `:app-common-ui`, and `iosApp/iosApp/Design` gets their native forms, since Clubs home uses them too.
  - The RSVP bar is the event page's own.
- **Text:** `ClubEventTexts` in `:feature-club-api` chooses the date block, time span, own-time line, badges, answer badge and waitlist place, over `DateText` and `AppText.Time` in the event's zone.
- **Accessibility:**
  - The date block reads as one phrase ("Saturday, December 6").
  - The RSVP segments are at least 48dp, or 44pt on iOS.
  - At large text the date block stacks above the title instead of shrinking.

## Integration (7.1)

Exercised on the local stack (PDS 0.6.0's OAuth provider, group host 0.10.0, Jetstream). The AppView ran from this change's code on :8091 over a copy of the local database (`appview_events`, where V93 applied), with `APPVIEW_PUBLIC_URL` `http://host.docker.internal:8091` and the shared AppView's `APPVIEW_DID`. The steps are in `ClubEventsLiveTest` (`core/data` jvmTest), which runs only when `CLUB_EVENTS_LIVE` names five fresh test accounts (founder, two members, outsider, old club's founder), with `CLUB_EVENTS_APPVIEW` naming the AppView. All eight steps passed in one run of 28 s:

- **Create.** A Public club gets its events space; the club session's grant may create it and write `calendar.event` and `club.eventDetails`, and the AppView admits the founder to the club's events.
- **Series.** The founder saves a weekly ride workout with Fast and Social pace groups and a cap of 2. All 8 dates are indexed a week apart, and upcoming events list the series once, with 7 more dates.
- **Waitlist.** The founder, then the first member, then the second answer Going (each counted before the next). Going is 2 of 2, the second member is waitlisted and sees waitlist place 1 and their pace group.
- **Drop-out.** The first member answers Not going; the second member is moved up (Going still 2, no waitlist place).
- **Outsider.** A non-member sees the Public club's upcoming events without answers, `getEvent` gives them no attendees, and `getEventActivities` is `403 NotAllowed`. A members-only (Private) club answers them `403 NotAllowed`.
- **Who went.** The waitlisted-then-going member turns grouping on (Anyone) and publishes a public ride starting 2 minutes after the event's start at its meeting point. The matcher's `event` job links it, and Who went lists it to them and to the founder within seconds.
- **Feeds.** The Public club's `events.ics` answers 200 with the series and no attendee. The member's private feed URL answers 200 and then 404 once they leave the club, while the public feed still answers.
- **Old club.** A club made without an events space (provisioned, roles, club space and profile, the AppView admitted) has none, `canTurnOnEvents` is true, turning events on makes the space, and an event saved there is listed.

Findings:

- **(a) Space declaration.** The shared PDS's lexicon authority didn't have `app.activitytracker.space.clubEvents` (`scripts/dev.sh` publishes the declarations from whichever checkout runs it), so it was published on its own, as `publish-lexicons.sh` does. Without it, the `space:` grant for events is never given. Run `publish-lexicons.sh` once this change lands.
- **(b) A second AppView needs its own notify endpoint.** With the default public URL (the tunnel, which reaches the shared AppView on :8081), the host's `confirmRegistration` for every new club space went to the AppView that didn't issue the token, so each sync failed with "the notify endpoint did not confirm the registration". A public URL the host reaches (`host.docker.internal`) with the shared `APPVIEW_DID` fixed it. The test also sends a `notifyClub` after each write, so it doesn't wait for the 5-minute pull.
- No product bugs found.

## Risks / Trade-offs

- [The community calendar lexicon has moved and may change] → Mirror it pinned at `91c50cbd` with unknown fields kept. Our own fields stay in sidecars, so a change upstream touches only the mirror.
- [Calendar interop is weaker than proposed, because the space isn't publicly readable] → Public clubs still publish through the ICS feed. Revisit if the group host allows `publicRead` on modality spaces.
- [Members could write events into their own copy] → Those are ignored, since only the club's copy is indexed, just as members' pins are.
- [ICS tokens are bearer URLs] → They are random, stored hashed, scoped to one club, revoked on leave and resettable, and the feed carries no attendees.
- [A series written ahead clutters a club that stops meeting] → Ending a series removes future occurrences that have no RSVPs.
- [Event matching cost] → It is bounded to athletes with a Going or Maybe RSVP on an event within 30 minutes of their activity's start, so a few rows per job.

## Open Questions

- None blocking. A series is created 8 weeks ahead (confirmed 2026-12-04).
