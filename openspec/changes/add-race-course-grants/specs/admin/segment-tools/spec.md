## ADDED Requirements

### Requirement: Operators review course grants
The admin site SHALL list course grants waiting for a decision, oldest first, then decided ones until their grant window has ended, each with the race organizer and its evidence (domain and whether it verifies, class, outside verifications, vouches), its club, the race's name, window and state, the course on a map with its segments in order, and the request's contact and note.

#### Scenario: Listed
- **WHEN** Wasatch Trail Series asks for a grant on Corner Canyon Classic
- **THEN** the Stewards page lists it under Course grants as waiting, with the four segments on the map

### Requirement: The review names who the course crosses
A course grant's review SHALL name each land manager and steward whose grant or dataset covers a segment of the course, with the segments it covers and its organization's contact, so the operator can check with them.

#### Scenario: Crossing two organizations
- **WHEN** a course runs over Draper City land and two trails Draper Trail Alliance stewards
- **THEN** the review lists Draper City with every segment and Draper Trail Alliance with those two, each with its contact

### Requirement: Operators decide course grants
An operator SHALL be able to approve or reject a waiting course grant and revoke an approved one, each recorded with who did it and when. A decision SHALL be refused when the request was indexed again since the page loaded, or when the grant window has ended.

#### Scenario: Approving
- **WHEN** an operator approves Corner Canyon Classic's grant
- **THEN** it reads Approved in the Race card, and the audit trail names the operator

#### Scenario: Changed meanwhile
- **WHEN** the organizer moves the window while the operator's page is open, and the operator approves
- **THEN** the approval is refused and the page says the request changed

#### Scenario: Revoking
- **WHEN** an operator revokes an approved grant during the race
- **THEN** the organizer's closures stop applying, and the race's efforts are no longer marked as race efforts
