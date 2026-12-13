# segments/trail-updates Specification

## Purpose

Lets a steward say whether its trails are open or closed, until when and why, with a notice, condition tags and work days, as public club records that count only within its stewardship and are shown on the Trail and Segment pages beside land managers' status and riders' reports.

## Requirements

### Requirement: A trail update is a public record
A trail update SHALL be a `club.trailUpdate` written as the club in its trails space (`app.activitytracker.space.clubTrails`, key `self`), which anyone may read, naming the paths or segments it is about, with any of:
- a status (open or closed) and a reopening date
- a notice and up to 4 photos
- condition tags

It SHALL also carry an expiry at most 90 days ahead; a closure with a reopening date SHALL expire at the end of that day. An update without a status SHALL leave each subject's status as the club last set it: the status sheet SHALL start from the club's own status on one trail, and with neither Open nor Closed chosen for several, writing a status only once one is chosen. The AppView SHALL sync it from that space as it syncs the club's other spaces.

#### Scenario: Posting a closure
- **WHEN** Draper Trail Alliance posts Closed until May 3 with a notice for Corner Canyon Trail
- **THEN** a `club.trailUpdate` naming that trail is written as the club in its trails space, which anyone may read, expiring at the end of May 3

#### Scenario: A notice for several trails
- **WHEN** a steward posts a reroute notice to Corner Canyon, which it closed, and Ghost Falls, without choosing Open or Closed
- **THEN** the update carries no status, and Corner Canyon stays closed

### Requirement: A steward's status and notice count only within its stewardship
The AppView SHALL apply an update's status, notice and tags only to subjects within the approved grant of the organization the club holds or acts for (a stewardship, or a land manager's jurisdiction), and ignore the rest. An admin of an organization without one SHALL post for it as a trail report of their own naming the club, accepted under the report rules and caps of `segments/trail-reports`.

#### Scenario: Outside its trails
- **WHEN** a steward of the Draper foothills posts Closed for a trail in Park City
- **THEN** no status is applied there

#### Scenario: Not a steward
- **WHEN** an admin of an unapproved organization who rode a trail yesterday posts Muddy as Draper MTB from the trail report sheet
- **THEN** their own report names the club, counts as one report, and is shown "from Draper MTB (club)"

#### Scenario: Within a jurisdiction
- **WHEN** SLCo Parks Trails, acting for land manager @slco.gov, posts Closed for a trail wholly inside Salt Lake County's boundary
- **THEN** the status is applied as Salt Lake County's

### Requirement: Precedence of status
A segment or path's status SHALL come first from its land managers, whether a dataset or a land manager's update, then from an approved steward. When sources disagree, all SHALL be served and shown, the land managers' first and, within each rank, the stricter leading.

#### Scenario: Disagreement
- **WHEN** Draper City's dataset says Corner Canyon is closed and the steward says it's open
- **THEN** the page shows "Closed, per Draper City" first and "Open, per Draper Trail Alliance" under it

#### Scenario: Land manager update over steward
- **WHEN** Salt Lake County posts Closed for a trail with no dataset status and its steward says it's open
- **THEN** the page shows "Closed, per Salt Lake County" first and "Open, per Wasatch Trail Alliance" under it

#### Scenario: Land manager's dataset and update disagree
- **WHEN** Draper City's dataset says a trail is open and Draper City's own update says it's closed
- **THEN** the page shows "Closed, per Draper City" first and the dataset's "Open" under it

### Requirement: A steward's notice and tags
A steward's notice SHALL show on its subjects until it expires, at most one per steward per subject, the newest replacing older ones. A steward's condition tags SHALL lead the conditions summary for 14 days, shown as the steward's. A newer rider report of Closed SHALL still show beside them.

#### Scenario: Notice replaced
- **WHEN** the steward posts a new notice for Corner Canyon
- **THEN** only the new notice shows

### Requirement: Work days show on their trails
A club event of kind `workday` that names a trail SHALL show on that trail's page as its next work day, with Help out opening the event, until it starts.

#### Scenario: Work day
- **WHEN** Draper Trail Alliance schedules a work day on Corner Canyon for Sat, Apr 26
- **THEN** the Trail page shows "Work day · Sat, Apr 26, 8:00 AM" with Help out

### Requirement: A trail update may name crags
A `club.trailUpdate` MAY name crag sites among its subjects, with the same status, reopening date, notice, photos and expiry as for a trail. Its condition tags for a crag SHALL be the crag report's (Dry, Damp, Wet, Seeping). The AppView SHALL apply it to a crag only within the club's grant (`sites/crags`).

#### Scenario: Closing a crag
- **WHEN** a climbing coalition posts Closed until Jun 1 for Left Flank
- **THEN** a `club.trailUpdate` naming the Left Flank site is written as the club in its trails space, expiring at the end of Jun 1
