# record/gps-recording Specification

## Purpose

Recording a GPS activity on a phone: it keeps recording with the screen off or the app in the background, survives the app being killed, leaves pauses out of its totals, and is never lost on the way to becoming a published activity.

## Requirements

### Requirement: Recording continues in the background
While a recording is in progress on Android or iOS, the app SHALL keep receiving positions at the same rate with the screen off, the phone locked, or another app in front, until the athlete pauses, finishes or discards it. The app SHALL ask only for location access while in use, never for access all the time.

#### Scenario: Phone locked in a pocket
- **WHEN** an athlete starts a 45-minute run, locks the phone and puts it away
- **THEN** the recording has positions every second or so for the whole 45 minutes

#### Scenario: Switching apps
- **WHEN** the athlete opens a music app for 10 minutes during a ride
- **THEN** the recording has no gap for those 10 minutes

#### Scenario: Permission asked
- **WHEN** an athlete records for the first time
- **THEN** the app asks for location access while using the app, not all the time

### Requirement: The system shows that a recording is in progress
While a recording is in progress or paused, Android SHALL show an ongoing notification with the recording's elapsed time and distance, which opens the recording screen when tapped and offers Pause or Resume. iOS SHALL show its background location indicator. Recording SHALL NOT depend on the notification being allowed.

#### Scenario: Pausing from the notification
- **WHEN** the athlete taps Pause on the notification during a ride
- **THEN** the recording pauses, and the notification then offers Resume

#### Scenario: Notifications not allowed
- **WHEN** the athlete declined notification permission on Android 13 and starts a run
- **THEN** the run still records in the background

#### Scenario: Finishing needs the app
- **WHEN** the athlete looks at the notification
- **THEN** it offers no Finish or Discard, which are made on the recording screen

### Requirement: Pauses are left out of the totals
A recording's distance, moving time, elevation gain and top speed SHALL count only what was recorded while it wasn't paused. After a resume, they SHALL be measured from the first position after it. Its elapsed time SHALL leave out the time paused.

#### Scenario: Walking to a cafe while paused
- **WHEN** an athlete pauses, walks 400 m in 10 minutes, and resumes
- **THEN** the recording's distance and moving time grow by nothing for that walk

#### Scenario: Top speed across a pause
- **WHEN** an athlete pauses, is driven 2 km in 3 minutes, and resumes
- **THEN** the recording's top speed is unchanged by the drive

### Requirement: Elevation gain counts each climb once
A recording's elevation gain SHALL be the sum of its climbs between accepted positions, counted once each whatever the athlete taps meanwhile, and SHALL ignore changes of 3 m or less.

#### Scenario: Pausing during a climb
- **WHEN** the athlete taps Pause just as a position 5 m higher than the last arrives
- **THEN** the recording's gain grows by 5 m, not 0 m or 10 m

### Requirement: Recordings are saved as they happen
Every position a recording accepts, and every start, pause and resume, SHALL be saved on the device as it happens, for the account that started the recording. A recording SHALL be removed from the device only once it is queued for publishing or the athlete discards it.

#### Scenario: Battery dies
- **WHEN** the phone switches off 50 minutes into a run
- **THEN** the run's first 50 minutes are still on the device when it starts again

#### Scenario: Discarded
- **WHEN** the athlete discards a recording
- **THEN** nothing of it is left on the device

### Requirement: An unfinished recording is offered back
When the app starts and finds an unfinished recording of the signed-in account that it isn't recording, it SHALL offer the athlete to resume it, finish and save it, or discard it, before a new recording can start. Another account's unfinished recording SHALL NOT be shown.

#### Scenario: App killed mid-ride
- **WHEN** the system kills the app 30 minutes into a ride and the athlete opens it again
- **THEN** the app offers to resume, save or discard the 30-minute ride

#### Scenario: Another account
- **WHEN** a different account signs in on the phone that holds an unfinished recording
- **THEN** that account is offered nothing, and the recording waits for its own account

### Requirement: A recovered recording resumes as from a pause
Resuming a recovered recording SHALL count the time between its last saved position and the resume as paused, and SHALL measure from the first position after it, as any resume does. Its map line SHALL break there as `feed/map-breaks` decides for any gap.

