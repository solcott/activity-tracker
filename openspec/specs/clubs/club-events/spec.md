# clubs/club-events Specification

## Purpose

Defines club events: the events a club publishes in its events space, members' RSVPs with pace groups and a cap, weekly series, cancellation, who may see events and attendees, calendar export, and linking the activities attendees recorded to the event.

## Requirements

### Requirement: A club has one events space
A club's events SHALL live in one `community.lexicon.calendar.collection` space (the events space), key `self`, created by the club. It SHALL hold:
- the club's events (`community.lexicon.calendar.event`), event details and labels about events and RSVPs, in the club's own copy
- members' RSVPs (`community.lexicon.calendar.rsvp`) and RSVP details, in their own copies

Only the club's members and the AppView SHALL read the space. A detail record SHALL have the key of the event or RSVP it extends.

#### Scenario: Public club's space
- **WHEN** a Public club has an events space
- **THEN** the space is readable by its members and the AppView, and by no one else

#### Scenario: Another calendar app reads a club's events
- **WHEN** a member opens a calendar app that reads `community.lexicon.calendar.collection` spaces, signed in with a grant for that space type
- **THEN** that app finds the club's events and the member's own RSVPs in the club's events space, and our detail records beside them change nothing it shows

### Requirement: Admins turn events on for an existing club
A club with no events space SHALL show its owners and admins a "Turn on events" action on the Events tab. That action SHALL create the space with the policy clubs/club-events gives it and admit the AppView to read it. Members SHALL see "Events aren't on for this club yet" instead.

#### Scenario: Admin turns them on
- **WHEN** an admin of a club created before events taps "Turn on events"
- **THEN** the club gains its events space, and the tab shows "No upcoming events" with New event

#### Scenario: Group session lacks the new scope
- **WHEN** the admin's group session was granted before the calendar space type was used for events
- **THEN** the app asks them to sign in as the club again, creates nothing, and turns events on once they have

### Requirement: An event is a community calendar event written by the club
An event SHALL be a `community.lexicon.calendar.event` in the club's own copy of its events space. It SHALL hold:
- a name of 1 to 120 graphemes, and a description of at most 3000 graphemes
- a start, an end, an in-person mode and a status
- a meeting point as a named geo location

The AppView SHALL ignore events outside the club's own copy, and those with an empty or overlong name or description, or an end before the start.

#### Scenario: Event written
- **WHEN** an admin of Lone Peak Riders creates "Saturday dawn patrol" at 6:30 AM for 2 hours from the Corner Canyon trailhead
- **THEN** the club's copy of its events space gains a calendar event with that name, start, end and meeting point

#### Scenario: Event in a member's copy
- **WHEN** a member writes a calendar event into their own copy of the club's events space
- **THEN** the AppView ignores it

### Requirement: Event details extend the event
Each event SHALL have an `app.activitytracker.club.eventDetails` record with the same key in the club's copy. It SHALL hold:
- its kind (`workout`, `workday` or `social`) and sport group
- an optional route (a segment or a trail path)
- up to 6 pace groups and an optional cap of 1 to 500
- its time zone and an optional series

An event without details SHALL read as a workout with no sport group, pace groups or cap, in UTC.

#### Scenario: Pace groups
- **WHEN** an admin creates an event with No-drop and Fast pace groups
- **THEN** the event details record with the event's key holds both groups

#### Scenario: Another calendar app's event
- **WHEN** another Atmosphere app writes a calendar event as the club with no event details
- **THEN** the event is listed as a workout with no pace groups or cap, its times shown in UTC

### Requirement: Only organisers create and change events
The app SHALL offer New event, and Edit, Cancel and Delete for an event, only to the club's owners, admins and moderators. They SHALL write events through the club's group session, so an event stays with the club when its organiser leaves.

#### Scenario: Member
- **WHEN** a member with no other role opens the Events tab
- **THEN** no New event is offered, and an event's page has no Edit, Cancel or Delete

#### Scenario: Organiser leaves
- **WHEN** the moderator who created an event leaves the club
- **THEN** the event stays listed, unchanged

### Requirement: Weekly series
An organiser SHALL be able to repeat an event weekly. Saving a series SHALL create one event per week for the next 8 weeks, sharing a series id, and opening the club as an organiser SHALL top the series up to 8 weeks ahead without creating an occurrence twice. Editing or cancelling an occurrence SHALL offer "This event" and "This and following". Ending a series SHALL delete its future occurrences that have no RSVPs and cancel those that have.

