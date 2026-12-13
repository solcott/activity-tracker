## ADDED Requirements

### Requirement: The application review shows outside verification
The stewardship and land-manager application review SHALL show the organization's counted outside verifications as evidence beside its domain, and SHALL offer "Reserve this name", filled with the organization's name and domain.

#### Scenario: Evidence
- **WHEN** an operator reviews @slco.gov's application and Bluesky verified it
- **THEN** the review shows "Verified by Bluesky" with its date beside the domain

#### Scenario: Reserving from the review
- **WHEN** the operator chooses Reserve this name
- **THEN** the reservation form opens with "Salt Lake County" and slco.gov filled in
