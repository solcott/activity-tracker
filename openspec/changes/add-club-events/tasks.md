# Tasks

## 1. Lexicons and scopes

- [x] 1.1 Mirror `community.lexicon.calendar.event` and `calendar.rsvp`, and the `community.lexicon.location.*` defs, as-is from `lexicon-community/lexicon` at `91c50cbd`, using the `lexicon-change` skill.
  - Add the JSON under `lexicons/community/lexicon/` with a note on its source and MIT licence.
  - Mirror them in `core/lexicon` in their own package, keeping unknown fields.
  - Add the `Nsid`s, and keep them out of `indexedCollections`.
  
  Verify with round-trip tests, including an event with every location kind and an unknown field.
- [x] 1.2 Add `space/clubEvents.json` (the space type), `club/eventDetails.json` and `club/rsvpDetails.json`.
  - `eventDetails`:
    - `kind` is an open enum: `workout`, `workday` or `social`
    - `sportGroup`
    - `route`: a strong ref to a segment or path
    - `paceGroups`: 0–6 groups of `{id, name ≤ 40 graphemes, pace?}`
    - `cap`: 1–500
    - `timeZone`
    - `seriesId`
  - `rsvpDetails` holds `paceGroup`.
  
  Mirror them, and verify with round-trip tests.
- [x] 1.3 Add `club/getEvents.json` (club, `when`: upcoming or past, optional `series`, cursor, limit; `#eventView` gains `moreDates`), `club/getEvent.json` (uri), `club/getEventActivities.json` (uri, cursor), `club/getUpcomingEvents.json` (limit, at most 3, each event with its club), `club/getCalendarFeed.json` and `club/resetCalendarFeed.json`.
  - `club/defs.json` gains `#eventView`:
    - the event's fields and details
    - status, Going count, the viewer's RSVP and pace group
    - `canRsvp` and `canEdit`
  - It also gains `#attendeeView`, with the profile, answer, pace group and `waitlisted`.
  
  Add the descriptors, and verify with descriptor tests.
- [x] 1.4 Widen the scopes:
  - `CLUB_SCOPE` gains creating `space.clubEvents` and writing `calendar.event` and `club.eventDetails` there
  - the user's `space:` scope gains `space.clubEvents` with `calendar.rsvp` and `club.rsvpDetails`
  
  Verify with `AtprotoConfig` and `SpaceScopes` tests for the grants, and for a session without them reporting the scope as missing.
- [x] 1.5 Run the `lexicon-auditor` agent over these lexicons and fix what it reports.

## 2. AppView: sync and index

- [x] 2.1 Add migration V93, the next free number. It creates:
  - `club_events`: uri, club_did, rkey, name, description, starts_at, ends_at, status, meeting point (lat, lon, name), kind, sport_group, route_uri, pace_groups JSON, cap, time_zone, series_id, indexed_at
  - `club_rsvps`: club_did, event_rkey, author, status, pace_group, first_going_at, indexed_at
  - `club_event_activities`: event_uri, activity_uri, athlete
  - `club_calendar_tokens`: club_did, member, token_hash, created_at
  
  Verify `MigrationTest` passes on H2.
- [x] 2.2 Add the events space and its collections to `ClubSpaceTypes`, so `ClubDiscovery.found` announces it and `SpaceSyncer` syncs it. Make `notifyClub` add it at once. Verify with a `ClubSpaces` sync test: the space is gained, and a refusal backs off and drops it after 24 hours.
- [x] 2.3 Index `calendar.event` and `club.eventDetails` only from the club account's copy, merging both into the `club_events` row. Drop:
  - one from a member's copy, a repo or any other space
  - an empty or overlong name or description
  - an end before the start
  
  A delete also removes the event's RSVPs and links. Verify with indexer tests for each case, an event with no details, and replayed ops.
- [x] 2.4 Index `calendar.rsvp` and `club.rsvpDetails` from members' copies. Drop an RSVP that names no event of the club, isn't keyed with the event's rkey, or comes from an author with no membership row. Keep `first_going_at` across answers, so the waitlist order holds. Verify with tests for each case and for an answer that changes.
- [x] 2.5 Drop a club's events, RSVPs and links 24 hours after its events space stops being readable. Delete a member's calendar token when they leave. Verify with tests using the clock fake.

## 3. AppView: serving

- [x] 3.1 Add an `eventAdmission` beside `readsMembers` in `api/ClubViews.kt`:
  - confirmed members see events and attendees
  - signed-in viewers of a Public club see only events
  - everyone else is refused
  - a club that isn't `FULL`, or is taken down, is refused
  
  Verify with tests for a member, a Public club's non-member, a members-only club's non-member, and a taken-down club.
- [x] 3.2 Add `club.getEvents`:
  - upcoming by start time
  - past from the last 90 days, newest first
  - a keyset cursor
  - the Going count per viewer, with blocks applied and the cap honoured
  - upcoming returns each series once at its next uncancelled date, with `moreDates`; `series` lists one series' dates, cancelled included; past doesn't group
  
  Verify with tests for ordering, paging without repeats, a cancelled event staying in place, the count with a blocked attendee, a series shown once with its next date moving on when that one is cancelled, and a series' own dates list.