#### Scenario: Series created
- **WHEN** an admin saves a Tuesday night ride repeating weekly
- **THEN** 8 Tuesday events are listed, each taking its own RSVPs

#### Scenario: Topped up
- **WHEN** the admin opens the club 3 weeks later
- **THEN** the series again reaches 8 weeks ahead, and no Tuesday has two events

#### Scenario: This and following
- **WHEN** an organiser moves the 4th occurrence to 6:00 PM for this and following
- **THEN** the 4th through 8th occurrences start at 6:00 PM, and the first three are unchanged

### Requirement: Cancelling and changing an event
Cancelling an event SHALL set its status to cancelled. A cancelled event SHALL stay listed with a "Cancelled" badge, and its RSVP control SHALL be closed. Changing the start or end of an event that has RSVPs SHALL set its status to rescheduled, shown as "Time changed". Deleting an event SHALL remove it, its event details, its RSVPs and its activity links from what the AppView serves.

#### Scenario: Cancelled
- **WHEN** an organiser cancels Saturday's ride
- **THEN** the event stays in Upcoming with "Cancelled", and no one can change their RSVP

#### Scenario: Time changed
- **WHEN** an organiser moves a ride with 5 Going from 6:30 AM to 7:00 AM
- **THEN** the event shows "Time changed" and keeps its 5 Going

### Requirement: Members RSVP in their own copy
A confirmed member SHALL answer an event with Going, Maybe or Not going. The answer SHALL be a `community.lexicon.calendar.rsvp` in their own copy of the events space, naming the event and keyed with its key, so changing an answer replaces the record. Maybe SHALL be written as `interested`. When the event has pace groups, Going or Maybe SHALL carry the chosen group in an `app.activitytracker.club.rsvpDetails` record with the same key, in the same copy.

#### Scenario: Going with a pace group
- **WHEN** bob, a member, answers Going in the Fast group
- **THEN** his copy of the events space holds one RSVP keyed like the event with status going, and an RSVP details record with that key naming Fast

#### Scenario: Changing an answer
- **WHEN** bob changes his answer to Not going
- **THEN** his RSVP for that event is replaced, not added to

#### Scenario: Answer from another calendar app
- **WHEN** bob answers Going from another calendar app, which writes no RSVP details
- **THEN** he is counted as Going with no pace group

### Requirement: The AppView ignores stray RSVPs
The AppView SHALL ignore an RSVP that names no event of that club, isn't keyed with its event's key, or comes from an author with no membership in the club.

#### Scenario: RSVP for another club's event
- **WHEN** an RSVP in a club's events space names an event of a different club
- **THEN** the AppView ignores it

### Requirement: RSVP writes need the space scope
A client SHALL refuse an RSVP, before writing anything, when the session's `space:` scope for `community.lexicon.calendar.collection` doesn't name both the RSVP collection and the RSVP details collection. It SHALL report that the member needs to sign in again and keep the answer they chose.

#### Scenario: Session from before events
- **WHEN** a member whose session predates the calendar space grant taps Going
- **THEN** nothing is written, and the app asks them to sign in again

### Requirement: The cap fills a waitlist
When an event has a cap, the AppView SHALL count as Going only the first Going answers, up to the cap, in the order they were first indexed. It SHALL show the rest as Waitlist, moving the earliest waitlisted member up when one of the Going changes their answer. Maybe and Not going SHALL NOT count toward the cap.

#### Scenario: Cap reached
- **WHEN** an event capped at 12 has 12 Going and carol answers Going
- **THEN** carol is shown as Waitlist, and the Going count stays 12

#### Scenario: Someone drops out
- **WHEN** one of the 12 Going changes to Not going
- **THEN** carol is shown as Going

### Requirement: Who may see events
The AppView SHALL serve a club's events (their time, meeting point, details and Going count) to its confirmed members, and, when the club is Public, to any signed-in viewer. It SHALL refuse them to anyone else, and for a club taken down or that it can't fully read, as it refuses the club's feed.

#### Scenario: Non-member of a Public club
- **WHEN** a signed-in non-member opens a Public club's Events tab
- **THEN** they see its events with Going counts, with no attendee list and no RSVP control

