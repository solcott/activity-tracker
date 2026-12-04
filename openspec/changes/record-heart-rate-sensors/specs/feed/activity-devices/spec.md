# Spec Delta

## MODIFIED Requirements

### Requirement: An imported activity keeps its devices
Importing an activity from a file that names its recording device or paired sensors SHALL store the activity's devices: one entry for the recording device and one for each paired sensor, in the order the file first lists them. An activity recorded in the app with no sensor, entered by hand, or imported from a file naming no device SHALL have no devices.

#### Scenario: FIT ride with sensors
- **WHEN** an athlete imports a FIT ride recorded on a Garmin Edge 840 with a Garmin HRM 200 and a SRAM AXS derailleur paired
- **THEN** the activity's devices list the Edge 840 as the recorder, then the HRM 200 and the derailleur as sensors

#### Scenario: TCX run
- **WHEN** an athlete imports a TCX run whose `Creator` names a Forerunner 965 with a `UnitId`
- **THEN** the activity's devices list the Forerunner 965 as the recorder, with that unit ID as its serial number

#### Scenario: GPX import
- **WHEN** an athlete imports a GPX file
- **THEN** the activity has no devices

#### Scenario: Recorded in the app
- **WHEN** an athlete records a run in the app with no sensor and saves it
- **THEN** the run has no devices

## ADDED Requirements

### Requirement: A recorded activity keeps its sensors
An activity recorded in the app SHALL store one device entry for each Bluetooth sensor connected during it, in the order they first connected: role sensor, its kind, connection Bluetooth Low Energy, and the maker, model, serial number, software version and battery percent the sensor reports. It SHALL have no recorder entry.

#### Scenario: Recorded with a strap
- **WHEN** an athlete records a ride in the app with a Polar H10 connected that reports serial A1B2C3D4 and battery 80%, and saves it
- **THEN** the ride's devices hold one entry: the H10 as a heart rate sensor over Bluetooth Low Energy, with serial A1B2C3D4 and battery 80%, and no recorder
