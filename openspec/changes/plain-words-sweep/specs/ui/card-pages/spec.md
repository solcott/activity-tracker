## MODIFIED Requirements

### Requirement: Explanations fold under More
A setting's or consent's explanation SHALL be one sentence of its own under its title, with More opening the full text in place. A card holding several settings whose explanations have more SHALL show one More at its foot, which opens each setting's full text in place under its own line; More SHALL NOT repeat under each setting. The consequences of a destructive action (what leaving deletes and keeps) SHALL NOT be folded.

#### Scenario: Matching's explanation
- **WHEN** an athlete reads Find segments on my activities
- **THEN** one line says what it shares, and More opens the rest under it

#### Scenario: Two settings in one card
- **WHEN** an athlete whose Segments card shows Find segments on my activities and Show me on age, weight and gender leaderboards reads it
- **THEN** each switch has its one line, the card shows one More at its foot, and tapping it opens both switches' full text, each under its own line, and turns into Less

#### Scenario: One setting per card
- **WHEN** an athlete reads the Account page's Password and security and Your data cards
- **THEN** each card shows its own More under its one line

#### Scenario: Leaving
- **WHEN** an athlete opens Leave Activity Tracker
- **THEN** what will be deleted and what stays are listed in full, with nothing behind More

### Requirement: A row's own action is an outlined pill
An action on the person or thing a row shows (Unblock, Remove, Add, Invite, Revoke, Stop ignoring, Forget) SHALL be an outlined pill at the row's trailing edge. A text button SHALL be used for a row's action only in dense status rows, such as an upload's Cancel and Send again.

#### Scenario: Sensors
- **WHEN** an athlete opens Sensors with a paired heart rate strap
- **THEN** its Forget is an outlined pill, as Stop ignoring is on Ignored devices

#### Scenario: Uploads
- **WHEN** an upload is waiting in the queue
- **THEN** its Cancel is a text button in the row's status line

### Requirement: The sign heads the sheet
The sheet's head SHALL be the place's sign: a solid panel, edge to edge, holding a muted kicker line, the place's mark when it has one, its name, its status as a status badge when it has one to tell (a segment or dive site that is active has none), and up to four Stat Blocks of its figures. Beneath the sign the sheet SHALL turn to the page's own surface. The sign SHALL stay at the sheet's head at every height.

#### Scenario: Ridge Trail's sign
- **WHEN** a viewer opens Ridge Trail, an active Intermediate ride segment
- **THEN** the sheet is headed by a sign reading "Ride · Intermediate" over "Ridge Trail", with no status badge, and its Distance, Climb and Grade figures

#### Scenario: A proposed segment's sign
- **WHEN** a viewer opens a proposed segment
- **THEN** its sign shows a Proposed status badge

#### Scenario: Sheet raised
- **WHEN** the viewer drags the sheet up over the whole map
- **THEN** the sign stays at the sheet's head and the parts under it scroll beneath it

