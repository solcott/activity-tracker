# Spec Delta

## ADDED Requirements

### Requirement: A recording keeps its heart rate readings
While recording, each reading from a connected heart rate sensor SHALL be saved with the recording as it happens, as positions are, along with the sensor that gave it. Readings while paused SHALL NOT be kept. Readings marked as having no skin contact, or outside 25 to 250 beats per minute, SHALL be dropped. A recording offered back after the app stopped SHALL keep the readings saved up to the stop.

#### Scenario: App stops mid-ride
- **WHEN** the app stops 30 minutes into alice's ride with her strap connected, and she resumes it
- **THEN** the ride keeps its first 30 minutes of heart rate

#### Scenario: Paused at a café
- **WHEN** alice pauses for 20 minutes with her strap still on
- **THEN** none of those 20 minutes' readings is kept

### Requirement: A recording is saved with its heart rate
A recording with heart rate readings SHALL be saved with them as an imported file's heart rate is: a heart rate stream on the recording's time line, its average and maximum, the average and maximum of each lap, and a snapshot of the athlete's heart rate zones for its sport. A second with a position but no reading SHALL have no heart rate, and a second with a reading but no position SHALL keep the reading. A recording without readings SHALL be saved as before.

#### Scenario: Ride with a strap
- **WHEN** alice saves a ride recorded with her strap, averaging 138 with a maximum of 171
- **THEN** the ride's page shows its heart rate chart, an average of 138, a maximum of 171, and its time in zones

#### Scenario: No strap
- **WHEN** alice saves a ride recorded without a sensor
- **THEN** the ride has no heart rate

### Requirement: A recording's heart rate has its own visibility
When a recording has heart rate readings, the Save step's Who sees it SHALL offer Heart rate, starting at the athlete's default for it, and the heart rate SHALL be stored at that visibility. Without readings it SHALL NOT be offered.

#### Scenario: Heart rate for followers only
- **GIVEN** alice's default for heart rate is Followers
- **WHEN** she saves a Public ride recorded with her strap
- **THEN** Who sees it offers Heart rate set to Followers, and viewers who don't follow her see the ride without heart rate

#### Scenario: Nothing to offer
- **WHEN** alice reaches the Save step of a ride recorded without a sensor
- **THEN** Who sees it doesn't offer Heart rate

### Requirement: A recovered recording keeps its sport
A recording SHALL be kept on the device with the sport it was started as, or last changed to while recording, so a recording offered back after the app was killed comes back as that sport. A recording kept before sports were kept SHALL come back as Record's usual choice.

#### Scenario: A ride recovered after a crash
- **WHEN** the athlete starts a Ride and the app is killed mid-ride
- **THEN** reopening Record offers the recording back as a Ride, and it's saved as a Ride

#### Scenario: Changed mid-recording
- **WHEN** the athlete starts a Run, changes it to a Ride while recording, and the app is killed
- **THEN** the recording is offered back as a Ride
