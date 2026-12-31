# clubs/race-events Specification

## Purpose

Lets a race organizer's club make one of its events a race: a course of segments in order and a race window, a state that moves from upcoming to live to results, a race page built on the event page, and the organizer's list of races.

## Requirements

### Requirement: A race is a club event with a course and a window
A race SHALL be a club event whose `club.eventDetails` carries a `race` object with a course of 1 to 20 segments in order, each a ranked segment of the event's sport group, and a window whose end is after its start and at most 31 days later. The event SHALL keep its kind `workout` and need a sport group.

#### Scenario: A race
- **WHEN** Wasatch Trail Series' club saves Corner Canyon Classic with four ride segments and a window of Sat, May 16, 7:00 AM to 2:00 PM
- **THEN** the event is a race with that course and window, and it keeps its RSVPs, calendar entry and activity links

### Requirement: The AppView reads only a valid course and window
The AppView SHALL drop course segments that are missing, unranked or of another sport group, and SHALL read an event whose course is then empty, or whose window is invalid, as an ordinary event.

#### Scenario: A lift in the course
- **WHEN** a course names a ride segment and a lift
- **THEN** the AppView keeps the ride segment and drops the lift

#### Scenario: Window too long
- **WHEN** a race's window is 40 days long
- **THEN** the event reads as an ordinary event

#### Scenario: An older client
- **WHEN** a client that doesn't know `race` opens Corner Canyon Classic
- **THEN** it shows a workout event

### Requirement: Only a race organizer's club may hold races
The AppView SHALL count an event's `race` only while its club is a race organizer: its kind is `raceOrganizer`, or it has a counted link to an account whose organization kind is `raceOrganizer`. Otherwise the event SHALL read as an ordinary event. Only the club's owners, admins and moderators SHALL be offered marking an event a race, as for any event change.

#### Scenario: Not a race organizer
- **WHEN** a riding club that isn't a race organizer writes an event with a `race` object
- **THEN** the event reads as an ordinary workout

#### Scenario: Link ends
- **WHEN** @wasatchtrails.org stops naming its club
- **THEN** the club's races read as ordinary events until the link counts again

### Requirement: A race has a state
A race SHALL be upcoming before its window starts, live while it is open, and showing results once it has closed. A cancelled race SHALL be cancelled whatever its window. The event view SHALL carry the state and the window.

#### Scenario: Live
- **WHEN** a viewer opens Corner Canyon Classic at 10:48 AM on May 16
- **THEN** its state is live, with 3 h 12 min left

### Requirement: Who may see a race
A race, its course, its state and its board SHALL be served exactly to those who may see its event (`clubs/club-events`): the club's confirmed members, and any signed-in viewer when the club is Public.

#### Scenario: Members-only club
- **WHEN** a non-member asks for a members-only club's race
- **THEN** the AppView refuses them, as for any of its events

### Requirement: The race page shows the course and the state
A race's event page SHALL keep the event page's order, draw the course on the map in order with its start and finish, and under the title show a band naming the state: "Starts in 3 days" with the window on the event's clock; "Live" with the time left and how many are listed; "Results" once closed. The band's words SHALL change as the window opens and closes without reloading. The page's own date line SHALL name the event's times as the meet-up ("Meet-up: Sat, May 16 · 6:30 AM – 3:00 PM MDT"), so they aren't read as the course's hours, and the line under it SHALL give the sport alone, the Race mark saying what it is.

#### Scenario: Upcoming
- **WHEN** a member opens Corner Canyon Classic three days before
- **THEN** the page shows the course map and "Starts in 3 days" with "Sat, May 16 · 7:00 AM – 2:00 PM MDT"

#### Scenario: The window opens
- **WHEN** the page is open as 7:00 AM passes
- **THEN** the band changes to Live without reloading

### Requirement: The race page's Course and Results cards
A race's event page SHALL show a Course card listing the segments in order with their lengths, each opening its segment, and a Results card with the first three listed as rows with gold medallions and no band, the viewer's own place, and All results opening the race board. While the race is upcoming, the Results card SHALL say results open when the race starts.

