# feed/activity-export Specification

## Purpose

Lets an athlete take any of their own activities out of the app as a GPX, TCX or FIT file (or, for a dive, UDDF), rebuilt from the record, streams and full track the app stores, including activities recorded in the app that have no original file, or, for an imported activity, as the very file it was imported from.

## Requirements

### Requirement: Only the owner can export an activity
The Export action SHALL be offered only on the signed-in athlete's own activities, whatever their visibility. It SHALL NOT be offered on anyone else's activity, and exporting SHALL need nothing from the AppView beyond what the athlete can already read.

#### Scenario: Own activity
- **WHEN** an athlete opens one of their own GPS activities
- **THEN** its detail screen offers Export

#### Scenario: Someone else's activity
- **WHEN** an athlete opens a Public activity of an athlete they follow
- **THEN** its detail screen offers no Export

#### Scenario: Own Only me activity
- **WHEN** an athlete opens one of their own Only me activities with GPS
- **THEN** its detail screen offers Export

### Requirement: Formats offered follow the data stored
Export SHALL offer GPX when the activity has a stored track of at least two points, and TCX and FIT when it has a stored track or streams. A dive SHALL also offer UDDF whenever it offers TCX; no other activity SHALL offer UDDF. An activity with a stored or queued original file SHALL also offer it, first. An activity with none of these SHALL NOT offer Export, except a typed dive.

#### Scenario: Outdoor GPS activity
- **WHEN** an athlete exports an activity with a track and streams
- **THEN** GPX, TCX and FIT are offered

#### Scenario: Indoor activity with streams
- **WHEN** an athlete exports an indoor ride with heart rate and power streams and no track
- **THEN** TCX and FIT are offered, and GPX is not

#### Scenario: Manual entry
- **WHEN** an athlete opens their own manual entry with no track and no streams
- **THEN** no Export is offered

#### Scenario: Dive with a depth profile
- **WHEN** an athlete exports a dive with depth streams and an entry and exit track
- **THEN** GPX, TCX, FIT and UDDF are offered

#### Scenario: Dive with streams and no track
- **WHEN** an athlete exports a dive with depth streams and no stored track
- **THEN** TCX, FIT and UDDF are offered, and GPX is not

#### Scenario: Run
- **WHEN** an athlete exports a run with a track and streams
- **THEN** UDDF is not offered

#### Scenario: Imported activity
- **WHEN** an athlete exports a ride imported from a FIT file
- **THEN** the original file is offered first, then GPX, TCX and FIT

#### Scenario: Imported file with only a summary
- **WHEN** an athlete opens their own activity imported from a file that gave neither a track nor streams
- **THEN** Export is offered, with only the original file

#### Scenario: Recorded in the app
- **WHEN** an athlete exports a run they recorded in the app
- **THEN** no original file is offered

### Requirement: Export waits until the activity is sent
An activity whose record, streams or track are still queued to be sent SHALL NOT be exported. The app SHALL say it can be exported once it's sent, rather than export a file missing data.

#### Scenario: Activity still in the outbox
- **WHEN** an athlete tries to export an activity they just recorded offline
- **THEN** the app says the activity can be exported once it's sent, and no file is produced

### Requirement: The file holds the full track joined with streams
An exported file SHALL hold every point of the activity's stored track, untrimmed by the athlete's privacy zones, with each stream sample attached to the track point at the same second. Stream samples with no track point at that second SHALL become points of their own. A FIT file, whose times are whole seconds, SHALL hold one point per second: the first of the points in that second.

#### Scenario: Track and heart rate
- **WHEN** an athlete exports a run whose track and heart rate stream cover the same seconds
- **THEN** each point in the file has its position, time and heart rate

#### Scenario: Route through a privacy zone
- **WHEN** an athlete exports an activity that starts inside one of their privacy zones
- **THEN** the file's first points are inside the zone, as recorded

#### Scenario: Streams without a track
- **WHEN** an athlete exports an indoor ride as TCX
- **THEN** each stream sample is a point with its time and channels and no position