#### Scenario: Resumed after a crash
- **WHEN** a ride's last saved position was 8 minutes before the athlete resumes it, 3 km on
- **THEN** its elapsed and moving time leave out the 8 minutes, its distance leaves out the 3 km, and its map breaks between the two positions

### Requirement: Signing out keeps the recording for its account
Signing out during a recording SHALL stop recording and keep the recording on the device as unfinished, to be offered back when the same account signs in again. A session that ends because it expired SHALL NOT stop the recording: it keeps recording, and signing in again to the same account returns to it as it is. When a different account signs in while another account's recording is running, that recording SHALL stop and be kept for its own account, as if its account had signed out.

#### Scenario: Sign out and back in
- **WHEN** an athlete signs out 20 minutes into a run and signs in to the same account later
- **THEN** the app offers to resume, save or discard the 20-minute run

#### Scenario: Session expires during a run
- **WHEN** an athlete's session expires 20 minutes into a run, and they sign in to the same account 5 minutes later
- **THEN** the run kept recording throughout, and the record screen shows it still running with all 25 minutes

#### Scenario: Another account signs in after an expiry
- **WHEN** alice's session expires during a run, and bob signs in on the same device
- **THEN** alice's run stops and is kept for her, bob's record screen shows no recording, and alice is offered her run when she signs in again

### Requirement: Finishing never loses the recording
Finishing a recording SHALL keep it on the device until its activity is queued for publishing. If publishing is refused, the athlete SHALL see why and be able to try again, change what was refused, or discard the recording.

#### Scenario: Private recording on a session without Spaces
- **WHEN** an athlete finishes a run set to Followers, and publishing is refused because the session can't write to spaces
- **THEN** the run is still on the recording screen with the reason, and choosing Public and finishing again publishes it

#### Scenario: Offline finish
- **WHEN** an athlete finishes a ride with no connection
- **THEN** the ride is queued, removed from the recording journal, and sent when the phone is back online

### Requirement: The recording screen is native on iOS
On iOS the recording screen SHALL be drawn natively: the map with the route and position, the elapsed time with the distance, the sport's rate and the climb in the athlete's
units on the sheet over it, the GPS status, the activity type (outdoor types only, fixed once recording starts), any
failed finish, a recording offered back after the app stopped, and a change not saved on the device.

#### Scenario: Offered back
- **WHEN** the app stopped during alice's ride and she opens Record again
- **THEN** the screen says the recording stopped when the app closed, with the ride's time and distance so far

### Requirement: Recording details are on the iOS Save step
On iOS the title, the description, the gear and who sees it SHALL be on the native Save step, not the recording screen.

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

### Requirement: The recording screen asks for location access
Without location access, Start SHALL be available and SHALL ask for access while in use, and recording SHALL start once it is given and
there is a fix. The sheet SHALL say that recording needs the location. Once access was refused and the system won't ask again, the screen
SHALL say that location is off and offer Open Settings in place of Start, and SHALL read the access again when the athlete returns.

#### Scenario: First recording
- **WHEN** alice taps Start for the first time
- **THEN** the phone asks for location access while using the app, and recording starts at the first fix once she allows it

#### Scenario: Access refused
- **WHEN** alice has refused location access and opens Record
- **THEN** the screen says location is off for the app and offers Open Settings

#### Scenario: Refused on Android
- **WHEN** alice opens Record on an Android phone that no longer asks, and taps Start
- **THEN** the screen says location is off for the app and offers Open Settings, since Android tells only once it is asked

#### Scenario: Refused once
- **WHEN** alice refuses the first prompt on Android, which may ask again
- **THEN** Start stays available and asks again

#### Scenario: Allowed in Settings
- **WHEN** alice opens Settings from Record, allows location and comes back
- **THEN** the screen looks for a fix and offers Start

### Requirement: A recording is saved with its description
The recording's Save step SHALL offer the details form's description field under the title, on every platform. Saving SHALL save what is typed there, trimmed, as the activity's description; a blank one SHALL save none.

#### Scenario: Described ride
- **WHEN** alice types "Dusty climbs, then a tailwind home." on the Save step and saves her ride
- **THEN** the saved ride's description is "Dusty climbs, then a tailwind home."

#### Scenario: Nothing written
- **WHEN** alice saves a ride with only spaces in the description
- **THEN** the saved ride has no description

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
