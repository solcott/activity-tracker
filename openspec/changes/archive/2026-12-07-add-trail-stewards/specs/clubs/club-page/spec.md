## ADDED Requirements

### Requirement: Steward clubs show Our trails
An approved steward club's page SHALL offer an Our trails view after Events, listing every trail and segment it looks after, closed first then open. Each row SHALL show the name, the notice or tags with when it was last updated, and its status. For members who may post, a row's status SHALL open the status sheet: Open or Closed, a reopening date, a notice, condition tags and up to 4 photos, posted as the club. Those members SHALL also be able to post one update to several trails.

#### Scenario: Closing a trail
- **WHEN** an admin taps Corner Canyon's Open, chooses Closed until May 3 and posts
- **THEN** the update is posted as the club, and Corner Canyon moves under Closed

#### Scenario: A rider looks
- **WHEN** a rider who isn't a member opens Our trails
- **THEN** they see the trails and statuses, and tapping a row opens the trail

### Requirement: Manage club's Stewardship section
An organization club's Manage club SHALL show, in its Club view, a Stewardship section with its domain, its application or stewardship state, and who may post updates.

#### Scenario: Before verifying
- **WHEN** an owner of an organization club with no domain opens Manage club's Club view
- **THEN** Stewardship offers "Use your own domain", and Apply is held back until it verifies
