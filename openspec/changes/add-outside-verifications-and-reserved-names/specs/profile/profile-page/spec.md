## ADDED Requirements

### Requirement: The header shows outside verification and withheld names
The profile header SHALL show a counted outside verification as the "Verified by" chip in its badge row, and, to the athlete alone, a paused one (`identity/outside-verifications`). When the athlete's name is withheld, the header SHALL show the handle as the name with the Name reserved chip (`identity/reserved-names`).

#### Scenario: Verified athlete
- **WHEN** a viewer opens Maya's profile, verified by Bluesky
- **THEN** the header shows "✓ Verified by Bluesky" in its badge row

#### Scenario: Withheld athlete name
- **WHEN** a viewer opens the profile of an athlete named "Specialized" who owns no reservation
- **THEN** the header shows their handle as the name with the Name reserved chip

### Requirement: Edit profile warns about a reserved name
Edit profile SHALL check the name against reservations shortly after typing stops, and while it is reserved for someone else SHALL show under the name field, in the warning tone, that the name is reserved and that unless the account belongs to that organization it will show as its handle. Save SHALL stay enabled.

#### Scenario: Renaming to a reserved name
- **WHEN** an athlete changes their name to "Specialized"
- **THEN** the field shows the warning with their handle, and Save stays enabled
