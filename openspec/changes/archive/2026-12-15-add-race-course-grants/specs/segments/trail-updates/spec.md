## MODIFIED Requirements

### Requirement: Precedence of status
A segment or path's status SHALL come first from its land managers, whether a dataset or a land manager's update, then from a race organizer whose course grant counts there, then from an approved steward. When sources disagree, all SHALL be served and shown, the land managers' first, the race organizer's next and, within each rank, the stricter leading.

#### Scenario: Disagreement
- **WHEN** Draper City's dataset says Corner Canyon is closed and the steward says it's open
- **THEN** the page shows "Closed, per Draper City" first and "Open, per Draper Trail Alliance" under it

#### Scenario: Land manager update over steward
- **WHEN** Salt Lake County posts Closed for a trail with no dataset status and its steward says it's open
- **THEN** the page shows "Closed, per Salt Lake County" first and "Open, per Wasatch Trail Alliance" under it

#### Scenario: Land manager's dataset and update disagree
- **WHEN** Draper City's dataset says a trail is open and Draper City's own update says it's closed
- **THEN** the page shows "Closed, per Draper City" first and the dataset's "Open" under it

#### Scenario: Race organizer between them
- **WHEN** during Corner Canyon Classic Draper City says Clark's is open, Wasatch Trail Series closes it for the race, and Draper Trail Alliance says it's open
- **THEN** the page shows "Open, per Draper City", then "Closed for a race until 2:00 PM, per Wasatch Trail Series", then "Open, per Draper Trail Alliance"

## ADDED Requirements

### Requirement: A trail update may carry a start and an end
Any steward's trail update SHALL be able to carry a start and an end. Its status SHALL then apply only between them, while its notice and tags show from when it was posted until it expires. A missing start SHALL read as when it was posted, a missing end as its expiry, and an end after the expiry as the expiry; an end not after the start, or a start more than 90 days ahead, SHALL leave the update without a status.

#### Scenario: Scheduled closure
- **WHEN** on Wednesday Draper Trail Alliance posts Closed for Corner Canyon from Sat 7:00 AM to 2:00 PM with a notice
- **THEN** the notice shows from Wednesday, the trail reads closed only from Sat 7:00 AM, and open again after 2:00 PM

#### Scenario: End before start
- **WHEN** an update's end is before its start
- **THEN** it sets no status, and its notice still shows

### Requirement: A scheduled status leads while it is in effect
Of one club's updates whose status is in effect, one with a start and an end SHALL lead over those without, the newest first within each. With an end, the served status SHALL say when it ends in place of a reopening date.

#### Scenario: Open posted before the race
- **WHEN** a steward schedules Closed for Saturday 7:00 AM to 2:00 PM, then on Thursday posts Open with no window
- **THEN** the trail reads open until Saturday 7:00 AM, closed until 2:00 PM, and open after

### Requirement: The status sheet schedules an update
Our trails' status sheet SHALL offer Schedule, off by default, with Starts and Ends, for any steward.

#### Scenario: Scheduling
- **WHEN** a steward turns on Schedule, picks Sat 7:00 AM to 2:00 PM and posts Closed
- **THEN** the update carries that start and end

### Requirement: A race organizer posts closures on its course
A club holding an approved course grant SHALL list the race's course segments in Our trails under the race's name, and its owners, admins and members with the `steward` role SHALL post for them from the status sheet, which SHALL open with Schedule on and Starts and Ends set to the race window, kept within the grant window.

#### Scenario: Posting a race closure
- **WHEN** an admin of Wasatch Trail Series' club opens Corner Canyon Classic in Our trails and posts Closed
- **THEN** the update names the course segments with Sat 7:00 AM to 2:00 PM as its start and end

### Requirement: A race organizer's update counts only on its course in its window
A race organizer's update SHALL count as the race organizer's only on segments of a counting course grant's course, named directly, and only from the race window's start to 6 hours after its end. Its status SHALL apply only within both its own window and that one. Elsewhere and at other times it SHALL NOT count as the race organizer's.

#### Scenario: Grace
- **WHEN** a race closes at 2:00 PM and its organizer posts a notice at 6:00 PM about a downed tree on the course
- **THEN** the notice shows until 8:00 PM and then no longer counts

#### Scenario: Off the course
- **WHEN** the organizer posts Closed for a trail that isn't on the course
- **THEN** no race organizer status is applied there

#### Scenario: Before the window
- **WHEN** the organizer posts Closed a day before the race
- **THEN** it applies from the window's start only

### Requirement: A race closure names its race only to those who may see it
A race organizer's status and notice SHALL be shown to every viewer as the race organizer's, "for a race". The race's name and event SHALL be shown only to viewers who may see the event.

#### Scenario: Members-only club
- **WHEN** a non-member opens a segment closed by a members-only club's race
- **THEN** it reads "Closed for a race until 2:00 PM, per Wasatch Trail Series", with no race name or link