#### Scenario: Non-member of a members-only club
- **WHEN** a non-member asks for the events of a club that isn't Public
- **THEN** the AppView refuses them

### Requirement: Attendees are shown only to members
The AppView SHALL serve attendee lists, RSVP answers and "who went" only to a club's confirmed members. It SHALL leave out of attendee lists and counts any attendee who blocks the viewer or whom the viewer blocks.

#### Scenario: Blocked attendee
- **WHEN** a member views an event that an athlete they blocked is going to
- **THEN** that athlete is in neither the attendee list nor the Going count they see

### Requirement: The Events tab lists upcoming events, then past ones
The Events tab SHALL list upcoming events by start time, showing a weekly series once at its next uncancelled date with a way to its other dates, then past events from the last 90 days, most recent first, paged. Each row SHALL show a date block, the name, the time and meeting place, the Going count, the member's own answer, and a Cancelled, Time changed or Full badge when one applies. Times SHALL be shown in the event's time zone, with the viewer's own time added when their zone differs.

#### Scenario: Weekly series
- **WHEN** a club has a Tuesday ride repeating for 8 weeks
- **THEN** Upcoming shows it once at its next Tuesday, saying "Every Tuesday" and "7 more dates", which lists the other dates

#### Scenario: Empty
- **WHEN** a member opens Events for a club with no upcoming events
- **THEN** the tab says "No upcoming events", and an organiser also sees New event

#### Scenario: Different time zone
- **WHEN** a member in Denver views an event in Los Angeles at 6:30 AM
- **THEN** the row shows 6:30 AM PST and, muted, 7:30 AM in their own time

### Requirement: The event page
Opening an event SHALL show its route map or meeting-point map, its time, meeting point, kind, sport, pace groups and description, and Add to calendar. A member SHALL also see who is coming, grouped by pace group with the waitlist last, and, after the event ends, "Who went". An event SHALL open from a link at `/club/{club}/event/{key}`.

#### Scenario: Member opens an event
- **WHEN** a member opens Saturday's ride
- **THEN** the page shows the meeting-point map, the details, and who is going in each pace group

#### Scenario: Deleted event
- **WHEN** someone opens a link to an event that was deleted
- **THEN** the page says the event isn't available

### Requirement: The RSVP bar
While an event is upcoming and not cancelled, a member SHALL answer it from a bar kept at the bottom of the event page: Going, Maybe and Not going, plus the chosen pace group when there are groups. Going or Maybe with no group chosen SHALL ask for one first. On a full event the bar SHALL say Going joins the waitlist, and then show the member's place. A non-member SHALL see no bar; a cancelled event SHALL say so in its place.

#### Scenario: Choosing a group
- **WHEN** a member taps Going on an event with No-drop and Fast groups and hasn't chosen one
- **THEN** the app asks which group, and sends the answer once they pick

#### Scenario: Full event
- **WHEN** a member opens an event that is at its cap
- **THEN** the bar says Going will put them on the waitlist, and after answering it shows their waitlist place

#### Scenario: Refused
- **WHEN** the answer can't be written because the session lacks the scope
- **THEN** the bar goes back to the earlier answer and asks them to sign in again

### Requirement: Calendar export
Add to calendar SHALL produce a calendar file for the event on the device. A Public club's events from 30 days back to 8 weeks ahead SHALL be served as a calendar feed at `/club/{club}/events.ics` without sign-in. No calendar feed SHALL include attendees or RSVPs.

#### Scenario: Public feed
- **WHEN** a calendar app fetches a Public club's events feed
- **THEN** it gets the club's events with their times and meeting points, and no attendees

### Requirement: Members' private calendar feeds
A member SHALL be able to get a private feed URL for any of their clubs, and to reset it. A private feed SHALL be served only while its member is a confirmed member and the club can be fully read. Leaving the club or resetting the URL SHALL make the old URL answer not found.

#### Scenario: Private feed after leaving
- **WHEN** a member who subscribed to a members-only club's private feed leaves the club
- **THEN** their feed URL answers not found

#### Scenario: Reset
- **WHEN** a member resets their feed URL
- **THEN** the old URL answers not found and the new one serves the feed

### Requirement: Recorded activities are linked to the event
The AppView SHALL link an activity to an uncancelled workout event with a sport group when:
- its athlete is a confirmed member who answered Going or Maybe, with grouping Connected or Anyone
- it is in the event's sport group and not left out of its group
- it starts within 30 minutes of the event's start
- its shown track is within 500 m of the meeting point in its first 15 minutes, or has an effort on the route segment

