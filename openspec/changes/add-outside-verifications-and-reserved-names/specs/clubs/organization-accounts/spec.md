## ADDED Requirements

### Requirement: The organization page shows outside verification and withheld names
An organization's page and badge SHALL show a counted outside verification as the "Verified by" chip after its domain badge (`identity/outside-verifications`), and SHALL show its handle with the Name reserved chip when its name is withheld (`identity/reserved-names`). Its grant, links and kind SHALL be unaffected by either.

#### Scenario: Verified land manager
- **WHEN** a viewer opens @slco.gov, verified by Bluesky
- **THEN** the page leads with "Land manager", "✓ slco.gov · Government" and "✓ Verified by Bluesky"

#### Scenario: Withheld organization
- **WHEN** @spesh.bsky.social, a trail organization named "Specialized", owns no reservation
- **THEN** its page is titled "spesh.bsky.social" with the Name reserved chip, and its updates show under its handle

### Requirement: Organization settings warns about a reserved name
While an account's current name is reserved for someone else, Organization settings SHALL show a notice saying the name is reserved and that, unless the account belongs to that organization, it shows as its handle, with Edit profile as its action.

#### Scenario: Declaring with a reserved name
- **WHEN** @spesh.bsky.social, named "Specialized", opens Organization settings
- **THEN** the notice says "Specialized" is reserved and it will show as @spesh.bsky.social, offering Edit profile
