# record/record-screen-layout Specification

## Purpose

How the phone's recording screen lays out the live map, the figures and the controls, and how a recording moves from Ready through Finish to the Save step, on Android and iOS.

## Requirements

### Requirement: The map fills the recording screen
The recording screen SHALL show a map filling the screen with the athlete's position and, once recording, their route so far, the start marked. The map SHALL follow the position until the athlete moves it, and a Recenter control SHALL follow it again. Back, the sport and the status SHALL float over the map's top edge.

#### Scenario: Riding off the screen
- **WHEN** alice pans the map away during a ride
- **THEN** the map stops following her until she taps Recenter, and then follows her position again

#### Scenario: Route so far
- **WHEN** alice has ridden 5 km
- **THEN** the map shows her 5 km route from a start marker to her position

### Requirement: Figures and controls sit on a sheet
The recording screen SHALL hold its time, figures and controls on a sheet over the map with three heights. Down: the time, distance and the main control. Middle: the time over three figures for the sport and the controls. Up: figure tiles, laps and the controls. The athlete SHALL move it by dragging, and the controls SHALL stay at its bottom at every height.

#### Scenario: Middle height on a run
- **WHEN** alice records a run with the sheet at its middle height
- **THEN** it shows the moving time over distance, pace and climb, with Pause and Finish

#### Scenario: Pulled down
- **WHEN** alice drags the sheet down
- **THEN** it shows only the time, distance and Pause, and the map takes the rest of the screen

#### Scenario: Accessibility text size on iPhone
- **WHEN** alice records at an accessibility text size with the sheet at its middle height
- **THEN** the sheet shows the time, distance and pace whole above the controls, and pulled up it shows every figure

### Requirement: GPS status is shown as an icon
The recording screen SHALL show the GPS signal as one of four states, each the platform's own location icon with signal bars after it: Searching (no fix yet), Weak, Good and Lost. Each state SHALL have an accessible name. A change to Weak or Lost SHALL also be said once in words in the sheet. Lost SHALL be the only state drawn in the error colour.

#### Scenario: Losing the fix in a canyon
- **WHEN** alice's phone loses its GPS fix during a ride
- **THEN** the icon shows Lost, the sheet says GPS is lost and that time is still recorded, and recording continues

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the status during a ride with a good fix
- **THEN** it reads that GPS is good

### Requirement: Start waits for a fix
Before recording, the sheet SHALL offer the sport and Start. With location access, Start SHALL be held while GPS is Searching, with a way to start without GPS; without it, Start asks for it (record/gps-recording). A recording started without GPS SHALL record time from Start and its route from the first fix.

#### Scenario: Fix arrives
- **WHEN** alice opens Record and her phone gets a fix 20 seconds later
- **THEN** Start becomes available, and the status shows Good

#### Scenario: Start without GPS
- **WHEN** alice starts without GPS and gets a fix two minutes later
- **THEN** the recording's time counts from Start, and its route begins where the first fix was

### Requirement: The sport is chosen in the sheet
Before recording, the sheet SHALL offer the outdoor sports as chips, the athlete's most recent first, with the full type picker one tap away. While recording, the sport SHALL show as a chip over the map, and it SHALL NOT change once recording starts.

#### Scenario: Recent sport first
- **WHEN** alice last recorded a mountain bike ride and opens Record
- **THEN** Mountain Bike Ride is the first chip and is chosen

### Requirement: Figure tiles per sport
With the sheet up, the screen SHALL show six figure tiles. The athlete SHALL be able to choose which figures they show for each sport, kept on the device, and a sport they haven't set SHALL show its default figures.

#### Scenario: Choosing tiles for runs
- **WHEN** alice swaps the climb tile for cadence while recording a run
- **THEN** her next run shows cadence in that tile, and her rides keep their own tiles

### Requirement: Laps can be marked
While recording, the athlete SHALL be able to mark a lap. The sheet SHALL list the current lap and earlier ones, newest first, with their times. Laps SHALL be kept with the recording, restored with a recovered one, and saved as the activity's laps.

#### Scenario: Three laps
- **WHEN** alice taps Lap twice during a run
- **THEN** the sheet lists laps 3 (current), 2 and 1 with their times, and the saved run has three laps

### Requirement: Photos can be taken while recording
While recording, the athlete SHALL be able to take a photo without stopping. The photo SHALL be kept with the recording, survive the app stopping, and be marked on the map where it was taken. A short notice SHALL confirm it and offer Undo. It SHALL be attached to the activity on the Save step. The photo SHALL NOT carry the location; the map mark is only shown on the device.

#### Scenario: Photo at the summit
- **WHEN** alice takes a photo at a summit and later saves the ride
- **THEN** the Save step shows the photo in Photos, and the saved photo has no location in it

#### Scenario: App stops after a photo
- **WHEN** the app stops after alice took a photo, and she opens Record again
- **THEN** the recording is offered back with the photo still in it

#### Scenario: Too many photos
- **WHEN** alice has taken as many photos as an activity can hold
- **THEN** the camera control says the limit is reached and takes no more

### Requirement: Finish asks once in the sheet
Finish SHALL ask in the sheet, showing the time, distance and climb and any photos taken: Save ride opens the Save step, Keep going returns to recording, and Discard asks again before throwing the recording away.

#### Scenario: Keep going
- **WHEN** alice taps Finish and then Keep going
- **THEN** the recording continues as if Finish wasn't tapped

### Requirement: The Save step is the activity form
Save ride SHALL open the shared activity form for the recording: its map and figures, its photos, and the sport, title and description, gear and who sees it. Saving SHALL save the activity with them. Going back from the Save step SHALL return to the finished recording, not discard it.

#### Scenario: Adding a photo on Save
- **WHEN** alice adds a photo from her library on the Save step and saves
- **THEN** the ride is saved with the photos she took while riding and the one she added

#### Scenario: Back from Save
- **WHEN** alice goes back from the Save step
- **THEN** the Finish question shows again with the recording kept

### Requirement: Heart rate figures in the tiles
The figures a tile can show SHALL include heart rate, average heart rate, maximum heart rate and the current lap's heart rate. A heart rate tile without a current reading SHALL show a dash.

#### Scenario: Choosing a heart rate tile
- **WHEN** alice chooses average heart rate for a run tile
- **THEN** that tile shows her average heart rate so far on her runs

#### Scenario: No reading
- **WHEN** alice's strap is lost during a run with a heart rate tile
- **THEN** the tile shows a dash until it reads again

### Requirement: A connected sensor shows in the default tiles
While a heart rate sensor is connected, a sport showing its default figures SHALL show heart rate in place of maximum speed. A sport whose tiles the athlete chose SHALL keep them.

#### Scenario: First ride with a strap
- **GIVEN** alice never chose tiles for rides
- **WHEN** she records a ride with her strap connected
- **THEN** a tile shows her heart rate where maximum speed was

#### Scenario: Chosen tiles stay
- **GIVEN** alice chose her run tiles without heart rate
- **WHEN** she records a run with her strap connected
- **THEN** her tiles stay as she chose them, and the pill shows her heart rate