- [x] 3.2a Add `club.getUpcomingEvents`. It returns the next upcoming events that aren't cancelled, across the clubs where the viewer is a confirmed member and the club is `FULL`, soonest first, each with its club and the viewer's own answer. Verify with tests for:
  - two clubs interleaved by start
  - a cancelled event left out
  - a club the viewer left
  - nothing coming
- [x] 3.3 Add `club.getEvent` with attendees for members, grouped by pace group. Going past the cap is `waitlisted`, in `first_going_at` order. `canRsvp` is set for members of an uncancelled event. `canEdit` is set for owners, admins and moderators. Verify with tests: the cap and a drop-out moving the waitlist up, non-members getting no attendees, and `NotFound` for a deleted event.
- [x] 3.4 Add the `event` variant of the `group` job (`SegmentJobs`), enqueued when a groupable track is indexed for an athlete with a Going or Maybe RSVP within the window, and when an RSVP or event changes. It links per the `club-events` rule:
  - start within ±30 minutes
  - within 500 m of the meeting point in the first 15 minutes of the shown track, or an effort on the route segment
  - sport group, `groupExcluded`, and the grouping choice
  
  Verify with tests for each condition, including a privacy-zone start, and for the link dropping when the RSVP, grouping, the event or membership changes.
- [x] 3.5 Add `club.getEventActivities` for members. It shows each link only when no block stands between the viewer and the athlete, and at the narrowest of the activity's tier and its Start time and Map categories, reusing the grouping partner check in `api/GroupViews.kt`. Add the linked event to `activityView` for viewers who would see the link there. Verify with tests for a Followers ride with Map Only me shown to a follower, a block, and a non-member.
- [x] 3.6 Add `GET /club/{did}/events.ics`:
  - with no token, a Public club only
  - with `?t=`, the token's member while they are confirmed and the club is `FULL`, otherwise 404
  - events from 30 days back to 8 weeks ahead, with UTC times and `TZID`, and no attendees
  
  Add `club.getCalendarFeed` (create or return the token, storing only its SHA-256) and `club.resetCalendarFeed`. Use an iCalendar library from Maven Central if one fits (CLAUDE.md "Prefer libraries"). Verify with route tests for the public feed, a members-only club without a token, a valid token, a token after leaving, and a reset token.
- [x] 3.7 Update the AppView privacy statement in `AGENTS.md` and `.agents/rules/appview.md`. It covers what is stored from events spaces, the derived links, the hashed feed tokens, who each is served to, and the 24-hour drop. While there, correct `space/clubDiscussion.json`'s description, which still says the space is public when the members space is. Verify `scripts/check-agent-sync.sh` passes.

## 4. Client data

- [x] 4.1 `ClubRepository`:
  - Create the events space in `create`, idempotent on retry, with the role grants and no `publicRead`.
  - Add `turnOnEvents(club)`, which creates the space and sends `notifyClub`.
  
  Verify with `MockEngine` tests for a retry after a failed space create and for a scope-missing group session.
- [x] 4.2 Add a `ClubEventRepository`:
  - `events(club, when, cursor)`, `event(uri)` and `activities(uri, cursor)`
  - `save(club, draft, scope)`, which writes the event and details through the group session. A weekly series gets 8 occurrences with rkeys derived from `seriesId` and the date. The `scope` is this event, or this and following.
  - `cancel`, `delete` and `endSeries`. Ending a series deletes future occurrences without RSVPs and cancels the rest.
  - `topUpSeries(club)`, which brings each series the organiser can see up to 8 weeks ahead
  - `rsvp(event, answer, paceGroup)`, which writes to the member's copy keyed with the event's rkey, refused before writing when the user's scope lacks the space
  - `calendarFeed(club)` and `resetCalendarFeed(club)`
  - `upcoming()` for Clubs home
  
  Verify with repository tests for the series rkeys being stable across top-ups, editing this and following, ending a series, the RSVP key and replacement, and the scope refusal.
- [x] 4.3 Add `EventIcs` in `core/data` commonMain, building a single event's `.ics` for Add to calendar. Use a KMP iCalendar library if one covers every target, otherwise a small writer with line folding and escaping. Verify with tests for escaping, folding and `TZID`.

## 5. Club page Events

The UI follows the brief in design.md's UI section.

- [x] 5.0 Add the shared pieces:
  - `AppViewRow` in `ui/adaptive`: the segmented control's pills, scrolling on compact widths, snapping the selected pill into view, with a trailing fade when pills are cut off; one row from Medium width.
  - `EventDateBlock` and `ClubEventCard` in `:app-common-ui`, with their native forms in `iosApp/iosApp/Design`.
  
  The date block reads as one phrase, and at large text it stacks above the title. Add component screenshots at `@PreviewComponentVariants`, light, dark and large text. Verify with UI tests for the snap and the accessibility phrase.