#### Scenario: Before the race
- **WHEN** a member opens the race while it is upcoming
- **THEN** the Course card lists the four segments, and the Results card says results open when the race starts

#### Scenario: Results
- **WHEN** a viewer listed 12th opens the race after it closed
- **THEN** the band reads Results, and the Results card shows the first three and their 12th place

### Requirement: Marking an event a race
Edit event SHALL offer organizers of a race organizer's club "This is a race", which opens a Race card with Course and Window rows. Course SHALL open a picker that adds ranked segments of the event's sport group in order, from search or from a segment group's members in a chosen direction, and lets them be reordered or removed. Window SHALL default to the event's start and end. While it is a race the form SHALL NOT offer the event's kind, which stays `workout`. The race SHALL be saved with the event from the save bar.

#### Scenario: Picking a course
- **WHEN** an organizer turns on This is a race, adds Ghost Falls, Clark's, Rush and Canyon Hollow, and saves
- **THEN** the event's details carry the race with those four segments in that order

#### Scenario: Not offered
- **WHEN** an admin of a club that isn't a race organizer edits an event
- **THEN** This is a race isn't offered

### Requirement: Race events in lists
An event card for a race SHALL add a Race badge, and while the race is live, a Live status badge, on the Events tab and Clubs home's Coming up.

#### Scenario: Live on Coming up
- **WHEN** a member opens Clubs home while Corner Canyon Classic is live
- **THEN** its card shows the Race badge and Live

### Requirement: The race page is native on iOS
The iOS app SHALL draw the race page, the Race card in Edit event and the race board in SwiftUI from the same states and texts as Compose.

#### Scenario: Same words
- **WHEN** the race is live
- **THEN** the iOS band reads the same as Compose's

### Requirement: A race may ask for a course grant
A race SHALL be able to carry a course-grant request with a contact and a note on its land managers' permission, saved with the event. Removing the request, the race or the event SHALL withdraw it. A grant SHALL cover the race's whole window, whatever its length within the race's 31-day limit, plus 6 hours after it.

#### Scenario: Asking
- **WHEN** Wasatch Trail Series' club asks for a course grant on Corner Canyon Classic, whose window is Sat 7:00 AM to 2:00 PM, and saves
- **THEN** the grant is waiting for an operator

#### Scenario: A long challenge
- **WHEN** a resort's uphill challenge with a 21-day window asks for a course grant and an operator approves it
- **THEN** its closures count for the 21 days and 6 hours after

### Requirement: A changed course or window asks again
A rewrite that changes a race's course or window after an operator decided its grant SHALL set the grant back to waiting. A change to the request's text SHALL keep the decision.

#### Scenario: Window moved
- **WHEN** the organizer moves an approved race's start from 7:00 AM to 8:00 AM
- **THEN** its grant reads "Changed · waiting" and its closures don't apply until an operator decides again

### Requirement: The Race card's Course closures row
The Race card in Edit event SHALL show a Course closures row with the grant's state (Not asked, Waiting, Approved, Declined, Revoked, Changed · waiting), opening a sheet that names the land managers and stewards whose grants cover the course's segments, says what the request gives or what its state means and what comes next, shows the closure window with its 6-hour grace, and offers the contact and note with Ask to close the course or Withdraw. Its words SHALL call it course closures throughout, never a grant, and name Activity Tracker, never operators.

#### Scenario: Who the course crosses
- **WHEN** an organizer opens Course closures for a course over Draper City and Draper Trail Alliance trails
- **THEN** the sheet names Draper City (land manager) and Draper Trail Alliance (steward) with the segments each covers, and "Sat, May 16 · 7:00 AM – 8:00 PM"

### Requirement: The grant's state is for the club's organizers
A race's course-grant state SHALL be served only to its club's owners, admins and moderators. The request's contact and note SHALL be served to no client.

#### Scenario: A member
- **WHEN** a member who isn't an organizer opens the race
- **THEN** the event view carries no course-grant state

### Requirement: Course closures are native on iOS
The iOS app SHALL draw the Course closures row and sheet in SwiftUI from the same states and texts as Compose.

#### Scenario: Same badge
- **WHEN** a grant is waiting
- **THEN** the iOS row's badge reads the same as Compose's