A link SHALL be dropped when any of these stops holding.

#### Scenario: Went and recorded
- **WHEN** bob answered Going, chose grouping Anyone, and recorded a ride starting 5 minutes after the event from the trailhead
- **THEN** his ride is linked to the event

#### Scenario: Grouping off
- **WHEN** carol answered Going and rode with the group, but never turned grouping on
- **THEN** her ride isn't linked

#### Scenario: Didn't RSVP
- **WHEN** dave rode from the trailhead at the event's time without answering
- **THEN** his ride isn't linked

### Requirement: Who went shows only what the viewer may see
"Who went" SHALL show a linked activity to a member only when no block stands between them and its athlete, and they may see the activity at the narrowest of its tier and its Start time and Map categories.

#### Scenario: Shown
- **WHEN** a member who may see bob's linked ride opens "Who went"
- **THEN** bob's ride is listed

#### Scenario: Map hidden from the viewer
- **WHEN** bob's ride is Followers with its Map category Only me, and a member who follows him opens "Who went"
- **THEN** bob's ride isn't listed for that member

### Requirement: Calendar feed settings
Settings → Clubs SHALL offer, for each of the athlete's clubs with events, "Calendar feed", to copy or reset their private feed URL.

#### Scenario: Copy
- **WHEN** a member opens Calendar feed for their club and taps Copy
- **THEN** their private feed URL is copied

### Requirement: Coming up on Clubs home
Clubs home SHALL show "Coming up" above the athlete's clubs when any of their clubs has an upcoming event that isn't cancelled. It SHALL list up to 3 such events across those clubs, soonest first, each naming its club and showing the athlete's own answer, and opening the event. It SHALL show nothing when none is coming.

#### Scenario: Two clubs
- **WHEN** an athlete belongs to two clubs, one with a ride tomorrow and one with a run on Saturday
- **THEN** Coming up lists the ride then the run, each with its club and the athlete's answer

#### Scenario: Nothing coming
- **WHEN** none of the athlete's clubs has an upcoming event
- **THEN** Clubs home shows no Coming up section

### Requirement: The events space's policy
The events space's policy SHALL make every member role a reader and a writer, give `owner`, `admin` and `moderator` the permission to write as the club, and make `app` only a reader. Our clients' grants for the space SHALL name each collection they write, since the space type's declaration names only events and RSVPs.

#### Scenario: Member answers an event
- **WHEN** a member answers an event and picks a pace group
- **THEN** their RSVP and their RSVP details are both written to their own copy of the events space

#### Scenario: The AppView only reads
- **WHEN** the AppView syncs a club's events space
- **THEN** it reads it, and the policy lets it write nothing there

### Requirement: Event states are status badges
An event's Cancelled, Time changed or Full SHALL be a status badge, on its card and on the event page, tinted apart from the member's own answer, which stays a quiet badge.

#### Scenario: Full and going
- **WHEN** a member who is going views a full event
- **THEN** Full shows as a tinted status badge with its icon, and "You're going" as the quiet answer badge

#### Scenario: Cancelled on the event page
- **WHEN** a member opens a cancelled event
- **THEN** Cancelled under its title is the same status badge the card shows

### Requirement: An event may be a race
An event's details MAY carry a race: a course and a window (`clubs/race-events`). Only an event of a race organizer's club SHALL count as a race. A race SHALL keep every rule of club events, including who may see it, RSVPs, the cap, series and linking recorded activities.

#### Scenario: Race RSVPs
- **WHEN** a member answers Going to a race
- **THEN** the answer is an ordinary RSVP, and the race board still lists them only once they choose to be shown

### Requirement: An event shows the places another calendar app set
When a club's event carries locations other than its geo meeting point (an address, a place, a Foursquare or H3 location), the event page SHALL show the first address or place name under the meeting point, and editing the event in the app SHALL keep them.

#### Scenario: An address from another app
- **WHEN** the club's event, edited in another calendar app, carries the geo meeting point and an address "1 Trailhead Rd, Draper, UT"
- **THEN** the event page shows the meeting point and the address under it

#### Scenario: Editing keeps it
- **WHEN** an admin changes the event's time in the app
- **THEN** the address stays on the event
