# Spec Delta

## MODIFIED Requirements

### Requirement: Operators review stewardship applications
The admin site SHALL list open stewardship and land-manager applications with the organization, its domain and whether it verifies, the area or trails on a map, and the club's text, and SHALL let an operator approve, narrow the trails or the box (or approve no box), reject, or suspend an approved grant, recording who did it and when. A decision SHALL be refused when the club has applied again since the operator's page was loaded.

#### Scenario: Approving
- **WHEN** an operator approves Draper Trail Alliance's application
- **THEN** the stewardship is active, and the audit trail names the operator

## ADDED Requirements

### Requirement: Operators decide land-manager applications
For a land-manager application the admin site SHALL show the linked club, the organization's class and the jurisdiction asked for, and SHALL let an operator pick its boundary from the imported boundary datasets or draw one, recording the boundary's source with the decision.

#### Scenario: Picking a boundary
- **WHEN** an operator reviews @slco.gov's land-manager application and picks Salt Lake County from the boundary list
- **THEN** the grant is approved with that boundary, shown on the map, and the audit trail names the operator and the boundary's source


### Requirement: Operators confirm a new club
The admin site SHALL list grants waiting for a newly linked club, showing the organization, the old and new club and their owners, and SHALL let an operator confirm or suspend, recording who did it and when.

#### Scenario: Confirmed
- **WHEN** an operator confirms @slco.gov's new club
- **THEN** the grant counts again, and the new club's updates apply

### Requirement: Operators set organization classes
The admin site SHALL let an operator set or clear an organization's class (Government or Education), showing its domain and whether it verifies, and recording who did it and when.

#### Scenario: Setting a class
- **WHEN** an operator sets Government on @draper.ut.us
- **THEN** the class is stored with the operator's name, and draper.ut.us's badge shows Government while it verifies
