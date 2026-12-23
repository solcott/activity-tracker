# record/sensors Specification

## Purpose


Bluetooth sensors on the phone that records: pairing and forgetting them from Record or Settings, remembering them on the device, when they connect, the live heart rate Record shows, and what happens when a sensor drops out. Heart rate is the only kind built so far; the sensor layer is organised by kind so that others can join it.

## Requirements

### Requirement: A heart rate sensor is paired from Record or Settings
On Android and iOS the athlete SHALL be able to pair a Bluetooth heart rate sensor (one offering the standard Heart Rate Service) from the Sensors sheet, which the status pill on Record opens, and from the Sensors page in Settings. Both SHALL show the same content: for each sensor kind, the paired sensor with its state and Forget, and a way to look for sensors of that kind nearby. Desktop and web SHALL have no Sensors page.

#### Scenario: Pairing at the trailhead
- **WHEN** alice taps the status pill on Record, looks for heart rate sensors, and taps "Polar H10 A1B2C3" in the list
- **THEN** the strap is paired, the sheet shows it as connected with its rate, and the pill shows a heart and the rate

#### Scenario: Pairing from Settings
- **WHEN** alice opens Settings, then Sensors, and pairs her strap there
- **THEN** Record shows it as her paired heart rate sensor

#### Scenario: Desktop
- **WHEN** alice opens Settings on desktop or web
- **THEN** there is no Sensors page

### Requirement: A scan pairs one sensor per kind
A scan SHALL list the sensors it finds, nearest first, and stop after 30 seconds with a way to look again. Tapping a found sensor SHALL pair it. Pairing a sensor of a kind that already has one SHALL replace it.

#### Scenario: A second strap
- **GIVEN** alice has a Polar H10 paired
- **WHEN** she pairs a Garmin HRM-Pro
- **THEN** the HRM-Pro is her heart rate sensor and the Polar H10 is no longer paired

#### Scenario: Nothing found
- **WHEN** alice looks for sensors and none answers within 30 seconds
- **THEN** the scan stops and offers to look again

### Requirement: Paired sensors are remembered on the device
A paired sensor SHALL be remembered on that phone until it is forgotten, for every account signed in there, and SHALL NOT be synced to the account or stored anywhere off the phone. Signing out SHALL NOT forget it. Forget, on the Sensors sheet or page, SHALL forget it and disconnect it.

#### Scenario: Next ride
- **GIVEN** alice paired her strap last week
- **WHEN** she opens Record with the strap on
- **THEN** it connects without pairing again

#### Scenario: New phone
- **WHEN** alice signs in on a new phone
- **THEN** no sensor is paired there until she pairs one

#### Scenario: Forget
- **WHEN** alice taps Forget beside her strap
- **THEN** it disconnects, the pill shows an outlined heart, and it isn't connected on later recordings

### Requirement: Sensors connect only for recording
A paired sensor SHALL connect while Record is open or a recording is in progress or paused, and at no other time. The app SHALL NOT scan or connect to sensors in the background otherwise.

#### Scenario: Ready
- **WHEN** alice opens Record wearing her paired strap, before Start
- **THEN** the pill shows her heart rate

#### Scenario: After saving
- **WHEN** alice saves her ride and leaves Record
- **THEN** the strap is disconnected

### Requirement: Bluetooth access is asked for when pairing
The app SHALL ask for Bluetooth access the first time the athlete looks for a sensor, not before, and Android SHALL NOT use the scan to locate the athlete. Where Bluetooth is off or access was refused, the Sensors sheet and page SHALL say so with a way to the system's settings. A recording SHALL NOT depend on Bluetooth: without it, it records as it does without a sensor.

#### Scenario: First pairing on iOS
- **WHEN** alice taps to look for sensors for the first time
- **THEN** iOS asks whether the app may use Bluetooth

#### Scenario: Refused
- **WHEN** alice refused Bluetooth access and opens Sensors
- **THEN** the sheet says Bluetooth access is needed to pair a sensor and offers the system settings, and Start still works

### Requirement: The status pill shows the heart rate sensor
The status pill on Record SHALL show, after the GPS status, a heart in one of four states: an outlined heart with no sensor paired, an outlined heart with a connecting mark while connecting, a filled heart and the current rate in beats per minute while connected, and a slashed heart with no rate when the sensor is lost. A reading more than 5 seconds old SHALL count as none. The heart SHALL be drawn in ink in every state and never in the error colour.

#### Scenario: Connected
- **WHEN** alice's strap reads 142 during a ride
- **THEN** the pill shows the GPS status, a filled heart and 142, at every height of the sheet

#### Scenario: Strap lost
- **WHEN** alice's strap stops answering
- **THEN** the pill shows a slashed heart with no rate, in ink

### Requirement: The status pill opens Sensors
The status pill SHALL be one control that opens the Sensors sheet over Record. Its accessible name SHALL say the GPS status, the heart rate or the sensor's state, and that it opens Sensors.

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the pill with a good fix and a rate of 142
- **THEN** it reads that GPS is good, heart rate is 142, and that it opens Sensors

### Requirement: Heart rate zones show with the sheet up
While a heart rate sensor is paired, the sheet pulled up SHALL show a Heart rate zones card under the tiles: the current zone's label and name with the time spent in it, over a strip of the time in each zone so far, drawn in the training-zone palette. Zones SHALL come from the athlete's heart rate zones for the sport, as last read on the device, taken at Start. Without zones, the card SHALL say so and link to Training zones. Before any reading, it SHALL say there's no heart rate yet.

#### Scenario: Tempo
- **WHEN** alice has spent 12 minutes 40 seconds of her run in zone 3 (Tempo) and is in it now
- **THEN** the card reads "Z3 Tempo · 12:40" over a strip whose zone 3 share is the largest

#### Scenario: No zones set
- **WHEN** alice has a strap connected but no heart rate zones
- **THEN** the card says to set heart rate zones and links to Training zones

### Requirement: A lost sensor is retried while recording continues
When a connected sensor stops answering, the pill SHALL show it lost, and the sheet SHALL say once in words that the heart rate sensor was lost and recording continues. The app SHALL keep trying to reconnect, without asking, until the sensor answers or the recording ends and Record is closed. On reconnect the rate SHALL return with nothing said. Recording SHALL continue throughout, and the time without readings SHALL have no heart rate, with nothing filled in.

#### Scenario: Strap slips off
- **WHEN** alice's strap stops answering for 3 minutes in the middle of a ride and then answers again
- **THEN** the pill shows the slashed heart for those minutes, the sheet says once that the sensor was lost, the rate returns afterwards, and her saved ride has no heart rate for those 3 minutes

### Requirement: Sensors keep reading in the background
While a recording is in progress, a connected sensor SHALL keep being read with the screen off, the phone locked or another app in front, as positions are. On iOS, when the system relaunches the app for the sensor after stopping it, the app SHALL take the connection back without resuming the recording, which SHALL be offered back as any stopped recording is.

#### Scenario: Phone in a pocket
- **WHEN** alice locks her phone for a 45-minute run with her strap connected
- **THEN** the run has heart rate for the whole 45 minutes

#### Scenario: iOS stops the app
- **WHEN** iOS stops the app mid-ride and relaunches it in the background for the strap
- **THEN** the recording isn't resumed, and alice is offered it back when she opens Record
