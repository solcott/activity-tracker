# Spec Delta

## MODIFIED Requirements

### Requirement: The boards row
On an `active` segment that isn't a lift, a `snowmobile` segment or a `sled` segment, the page SHALL show the Leaderboard card and the Mayor card side by side in one row, wrapping to one under the other when the page is too narrow for both. When only one of them has anything to show, it SHALL fill the row. On any other segment the row SHALL be absent.

#### Scenario: Both cards
- **WHEN** a viewer opens an active run whose leaderboard and Mayors board have both loaded
- **THEN** the Leaderboard and Mayor cards show side by side

#### Scenario: Mayor failed to load
- **WHEN** the Mayors board fails to load on an active segment and the leaderboard loads
- **THEN** the Leaderboard card shows alone across the row

#### Scenario: Lift
- **WHEN** a viewer opens a ski lift segment
- **THEN** the page shows no boards row

#### Scenario: Snowmobile corridor
- **WHEN** a viewer opens an active `snowmobile` segment
- **THEN** the page shows no boards row

#### Scenario: Sled run
- **WHEN** a viewer opens an active `sled` segment
- **THEN** the page shows no boards row

## ADDED Requirements

### Requirement: A snowmobile segment says its rides aren't ranked
On a `snowmobile` segment, the viewer's efforts part SHALL list the signed-in athlete's own rides as on any segment, with no rank or fastest mark, and SHALL end with the line "Snowmobile rides aren't ranked." The native Segment page SHALL show the same.

#### Scenario: Own rides
- **WHEN** an athlete with two rides on Corridor 7 opens that `snowmobile` segment
- **THEN** its efforts part lists both rides by date and time, then "Snowmobile rides aren't ranked."

#### Scenario: No rides yet
- **WHEN** a viewer with no rides on it opens a `snowmobile` segment
- **THEN** its efforts part shows only "Snowmobile rides aren't ranked."

### Requirement: A sled run offers no efforts part
On a `sled` segment the page SHALL leave out the viewer's efforts part and Set a time goal, since no activity type matches it.

#### Scenario: Sled run page
- **WHEN** the athlete opens an active `sled` segment
- **THEN** the sheet shows the sign, then its other parts, with no efforts part and no Set a time goal
