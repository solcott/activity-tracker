## ADDED Requirements

### Requirement: Create club and Edit club warn about a reserved name
Create club and Edit club SHALL check the name against reservations shortly after typing stops, and while it is reserved for someone else SHALL show under the name field, in the warning tone, that the name is reserved and that unless the club belongs to that organization it will show as its handle. Create and Save SHALL stay enabled. A failed check SHALL show nothing.

#### Scenario: Typing a reserved name
- **WHEN** an athlete types "Specialized" as a new club's name
- **THEN** the field says "Specialized" is a reserved name and the club will show as its handle unless it belongs to Specialized, and Create club stays enabled

#### Scenario: Check fails
- **WHEN** the name check can't reach the AppView
- **THEN** no warning shows and the form works as before

### Requirement: The club page shows outside verification and withheld names
The club page's header SHALL show a counted outside verification as the "Verified by" chip, and its handle with the Name reserved chip when its name is withheld.

#### Scenario: Withheld club
- **WHEN** a viewer opens a club whose name "Specialized" is withheld
- **THEN** the header shows its handle and the Name reserved chip
