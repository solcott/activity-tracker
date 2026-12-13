## ADDED Requirements

### Requirement: Operators review brands
The admin site SHALL list accounts that declare `brand` and haven't been decided for their current domain, with the handle, whether its domain verifies, its name and about, and any counted outside verification as evidence. An operator SHALL be able to approve (only while the domain verifies), decline, and later revoke an approval, each recorded with who did it, when and the domain decided on.

#### Scenario: Approving
- **WHEN** an operator approves @specialized.com with Reserve this name ticked
- **THEN** the brand is approved for specialized.com, and the audit trail names the operator

#### Scenario: Domain doesn't verify
- **WHEN** a brand's handle is a domain that doesn't resolve back to it
- **THEN** the review lists it with Approve unavailable and says the domain doesn't verify

#### Scenario: Revoking
- **WHEN** an operator revokes @specialized.com's approval
- **THEN** it shows as an ordinary account, its own status reads declined, and its name reservation is left for the operator to change

#### Scenario: New domain returns to the queue
- **WHEN** an approved brand changes its handle to another domain
- **THEN** it is listed for review again under the new domain

### Requirement: Approving a brand reserves its name
Approving a brand SHALL offer "Reserve this name", ticked, which reserves the brand's name owned by its DID and domain (`identity/reserved-names`). An account whose name is reserved for someone else SHALL NOT be approved, and the review SHALL say so.

#### Scenario: Reserving on approval
- **WHEN** an operator approves @specialized.com with Reserve this name ticked
- **THEN** "Specialized" is reserved, owned by its DID and specialized.com

#### Scenario: Name reserved for another
- **WHEN** @spesh-bikes.com, named "Specialized", declares itself a brand and the name is reserved for @specialized.com
- **THEN** Approve is unavailable and the review says the name is reserved for another account
