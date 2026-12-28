# Spec Delta

## MODIFIED Requirements

### Requirement: Entering an activity by hand is native on iOS
On iOS manual entry SHALL be drawn with the system's own grouped form: the type, the title, the description, the units, the date, start and duration, the other figures (`record/manual-entry`) with the units in their labels, the gear and who sees the activity and each category. Save SHALL be in the bar and enabled only once a duration above zero is entered, every figure is within its limits and nothing is saving; a failed save SHALL show at the top.

#### Scenario: No duration
- **WHEN** alice has typed no duration
- **THEN** Save is disabled, and choosing 45 minutes enables it

#### Scenario: Imperial units
- **WHEN** alice switches the form to imperial
- **THEN** distance reads in miles, elevation gain in feet and temperature in °F

### Requirement: Edit activity groups what it changes in three cards
Edit activity SHALL show three headed cards on every platform, each strip or row summarising its value on one line and folded until opened: About it (Sport, Title and description, Photos, Gear, Dive site for a dive, and When and Figures for a manual entry), Who sees it (the activity, then each detail category it offers), and The recording (Trim, Combine and People where offered, and Leave out of segment leaderboards where offered). A card with nothing offered SHALL be left out.

#### Scenario: A ride with heart rate and power
- **WHEN** alice opens Edit on her Followers ride with a route, heart rate and power, three photos and a bike
- **THEN** About it shows Sport "Ride", Title and description, Photos "3 of 10" and Gear with the bike's name, and Who sees it shows the activity as Followers above rows for Start time, Map, Heart rate, Power and the other categories it has data in

#### Scenario: A dive
- **WHEN** alice opens Edit on a dive
- **THEN** About it also shows Dive site, and The recording offers no Trim

#### Scenario: Nothing to open in The recording
- **WHEN** alice's manual entry can't be trimmed, combined or ranked on leaderboards, and invites can't be sent from this session
- **THEN** Edit shows no The recording card

#### Scenario: A manual entry
- **WHEN** alice opens Edit on a 10.2 km run she entered by hand
- **THEN** About it shows When and Figures after Sport, each folded with its value on one line

#### Scenario: A recording
- **WHEN** alice opens Edit on a run her watch recorded
- **THEN** About it shows neither When nor Figures