#### Scenario: Two track points in one second as FIT
- **WHEN** an athlete exports as FIT a track with two points in the same second
- **THEN** the file has one point for that second, at the first point's position

### Requirement: GPX carries the activity's channels
A GPX export SHALL be GPX 1.1 with one track named after the activity's title (or its sport) and typed with its sport. Each point SHALL carry elevation and time, and heart rate, cadence, temperature, depth, speed and power where streams have them, as extensions Strava and Garmin read.

#### Scenario: Ride with power
- **WHEN** an athlete exports a ride with heart rate, cadence and power as GPX
- **THEN** each point carries its heart rate, cadence and power in extensions

#### Scenario: Dive
- **WHEN** an athlete exports a dive with positions, depth and water temperature as GPX
- **THEN** each point carries its depth and temperature in extensions

### Requirement: TCX carries the activity's channels and summary
A TCX export SHALL be one activity with a lap per stored lap, each holding its moving time (its elapsed time when it has none, since readers take a lap's time as timer time), distance, heart rate summary, calories, intensity and trigger where stored, or one lap spanning the activity, holding the record's summary, when none are stored. Each point SHALL carry time and, where stored, position, altitude, distance, heart rate, cadence, speed and power. Its sport SHALL be Running, Biking or Other.

#### Scenario: Run as TCX
- **WHEN** an athlete exports a run with no stored laps as TCX
- **THEN** the file's activity is Running, with one lap of the run's moving time and distance

#### Scenario: Swim as TCX
- **WHEN** an athlete exports a swim as TCX
- **THEN** the file's activity sport is Other

#### Scenario: Interval run as TCX
- **WHEN** an athlete exports as TCX a run with eight stored laps alternating active and rest
- **THEN** the file's activity holds eight laps, each with its own time, distance and heart rate, the rests with Resting intensity

### Requirement: FIT is a completed activity file
A FIT export SHALL be a valid FIT activity file that Garmin Connect and Strava import as a completed activity: a file ID of type activity, a start and a stop timer event, the activity's stored laps (or one lap spanning the activity when none are stored), a session per stored leg (or one session spanning the activity when none are stored), and an activity message, all at the activity's start and end times.

#### Scenario: Run as FIT
- **WHEN** an athlete exports a run with no stored laps as FIT
- **THEN** the file passes Garmin's FIT SDK integrity check and holds one session and one lap from the run's start to its end

#### Scenario: Interval run as FIT
- **WHEN** an athlete exports as FIT a run with eight stored laps
- **THEN** the file passes Garmin's FIT SDK integrity check and holds eight laps and one session

#### Scenario: Triathlon as FIT
- **WHEN** an athlete exports as FIT a triathlon with five stored legs
- **THEN** the file passes Garmin's FIT SDK integrity check and holds five sessions, each with its leg's sport, times, distance and heart rate, the transitions with FIT's transition sport

### Requirement: FIT records carry the activity's channels
Each point of a FIT export SHALL be a record with its time and, where stored, position, altitude, distance, speed, heart rate, cadence, power, temperature, respiration rate, running dynamics and left/right balance, in FIT's own units and scales.

#### Scenario: Ride with power
- **WHEN** an athlete exports a ride with a track and heart rate, cadence and power streams as FIT
- **THEN** each record carries its position, heart rate, cadence and power

#### Scenario: Indoor ride
- **WHEN** an athlete exports an indoor ride with no track as FIT
- **THEN** its records carry the streams' channels and no position

### Requirement: FIT records carry a dive's channels
Each record of a FIT export SHALL carry, where stored, depth, ppO₂, CNS, N₂ load, no-deco limit, deco stop depth and time, and time to surface, in FIT's own units and scales.

#### Scenario: Deco dive
- **WHEN** an athlete exports as FIT a dive with ppO₂, no-deco limit and deco stop streams
- **THEN** each record carries its depth, ppO₂, no-deco limit and next stop depth and time

### Requirement: FIT records carry sensor channels
Each record of a FIT export SHALL carry, where stored, left and right torque effectiveness and pedal smoothness, left and right platform centre offset, core temperature, SmO₂, total hemoglobin, e-bike battery level, assist mode and assist level, in FIT's own units and scales. Form power and leg spring stiffness, which FIT has no native field for, SHALL NOT be written.

#### Scenario: Ride with cycling dynamics
- **WHEN** an athlete exports as FIT a ride with torque effectiveness, pedal smoothness and platform centre offset streams
- **THEN** each record carries its left and right torque effectiveness, pedal smoothness and platform centre offset

#### Scenario: Run with Stryd fields
- **WHEN** an athlete exports as FIT a run whose streams hold power from a Stryd developer field, form power and leg spring stiffness
- **THEN** each record carries the power, and no record carries form power or leg spring stiffness

### Requirement: FIT session carries the summary and sport
The FIT session and lap SHALL hold the activity's sport and sub-sport, elapsed time, moving time (its elapsed time when it has none), distance, elevation gain and loss, average and maximum speed, heart rate summary, cadence summary, power summary (average, maximum, normalized, work), calories, shift counts and average temperature, where stored. An activity type FIT has no sport for SHALL be written with FIT's nearest sport, or generic when there is none.

#### Scenario: Trail run
- **WHEN** an athlete exports a trail run as FIT
- **THEN** its session's sport is running and its sub-sport trail

#### Scenario: Moving time
- **WHEN** an athlete exports as FIT an activity with 50 minutes elapsed and 45 moving
- **THEN** its session's elapsed time is 50 minutes and its timer time 45

#### Scenario: Type FIT doesn't know
- **WHEN** an athlete exports as FIT an activity whose type has no FIT sport
- **THEN** its session's sport is generic

### Requirement: FIT session carries counts and training load
The FIT session and lap SHALL hold, where stored, the cycle count (strides, half the stored steps, on a run, walk or hike), the average stroke distance and, for the owner's file, the training load.

#### Scenario: Ride with power and training load
- **WHEN** an athlete exports as FIT a ride with a stored power summary, calories, FTP and TSS
- **THEN** its session carries the power summary, calories, threshold power and training stress score

#### Scenario: Run with steps
- **WHEN** an athlete exports as FIT a run with 8,400 steps stored
- **THEN** its session's total strides is 4,200, and importing the file back stores 8,400 steps

### Requirement: FIT carries gear changes
A FIT export of an activity with stored gear changes SHALL hold each as a front or rear gear change event at its time, with the front and rear gear numbers after the change.

#### Scenario: Ride with electronic shifting
- **WHEN** an athlete exports as FIT a ride whose streams hold gear changes
- **THEN** the file has a gear change event at each change's second with its front and rear gears

### Requirement: FIT carries a dive's summary
A FIT export of a dive SHALL hold the dive's summary (maximum and average depth, bottom time, surface interval, dive number, start and end CNS, start and end N₂, OTU, ascent and descent rates, descent time), each gas breathed with its oxygen and helium, the gradient factors and water type and density, and each tank's pressures and gas used, where the record has them. Other activities SHALL hold none of these.

#### Scenario: Dive with two gases
- **WHEN** an athlete exports as FIT a dive breathed on air and on 50% nitrox
- **THEN** the file holds its dive summary and two gases, 21/0 and 50/0

#### Scenario: Run
- **WHEN** an athlete exports a run as FIT
- **THEN** the file holds no dive summary or gases

#### Scenario: Salt water dive
- **WHEN** an athlete exports as FIT a dive stored as salt water
- **THEN** its dive settings say salt water

### Requirement: FIT carries gas switches
A FIT export of a dive with stored gas switches SHALL hold a `dive_gas_switched` event at each switch's time, naming the `dive_gas` slot of the gas switched to. The first switch, at time 0, SHALL name the first gas slot.

#### Scenario: Switch to deco gas
- **WHEN** an athlete exports as FIT a dive that switches from 21/0 to 50/0 at 1920 seconds
- **THEN** the file has a `dive_gas_switched` event at 1920 seconds naming the 50/0 slot

### Requirement: FIT carries tank pressure
A FIT export of a dive with stored tank pressure series SHALL hold a `tank_update` message for each tank at each second with a reading, the tanks told apart by sensor.

#### Scenario: Two tanks
- **WHEN** an athlete exports as FIT a dive with two tank pressure series and imports the file
- **THEN** the imported dive has the same two pressure series

### Requirement: An exported FIT imports back as the same activity
Importing a FIT export SHALL give back the activity's type, start, elapsed and moving time, distance, summary fields, streams (to the second), gear changes, laps with their calories, intensity and trigger, pool length and lengths, sets and legs, as the app stored them. A dive's own data comes back as the next requirement says.

#### Scenario: Round trip of a ride
- **WHEN** an athlete exports a ride as FIT and imports the file
- **THEN** the imported activity has the ride's type, summary, streams, gear changes and laps

#### Scenario: Round trip of a pool swim
- **WHEN** an athlete exports as FIT a pool swim with its pool length and 40 lengths stored and imports the file
- **THEN** the imported swim has the same pool length and 40 lengths with their strokes, stroke counts and times

#### Scenario: Round trip of a strength workout
- **WHEN** an athlete exports as FIT a strength workout with sets stored and imports the file
- **THEN** the imported workout has the same sets, exercises, reps, weights and rests

#### Scenario: Round trip of a triathlon
- **WHEN** an athlete exports as FIT a triathlon with legs and laps stored and imports the file
- **THEN** the imported activity is multisport with the same legs and laps

### Requirement: Rebuilt files say what they lack
Before exporting, the app SHALL say that the file is rebuilt from what the app stores and lacks sub-second timing and fields the app doesn't keep, and also laps when the activity has none stored. The note SHALL be about the rebuilt formats only and SHALL NOT apply to the original file.

#### Scenario: Choose a format
- **WHEN** an athlete opens Export on an activity with no stored laps
- **THEN** the formats are listed with a note that the file is rebuilt and lacks laps and other fields the app doesn't keep

#### Scenario: Activity with laps
- **WHEN** an athlete opens Export on an activity with stored laps
- **THEN** the note says the file is rebuilt and lacks fields the app doesn't keep, and doesn't say it lacks laps

#### Scenario: Activity with an original
- **WHEN** an athlete opens Export on an imported activity
- **THEN** the original file is listed apart from the rebuilt formats, as the file they imported, and the rebuilt note sits with the rebuilt formats

### Requirement: The file is handed to the platform
An exported file SHALL open the share sheet on Android and iOS, a save dialog on desktop, and download in the browser on the web. Its name SHALL be the activity's title (or sport) and start date, with the format's extension.

#### Scenario: Export on a phone
- **WHEN** an athlete exports an activity as GPX on Android or iOS
- **THEN** the share sheet opens with a `.gpx` file named after the activity and its date

#### Scenario: Export on desktop
- **WHEN** an athlete exports an activity as TCX on desktop
- **THEN** a save dialog opens with a `.tcx` file name filled in, and the file is written where they choose

#### Scenario: Export on the web
- **WHEN** an athlete exports an activity on the web
- **THEN** the browser downloads the file

#### Scenario: Cancel
- **WHEN** an athlete dismisses the share sheet or save dialog
- **THEN** nothing is written and the detail screen is unchanged

### Requirement: A failed export says why
When the track or streams can't be read (offline, an unreadable blob), the export SHALL fail with an error on the detail screen and produce no partial file.

#### Scenario: Offline
- **WHEN** an athlete exports an activity without a connection
- **THEN** the detail screen shows that the export failed, and no file is handed off

### Requirement: UDDF is a one-dive logbook
A UDDF export SHALL be a UDDF 3.2 file that dive logbook software imports as one dive: one repetition group holding the dive, with its date and time, dive number and surface interval before it, and after it its greatest and average depth, duration, lowest water temperature, air temperature, the site's altitude, visibility, highest ppO₂, no-fly and desaturation times, where the record has them. Values SHALL be in UDDF's SI units (meters, seconds, Kelvin, Pascal, gas fractions).

#### Scenario: Dive with a summary
- **WHEN** an athlete exports as UDDF a dive stored with a 31.2 m maximum depth, a 48-minute duration, dive number 212 and a 90-minute surface interval
- **THEN** the file holds one dive with greatest depth 31.2, duration 2880, dive number 212 and a 5400-second surface interval

#### Scenario: First dive of the day
- **WHEN** an athlete exports as UDDF a dive with no stored surface interval
- **THEN** the file's dive has no surface interval

### Requirement: UDDF writes the dive's local start time
A UDDF export's dive date and time SHALL be the dive's start in its stored UTC offset, or as the device's current time zone shows it when it has none, with no zone, as the file name's date is.

#### Scenario: Dive exported in its own zone
- **WHEN** an athlete in UTC−6 exports as UDDF a dive with no stored UTC offset that started at 15:10 UTC
- **THEN** the file's dive starts at 09:10 with no zone

#### Scenario: Dive with a stored offset exported elsewhere
- **WHEN** an athlete in UTC−6 exports as UDDF a dive with a stored UTC offset of −5:00 that started at 15:10 UTC
- **THEN** the file's dive starts at 10:10 with no zone

### Requirement: UDDF carries the depth profile
A UDDF export SHALL hold one waypoint per second of the dive that has a stored depth, in time order, each with its time since the start and depth, and, where stored at that second, water temperature, heart rate, ppO₂, CNS, no-deco time, the next deco stop's depth and time, and each tank's pressure. Points with no depth SHALL NOT become waypoints.

#### Scenario: Deco dive
- **WHEN** an athlete exports as UDDF a dive with depth, temperature, ppO₂, no-deco and deco stop streams
- **THEN** each waypoint has its time, depth, temperature in Kelvin and ppO₂, and the waypoints in deco carry the stop's depth and time

#### Scenario: Entry and exit track
- **WHEN** an athlete exports as UDDF a dive whose stored track is only its entry and exit positions
- **THEN** the waypoints are the depth samples, and the positions add none

### Requirement: UDDF carries gases and gas switches
A UDDF export SHALL define a mix for each gas the record lists and each gas a stored switch names, with its oxygen and helium fractions, and SHALL switch mix at each stored switch's time. A dive with gases but no stored switches SHALL switch to its first gas at the start and switch to no other. A closed-circuit dive SHALL say so.

#### Scenario: Switch to deco gas
- **WHEN** an athlete exports as UDDF a dive with stored switches to 21/0 at 0 and to 50/0 at 1920 seconds
- **THEN** the file defines mixes 0.21/0 and 0.50/0, the first waypoint switches to 0.21/0, and the waypoint at 1920 seconds switches to 0.50/0

#### Scenario: Older dive without switches
- **WHEN** an athlete exports as UDDF a dive breathed on 21/0 and 50/0 with no stored switches
- **THEN** the file defines both mixes and switches only to 21/0, at the start

#### Scenario: Merged dive
- **WHEN** an athlete exports as UDDF a dive whose record lists only 21/0 and whose stored switches name 21/0 and 32/0
- **THEN** the file defines both mixes and switches to each at its time

#### Scenario: Rebreather dive
- **WHEN** an athlete exports as UDDF a dive stored as closed circuit
- **THEN** the file's dive is in closed-circuit mode

### Requirement: UDDF carries tanks
A UDDF export SHALL hold each of the record's tanks with its start and end pressure, volume and gas where stored, and each waypoint's tank pressures SHALL name the tank they were read from. Each gas no stored tank holds SHALL also get a tank naming only that gas, since logbook software attaches gases and switches to tanks; importing the file back SHALL NOT turn those into tanks.

#### Scenario: Two tanks
- **WHEN** an athlete exports as UDDF a dive with two tanks and a pressure series for each
- **THEN** the file holds two tanks with their pressures and gases, and each waypoint's readings name their tank

#### Scenario: Gases without stored tanks
- **WHEN** an athlete exports as UDDF a dive breathed on 17/30 and 52/0 with no stored tanks
- **THEN** the file holds a tank naming each gas and nothing else, and Subsurface imports the dive with both gases

### Requirement: UDDF carries the site and dive computer
A UDDF export SHALL hold the dive site with the record's site name and, when the dive has a stored track, the track's first position as its coordinates. It SHALL name the record's device as the diver's dive computer. The site's coordinates SHALL appear only in the exported file.

#### Scenario: Dive at a named site with an entry point
- **WHEN** an athlete exports as UDDF a dive at "Blue Hole" with a stored entry and exit
- **THEN** the file's site is named "Blue Hole" at the entry's coordinates

#### Scenario: Dive with no site or track
- **WHEN** an athlete exports as UDDF a dive with no site name and no stored track
- **THEN** the file has no dive site

#### Scenario: Dive computer
- **WHEN** an athlete exports as UDDF a dive recorded by a "Shearwater Perdix 2"
- **THEN** the file names "Shearwater Perdix 2" as its dive computer

### Requirement: An exported UDDF imports back as the same dive
Importing a UDDF export SHALL give back the dive's start (read in the zone it was written in), duration, summary fields above, site name, gases, gas switches, tanks, alerts UDDF can name and depth, temperature, heart rate, ppO₂, CNS, no-deco, deco stop and tank pressure streams, as the app stored them.

#### Scenario: Round trip of a deco dive
- **WHEN** an athlete exports as UDDF a dive with switches from 21/0 to 50/0, two tanks and deco stop streams, and imports the file
- **THEN** the imported dive has the same start, depth profile, summary, gases, switches at their times, tanks and deco streams

#### Scenario: Round trip of a dive's alerts
- **WHEN** an athlete exports as UDDF a dive with an `ascentCritical` alert at 2400 seconds and imports the file
- **THEN** the imported dive has an `ascentCritical` alert at 2400 seconds

#### Scenario: Round trip of an older dive
- **WHEN** an athlete exports as UDDF a dive with no stored switches, deco state or tank pressure series, and imports the file
- **THEN** the imported dive has the same start, depth profile, summary and first gas

### Requirement: FIT carries a swim's lengths
A FIT export of a pool swim SHALL carry its pool length on the session and a length message per stored length, with its start, time, stroke type, stroke count and whether it was a rest.

#### Scenario: Pool swim as FIT
- **WHEN** an athlete exports as FIT a 25 m pool swim with 40 lengths stored
- **THEN** its session's pool length is 25 m and the file holds 40 length messages in order

### Requirement: FIT carries a workout's sets
A FIT export of an activity with stored sets SHALL carry a set message per stored set, with whether it was active or a rest, and its start, time, exercise category and name, reps and weight where stored. Every set message SHALL have a start time and a duration, which Garmin Connect requires. A set with no stored start SHALL be written at the activity's start, with a duration of 0 unless it is a hold, and importing it SHALL give back a set with no start.

#### Scenario: Strength workout as FIT
- **WHEN** an athlete exports as FIT a strength workout of three bench press sets with rests between
- **THEN** the file holds three active set messages with the bench press exercise, reps and weight, and the rests between them

#### Scenario: Typed sets as FIT
- **WHEN** an athlete exports as FIT a workout of three typed squat sets and a typed 45-second plank, and imports the file
- **THEN** the imported workout has the same four sets in order, none with a start, and only the plank with a time

### Requirement: An exported TCX imports back with its laps
Importing a TCX export SHALL give back the activity's stored laps, with their times, distances, heart rate, calories and intensity.

#### Scenario: Round trip of an interval run as TCX
- **WHEN** an athlete exports as TCX a run with eight stored laps and imports the file
- **THEN** the imported run has eight laps with the same times, distances and intensities

### Requirement: Exported local times use the activity's UTC offset
An export SHALL write local times in the activity's stored UTC offset: the FIT activity message's local timestamp, a UDDF dive's start and the file name's date. An activity without a stored offset SHALL use the device's current zone, as before.

#### Scenario: FIT ride from another zone
- **WHEN** an athlete in UTC−6 exports as FIT a ride with a stored UTC offset of +2:00 that ended at 10:00 UTC
- **THEN** the file's activity message's local timestamp is 12:00

#### Scenario: Late-night run near midnight
- **WHEN** an athlete in UTC−8 exports a run with a stored UTC offset of +1:00 that started at 23:30 UTC on 14 October
- **THEN** the file name's date is 2026-10-15

#### Scenario: No stored offset
- **WHEN** an athlete exports as FIT a GPX import with no stored UTC offset
- **THEN** the local timestamp uses the device's current zone

### Requirement: FIT carries dive computer settings
A FIT export of a dive SHALL write, where stored, its deco model, ppO₂ warning, critical and deco limits, closed-circuit low and high setpoints and safety stop time in its `dive_settings`, beside the gradient factors and water type. A deco model FIT has no value for SHALL NOT be written. A stored safety stop time SHALL write the safety stop as enabled.

#### Scenario: Dive with settings
- **WHEN** an athlete exports as FIT a dive with deco model `zhl16c`, ppO₂ limits of 1400, 1600 and 1600 millibar and a 180-second safety stop
- **THEN** its `dive_settings` has model `zhl_16c`, `po2_warn` 1.4, `po2_critical` 1.6, `po2_deco` 1.6, the safety stop enabled and `safety_stop_time` 180

#### Scenario: Deco model FIT can't name
- **WHEN** an athlete exports as FIT a dive with deco model `vpmB`
- **THEN** its `dive_settings` has no model, and its other settings are written

### Requirement: FIT carries dive alerts
A FIT export of a dive with stored alerts SHALL hold a `dive_alert` event at each alert's time, naming the alert's FIT value. An alert of a kind FIT has no value for SHALL NOT be written.

#### Scenario: No-deco limit reached
- **WHEN** an athlete exports as FIT a dive with an `ndlReached` alert at 1500 seconds
- **THEN** the file has a `dive_alert` event of `ndl_reached` at 1500 seconds

#### Scenario: UDDF-only alert
- **WHEN** an athlete exports as FIT a dive with a `microbubbles` alert from a UDDF import
- **THEN** the file has no event for it

### Requirement: UDDF carries dive alerts
A UDDF export of a dive with stored alerts SHALL put an `alarm` on the first waypoint at or after each alert's time, naming the UDDF alarm the alert's kind maps to. An alert of a kind with no UDDF alarm SHALL NOT be written.

#### Scenario: Ascent alert
- **WHEN** an athlete exports as UDDF a dive with an `ascentCritical` alert at 2400 seconds
- **THEN** the waypoint at 2400 seconds has an `alarm` of `ascent`

#### Scenario: FIT-only alert
- **WHEN** an athlete exports as UDDF a dive with a `batteryLow` alert
- **THEN** the file has no alarm for it

### Requirement: An exported FIT dive imports back with its dive data
Importing a FIT export of a dive SHALL give back every gas, each gas switch, each alert FIT can name and each dive computer setting FIT can hold, as the app stored them. A dive stored without switch times SHALL list its later gases in the file without switching to them, and MAY come back with only its first gas.

#### Scenario: Round trip of a dive
- **WHEN** an athlete exports as FIT a dive with switches from 21/0 to 50/0 and imports the file
- **THEN** the imported dive has the same depth profile, summary, both gases and both switches at their times

#### Scenario: Round trip of a dive's alerts and settings
- **WHEN** an athlete exports as FIT a dive with `ndlReached` and `safetyStopComplete` alerts, deco model `zhl16c`, ppO₂ limits and setpoints, and imports the file
- **THEN** the imported dive has both alerts at their times and the same deco model, ppO₂ limits and setpoints

#### Scenario: Older dive without switches
- **WHEN** an athlete exports as FIT a dive breathed on 21/0 and 50/0 with no stored switches and imports the file
- **THEN** the imported dive has the same depth profile, summary and first gas

### Requirement: Rebuilt files hold typed figures
A rebuilt file SHALL hold an activity's corrected and added figures wherever it holds that figure, with distances, speeds and laps to match. Export SHALL say so when the activity has any. The original file SHALL stay as imported.

#### Scenario: Corrected treadmill run
- **WHEN** alice exports as FIT a treadmill run corrected from 8.2 to 8.5 km
- **THEN** its session and last record both say 8.5 km, and Export said the file holds figures she edited

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, with 8.2 km

### Requirement: A typed dive offers UDDF and FIT
A dive with neither a track nor streams SHALL offer UDDF and FIT alone when its record holds a dive figure other than its site.

#### Scenario: Typed dive
- **WHEN** an athlete opens their own typed dive with a max depth and a tank
- **THEN** Export offers UDDF and FIT, and neither GPX nor TCX

#### Scenario: Typed dive with only a site
- **WHEN** an athlete opens their own typed dive with a site name and no other dive figure
- **THEN** no Export is offered

### Requirement: A typed dive exports without a profile
A UDDF or FIT export of a dive with no samples SHALL hold the dive's start, duration, summary, gases and tanks and no depth profile, and SHALL NOT invent one. Importing the UDDF SHALL give back the same figures, gases and tanks, except bottom time, water type and air use, which it leaves out. Importing the FIT SHALL give back the same figures, gases and tank pressures, with the temperature in whole degrees and without the site, visibility, air use and each tank's size and gas.

#### Scenario: Round trip of a typed dive
- **WHEN** an athlete exports as UDDF a typed dive with a max depth of 30.2 m, visibility of 25 m and two tanks, and imports the file
- **THEN** the imported dive has the same start, duration, depth, visibility, gases and tanks, and no depth chart

#### Scenario: Typed dive as FIT
- **WHEN** an athlete exports a typed dive as FIT
- **THEN** the file passes Garmin's FIT SDK integrity check and holds the dive summary, gases and tanks, and no records

### Requirement: Rebuilt files hold the corrected time
A rebuilt file SHALL hold an activity's corrected start and UTC offset, with every point, lap and event moved to match, and Export SHALL say so. The original file SHALL stay as imported.

#### Scenario: Moved ride
- **WHEN** alice exports as GPX a ride moved from 12:10 to 7:10 AM
- **THEN** its first point is at 7:10 AM, and Export said the file holds the time she corrected

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, starting at 12:10 AM

### Requirement: Rebuilt files hold corrected lengths
A rebuilt FIT or TCX file of a swim with corrected lengths SHALL hold the corrected totals and laps, and a FIT file the corrected lengths and pool. Export SHALL say the file holds figures the athlete edited. The original file SHALL stay as imported.

#### Scenario: Corrected swim as FIT
- **WHEN** alice exports as FIT a swim corrected from 60 to 62 lengths of 25 m, and imports the file
- **THEN** the imported swim has 62 lengths, a 25 m pool and 1,550 m, with nothing saying it was edited

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, with 60 lengths

### Requirement: Rebuilt files hold a recorded dive's typed values
A rebuilt UDDF or FIT file of a recorded dive SHALL hold its typed values wherever that format holds the figure, with gases and switches to match. Export SHALL say the file holds figures the athlete edited. The original file SHALL stay as imported.

#### Scenario: Corrected gas as UDDF
- **WHEN** alice exports as UDDF a dive corrected from Air to EAN32 with a visibility of 25 m, and imports the file
- **THEN** the imported dive has EAN32 from the start and a visibility of 25 m, with nothing saying it was edited

#### Scenario: Original file
- **WHEN** she exports the original file instead
- **THEN** it is the file she imported, with Air