- [x] 5.1 Add `ClubTab.Events` between Feed and Discussions, offered by `eventAdmission`, and switch the club page's control to `AppViewRow` (iOS: capsules in a horizontal `ScrollView`), pinned under the bar as today. `ClubState` gains:
  - the events as a `PagedState` for Upcoming and Past
  - `eventsOn`, `canTurnOnEvents` and `canCreateEvent`
  
  `ClubEventTexts` in `-api` holds the date block, the time with the viewer's own time, the badges (Cancelled, Time changed, Full), the answer badge, the waitlist place, and the empty and off lines. Verify with presenter tests for the tabs offered to a member, to a Public club's non-member and to a members-only club's non-member, for "Turn on" only for owners and admins, for the scope-missing prompt, and for the series top-up running only for organisers.
- [x] 5.2 Compose `ClubEventsUi`:
  - event rows with a date block, the name, the time and place, the Going `AppStat`, and the Cancelled and Time changed neutral badges
  - series grouping: a series once at its next date with "Every Tuesday · 7 more dates", opening its dates list
  - New event for organisers, "No upcoming events", the members' off state, and the admins' "Turn on events"
  
  Add samples in `:app-fixtures`, a UI test, a `ContentLoadingConformanceTest` entry and screenshots. Verify `:feature-club-ui:jvmTest` and the screenshot suite pass after updating references, and look at them.
- [x] 5.3 Add `ClubEventScreen(club, event)`:
  - the header: route map, or meeting-point map, with the club cover
  - the details
  - the pace groups card, with the member's own group tinted
  - for members, Who's coming by pace group (Maybe under Going, Waitlist last, the first 8 and then "All N"), and "Who went" after the event
  - the RSVP bar pinned at the bottom, or atop the side pane in wide windows:
    - Going, Maybe and Not going, with a pace group menu chip
    - it asks for a group when none is chosen
    - it says "Full · you'll be on the waitlist" first, then shows the waitlist place
    - a refusal undoes the answer and shows the sign-in note
    - a cancelled event shows its line in place of the bar
  - Add to calendar
  - Edit, Cancel and Delete for organisers
  
  Add a link route `/club/{club}/event/{rkey}` under the club page, with a `LinkSample`. Verify with presenter, UI, `LinkCoverageTest` and screenshot tests: full, waitlisted, refused, cancelled, past with and without linked rides, a non-member's view, and the not-available state.
- [x] 5.4 Add the create and edit sheet (`ClubEventEditScreen`):
  - the title, description, and kind and sport group
  - the start date, time and duration
  - the meeting point, picked on the shared map, with its time zone taken from the point
  - the route picker (starred segments, nearby paths)
  - the pace groups, the cap and the weekly repeat
  - the "This event / This and following" choice when editing a series
  
  Save is enabled within the limits, and the input is kept on a refusal. Verify with presenter and UI tests for the limits, a series save, editing this and following, and the scope refusal.
- [x] 5.4a Add "Coming up" to Clubs home above "Your clubs": up to 3 `ClubEventCard`s with the club's avatar in place of the meeting place and the answer badge, shown only when something is coming. Verify with presenter, UI and screenshot tests for it shown and absent.
- [x] 5.5 Name the linked event on the activity page (`feature/activity`), opening `ClubEventScreen`. Verify with presenter and UI tests.
- [x] 5.6 In Settings → Clubs, add "Calendar feed" per club with events, to copy or reset the URL. Verify with presenter and UI tests.

## 6. iOS

- [x] 6.1 Replace `ClubPage.swift`'s `tabPicker` with the scrolling capsule row and add `.events`. Add native `ClubEventsView`, `ClubEventView` with the RSVP bar in a bottom `safeAreaInset`, the edit sheet, Clubs home's Coming up and the Calendar feed row, built from `iosApp/iosApp/Design`, with:
  - `ScreenRegistry` entries and `KotlinTypes` aliases
  - generated strings (`generateIosResources`)
  - `#Preview`s and snapshot suites
  
  Add to calendar uses the shared `.ics` through the share sheet. Verify the iOS build passes with no new Swift export stubs, and the snapshot suites pass on an iOS 26.0 simulator.

## 7. Integration

- [x] 7.1 On the local stack, test end to end:
  - create a club and check it has an events space
  - an admin creates a weekly series with pace groups and a cap of 2
  - three members answer Going, and the third is waitlisted
  - one drops out, and the third is moved up
  - a non-member of a Public club sees events without attendees, and a members-only club refuses them
  - a member with grouping on uploads a ride from the meeting point, and it appears in "Who went"
  - the public and private ICS feeds answer, and the private one answers 404 after the member leaves
  - an old club turns events on
  
  Record what was exercised in the change's design.md.
- [x] 7.2 Run an Impeccable critique of the Events tab, event page and edit sheet against the brief in design.md, fix what it finds, and record `AppViewRow`, the date block, the event card and the RSVP bar in DESIGN.md ("A page's views" gains the more-than-four-views row).
- [x] 7.3 Run `./gradlew check` and the iOS snapshot suites, and fix what they report.

## Workflow follow-up

- Archive with `openspec-archive-change add-club-events` once verified.
- `add-club-moderation` should cover events and RSVPs as well as discussions.
- `add-trail-stewards` can show `workday` events on trail pages.
