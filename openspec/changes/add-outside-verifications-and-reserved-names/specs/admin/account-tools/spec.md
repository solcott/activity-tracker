## ADDED Requirements

### Requirement: Trusted outside verifiers page
The admin site SHALL list trusted outside verifiers in the operator's order with each one's DID, handle, shown name, how many counted verifications it has here, and who added it and when, and SHALL let an operator add one by handle or DID with its shown name, rename, reorder or remove it. Each change SHALL be an audited operator action.

#### Scenario: Adding
- **WHEN** an operator adds Bluesky's verifier account with the shown name "Bluesky"
- **THEN** the list shows it with the operator and time, and its earlier verifications are reindexed

### Requirement: Reserved names page
The admin site SHALL list name reservations with their variants, owners and notes, and for each the accounts and clubs whose names it currently withholds, and accounts with a counted outside verification under that name that aren't owners, as suggested owners an operator can add. An operator SHALL be able to add, edit and remove reservations, variants and owners as audited operator actions.

#### Scenario: Suggested owner
- **WHEN** @specialized-europe.com, verified by Bluesky as "Specialized", isn't an owner
- **THEN** the reservation lists it as a suggested owner with Add as owner

#### Scenario: Withheld accounts
- **WHEN** an operator opens the "Specialized" reservation
- **THEN** it lists @spesh-riders.bsky.social as withheld

### Requirement: Account page shows verifications and reservations
An account's admin page SHALL show its counted and paused outside verifications, and whether its name or handle is withheld and by which reservation.

#### Scenario: Paused
- **WHEN** an operator opens Maya's account after her name change
- **THEN** it shows Bluesky's verification as paused, with the name it was given for
