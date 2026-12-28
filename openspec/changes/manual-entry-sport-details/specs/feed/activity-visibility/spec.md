## MODIFIED Requirements

### Requirement: Entering an activity by hand is native on iOS
On iOS manual entry SHALL be drawn with the system's own grouped form: the units, date, start, duration and other figures (`record/manual-entry`), the type with the places, routes and sets it brings, photos, title, description, gear and who sees the activity and each category. Save SHALL be in the bar and enabled only once a duration above zero is entered, every figure is within its limits and nothing is saving; a failed save SHALL show at the top.

#### Scenario: No duration
- **WHEN** alice has typed no duration
- **THEN** Save is disabled, and choosing 45 minutes enables it

#### Scenario: Imperial units
- **WHEN** alice switches the form to imperial
- **THEN** distance reads in miles, elevation gain in feet and temperature in °F

#### Scenario: A climb's strips
- **WHEN** alice picks Climb on iPhone and opens Crag
- **THEN** her crags, None and the search are the system's own rows under the type, and a route opens its tick sheet as a native sheet

#### Scenario: Strips at an accessibility text size
- **WHEN** alice opens Venue at an accessibility text size
- **THEN** every venue and its sessions are readable in full, and nothing overlaps
