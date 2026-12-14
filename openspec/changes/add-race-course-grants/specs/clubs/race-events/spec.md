## ADDED Requirements

### Requirement: A race may ask for a course grant
A race SHALL be able to carry a course-grant request with a contact and a note on its land managers' permission, saved with the event. Removing the request, the race or the event SHALL withdraw it. A grant SHALL cover the race's whole window, whatever its length within the race's 31-day limit, plus 6 hours after it.

#### Scenario: Asking
- **WHEN** Wasatch Trail Series' club asks for a course grant on Corner Canyon Classic, whose window is Sat 7:00 AM to 2:00 PM, and saves
- **THEN** the grant is waiting for an operator

#### Scenario: A long challenge
- **WHEN** a resort's uphill challenge with a 21-day window asks for a course grant and an operator approves it
- **THEN** its closures count for the 21 days and 6 hours after

### Requirement: A changed course or window asks again
A rewrite that changes a race's course or window after an operator decided its grant SHALL set the grant back to waiting. A change to the request's text or the everyday-board choice SHALL keep the decision.

#### Scenario: Window moved
- **WHEN** the organizer moves an approved race's start from 7:00 AM to 8:00 AM
- **THEN** its grant reads "Changed · waiting" and its closures don't apply until an operator decides again

### Requirement: The Race card's Course closures row
The Race card in Edit event SHALL show a Course closures row with the grant's state (Not asked, Waiting, Approved, Declined, Revoked, Changed · waiting), opening a sheet that names the land managers and stewards whose grants cover the course's segments, shows the grant window with its 6-hour grace, and offers the contact and note with Ask for a course grant or Withdraw.

#### Scenario: Who the course crosses
- **WHEN** an organizer opens Course closures for a course over Draper City and Draper Trail Alliance trails
- **THEN** the sheet names Draper City (land manager) and Draper Trail Alliance (steward) with the segments each covers, and "Sat, May 16 · 7:00 AM – 8:00 PM"

### Requirement: The grant's state is for the club's organizers
A race's course-grant state SHALL be served only to its club's owners, admins and moderators. The request's contact and note SHALL be served to no client.

#### Scenario: A member
- **WHEN** a member who isn't an organizer opens the race
- **THEN** the event view carries no course-grant state

### Requirement: The everyday-board choice
The Race card SHALL offer "Count on everyday leaderboards", on by default. Turned off, the race's efforts SHALL be kept off its course segments' everyday leaderboards only while its course grant counts; its caption SHALL say so.

#### Scenario: Kept off
- **WHEN** an organizer of an approved race turns off Count on everyday leaderboards and saves
- **THEN** efforts on its course that start inside the race window leave the segments' everyday leaderboards, and the race board still lists them

### Requirement: Course closures are native on iOS
The iOS app SHALL draw the Course closures row and sheet and the everyday-board switch in SwiftUI from the same states and texts as Compose.

#### Scenario: Same badge
- **WHEN** a grant is waiting
- **THEN** the iOS row's badge reads the same as Compose's
