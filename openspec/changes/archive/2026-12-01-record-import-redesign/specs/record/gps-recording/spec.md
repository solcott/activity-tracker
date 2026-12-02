# Spec Delta

## MODIFIED Requirements

### Requirement: The recording screen is native on iOS
On iOS the recording screen SHALL be drawn natively: the map with the route and position, the elapsed time with the distance, the sport's rate and the climb in the athlete's
units on the sheet over it, the GPS status, the activity type (outdoor types only, fixed once recording starts), any
failed finish, a recording offered back after the app stopped, and a change not saved on the device. The title, the description, the gear and who sees it SHALL be on the native Save step, not the recording screen.

#### Scenario: Offered back
- **WHEN** the app stopped during alice's ride and she opens Record again
- **THEN** the screen says the recording stopped when the app closed, with the ride's time and distance so far

#### Scenario: Details after Finish
- **WHEN** alice taps Finish and then Save ride on iOS
- **THEN** the native Save step shows the title, description, gear, who sees it and photos

### Requirement: The native recording screen's controls follow the recording
The native recording screen SHALL offer Start while idle, Pause and Finish while recording, and Resume and Finish while paused.
Finish SHALL ask in the sheet: Save ride, Keep going or Discard. Discard SHALL ask before throwing the recording away. While finishing, the controls SHALL be held and progress shown.

#### Scenario: Pausing a ride
- **WHEN** alice taps Pause during a ride
- **THEN** the elapsed time stops, and Resume and Finish replace Pause and Finish

#### Scenario: Discarding
- **WHEN** alice taps Finish and then Discard
- **THEN** she is asked first, and the recording is thrown away only when she confirms

### Requirement: A recording is saved with its description
The recording's Save step SHALL offer the details form's description field under the title, on every platform. Saving SHALL save what is typed there, trimmed, as the activity's description; a blank one SHALL save none.

#### Scenario: Described ride
- **WHEN** alice types "Dusty climbs, then a tailwind home." on the Save step and saves her ride
- **THEN** the saved ride's description is "Dusty climbs, then a tailwind home."

#### Scenario: Nothing written
- **WHEN** alice saves a ride with only spaces in the description
- **THEN** the saved ride has no description
