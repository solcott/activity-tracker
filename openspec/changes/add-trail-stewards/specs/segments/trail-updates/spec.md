## ADDED Requirements

### Requirement: A trail update is a public record
A trail update SHALL be a `club.trailUpdate` in the club's repo, naming the paths or segments it is about, with any of:
- a status (open or closed) and a reopening date
- a notice and up to 4 photos
- condition tags

It SHALL also carry an expiry at most 90 days ahead. The AppView SHALL index it from Jetstream.

#### Scenario: Posting a closure
- **WHEN** Draper Trail Alliance posts Closed until May 3 with a notice for Corner Canyon Trail
- **THEN** a public `club.trailUpdate` naming that trail is written as the club, expiring May 3

### Requirement: A steward's status and notice count only within its stewardship
The AppView SHALL apply an update's status and notice only to subjects within the club's approved stewardship. An update from an organization without one SHALL count as one trail report from the club, accepted only when the posting admin has an effort there in the last 30 days, under the report rules and caps of `segments/trail-reports`.

#### Scenario: Outside its trails
- **WHEN** a steward of the Draper foothills posts Closed for a trail in Park City
- **THEN** no status is applied there

#### Scenario: Not a steward
- **WHEN** an unapproved organization posts Muddy for a trail its admin rode yesterday
- **THEN** it counts as one report, shown "from Draper MTB (club)"

### Requirement: Precedence of status
A segment or path's status SHALL come first from a land manager's dataset, then from an approved steward. When both exist and disagree, both SHALL be served and shown, the stricter leading.

#### Scenario: Disagreement
- **WHEN** Draper City's dataset says Corner Canyon is closed and the steward says it's open
- **THEN** the page shows "Closed, per Draper City" first and "Open, per Draper Trail Alliance" under it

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
