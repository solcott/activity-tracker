# Spec Delta

## MODIFIED Requirements

### Requirement: Edit activity groups what it changes in three cards
Edit activity SHALL show three headed cards on every platform, each row folded until opened, with its value on one line: About it (Sport, Title and description, Photos, Gear, a dive's Dive site and Dive, When, Figures, and a swim's Pool or Lengths), Who sees it (the activity, then each detail category it offers), and The recording (Trim, Combine and People where offered, and Leave out of segment leaderboards where offered). A card with nothing offered SHALL be left out.

#### Scenario: A ride with heart rate and power
- **WHEN** alice opens Edit on her Followers ride with a route, heart rate and power, three photos and a bike
- **THEN** About it shows Sport "Ride", Title and description, Photos "3 of 10" and Gear with the bike's name, and Who sees it shows the activity as Followers above rows for Start time, Map, Heart rate, Power and the other categories it has data in

#### Scenario: A dive
- **WHEN** alice opens Edit on a dive her dive computer recorded
- **THEN** About it also shows Dive site, then Dive with what can be filled in or corrected (`feed/dive-editor`), and The recording offers no Trim

#### Scenario: Nothing to open in The recording
- **WHEN** alice's manual entry can't be trimmed, combined or ranked on leaderboards, and invites can't be sent from this session
- **THEN** Edit shows no The recording card

#### Scenario: A manual entry
- **WHEN** alice opens Edit on a 10.2 km run she entered by hand
- **THEN** About it shows When and Figures after Sport, each folded with its value on one line

#### Scenario: A recording
- **WHEN** alice opens Edit on a run her watch recorded
- **THEN** About it shows When, reading its day and its start and end times (`feed/time-correction`), and Figures only when some can be filled in or corrected (`feed/figure-corrections`)

#### Scenario: A treadmill run
- **WHEN** alice opens Edit on a treadmill run her watch recorded without calories
- **THEN** About it shows Figures after Sport, folded, reading its distance, time and pace

#### Scenario: Typed dive
- **WHEN** an athlete opens Edit activity on a dive they entered by hand
- **THEN** About it shows Dive site, then Dive with its depth, temperature and tanks on one line

#### Scenario: Typed swim
- **WHEN** an athlete opens Edit activity on a pool swim they entered by hand
- **THEN** About it shows Venue, then Pool with its lengths and pool on one line

#### Scenario: Recorded swim
- **WHEN** an athlete opens Edit activity on a pool swim their watch recorded with its lengths
- **THEN** About it shows Venue, then Lengths with its lengths and pool on one line (`feed/length-editor`)
