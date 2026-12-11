# Spec Delta

## MODIFIED Requirements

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
