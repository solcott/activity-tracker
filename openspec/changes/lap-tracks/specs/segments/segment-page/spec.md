# Spec Delta

## MODIFIED Requirements

### Requirement: The boards row
On an `active` segment that isn't a lift, a `snowmobile` or `sled` segment or an unranked track (`segments/lap-tracks`), the page SHALL show the Leaderboard and Mayor cards side by side in one row, one under the other when the page is too narrow. When only one has anything to show, it SHALL fill the row. On any other segment the row SHALL be absent. On a ranked track the Leaderboard card SHALL read "Best laps", its leader's lap to the tenth.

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

#### Scenario: Short running track
- **WHEN** a viewer opens an active 400 m running track
- **THEN** the page shows no boards row

#### Scenario: Ranked cycle circuit
- **WHEN** a viewer opens an active 2.1 km cycle circuit led by a 2:58.1 lap
- **THEN** the boards row shows "Best laps" with the leader and 2:58.1, beside the Mayor card

### Requirement: Set a time goal from the Segment page
On a segment that isn't a lift or a track, the viewer's efforts part SHALL end with Set a time goal for the signed-in athlete, opening the new goal form as a segment time mark for this segment. While the athlete has a current segment time mark for this segment, it SHALL instead show that goal and its current value ("Your goal: under 4:00 · Best 4:05"), opening the goal's page. No other viewer SHALL see the athlete's goal there.

#### Scenario: Setting a goal from the segment
- **WHEN** the athlete taps Set a time goal on Ridge Trail
- **THEN** the new goal form opens as a segment time mark for Ridge Trail with "Your best" under the target

#### Scenario: A goal already set
- **WHEN** the athlete with "Ridge Trail under 4:00" at a best of 4:05 opens Ridge Trail
- **THEN** its efforts part ends with "Your goal: under 4:00 · Best 4:05", opening the goal

#### Scenario: A lift
- **WHEN** the athlete opens a ski lift segment
- **THEN** the page offers no Set a time goal

#### Scenario: A track
- **WHEN** the athlete opens a cycle circuit
- **THEN** the page offers no Set a time goal
