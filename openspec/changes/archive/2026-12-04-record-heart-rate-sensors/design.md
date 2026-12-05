# Design

## Context

- **Record** is a full-screen map with a figures sheet at three heights (`record/record-screen-layout`). Its contract is `RecordState` in `feature/record/api`, drawn by Compose `RecordUi`/`RecordSheet` and SwiftUI `RecordView`. The status pill (`AppStatusPill`; iOS `StatusPill`) holds only the GPS glyph today, and DESIGN.md's Live capture and GPS status sections already put "any sensor beside it".
- **`ActivityRecorder`** (`core/location`, app-scoped) applies `RecordingEvent`s (`Sample`, `Paused`, `Resumed`, `Lap`) one at a time under a mutex, journaling each before applying it (`RecordingJournal`, Room's `recording_event`, schema 15). `recover(did)` replays the journal. `RecordingForeground` keeps the app alive while recording (Android's `RecordingService`, type `location`; iOS's location background mode).
- **Saving** runs `ActivityDraft.fromRecording`, which builds streams with `StreamBuilder.fromLocations` (time, distance, altitude, speed, laps) and sets `device = inAppRecorderName`, with no heart rate, zones, sensors or devices. `RECORDED_CATEGORIES` (Start time, Speed, Map) is what the Save step's Who sees it offers. `RecordPresenter` asks `GearChoices` for type defaults only, with no `GearSource`.
- **Imports already do the rest:** `StreamBuilder.fromRecords` fills `heartRate`, `ActivityDraft.fromImport` sets average and maximum heart rate, `sensors` and `devices`, `importDraft()` adds the zone snapshot (`ZoneSnapshots.heartRate`), and `ActivityRepository.queue` splits everything per tier (`ActivityLayout`, `DetailCategory.HEART_RATE`) and writes `feed.activityDevices` to `self`. `GearAutoAssign` matches sensor keys (maker + serial, else maker + ANT ids, else a weak maker + model), and `NewDevicesFields` offers unlinked devices.
- **Zones:** `ZoneSnapshots.heartRate(training, sport)` gives the athlete's zone lows from their training details. `StreamAnalytics.timeInZones` counts time per zone. `ZoneStrip`/`ZoneBars` (Compose) and `ZoneStripBar`/`ZoneTimesView` (iOS) draw them in the zone palette.
- **No Bluetooth code exists.** The Android manifest has location and the `location` foreground service type. iOS's `UIBackgroundModes` are `location` and `processing`.

The user answered the open questions on 2026-12-04:
- Kable as the Bluetooth library.
- Pair and forget from Record and from a Settings page. Design for power meters, external GPS and shifting later, but build only heart rate.
- Remember sensors on the phone for every account on it. Connect only while Record is open or recording.
- On a drop-out, retry quietly until the recording ends. Gaps stay gaps.
- Background through the recording's own keep-alive, plus iOS state restoration. Restoration only reclaims the connection, and the recording is still offered back as today.
- Heart rate's visibility starts at the athlete's default and is offered on Save.
- Identify a strap by its Device Information Service serial, and ask on Save about an unlinked one.
- Layout (impeccable round): the whole status pill opens Sensors, with a heart in four states. Heart rate figures join the tiles, and a zones card sits under them with the sheet up. The middle height is unchanged.

## Goals / Non-Goals

**Goals:**
- Pair, remember, connect to and forget a Bluetooth heart rate strap on Android and iOS, from Record and Settings.
- Show the live rate in the pill at every sheet height, and heart rate tiles and time in zones with the sheet up.
- Keep every reading with the recording as it happens, and save heart rate exactly as an import's is saved: stream, average, maximum, zone snapshot, sensors, devices, matched gear, and its own visibility.
- A sensor layer keyed by sensor kind, so later kinds add a parser and a channel, not a new architecture.

**Non-Goals:**
- Power meters, speed/cadence sensors, foot pods, external GPS, electronic shifting, radar and lights (designed for, not built).
- Heart-rate-based training load (TRIMP, hrTSS). Nothing computes one today.
- ANT+, or reading a watch's own heart rate.
- R-R intervals and HRV.
- Heart rate alerts and zone alarms.
- Desktop and web, which don't record. Their Settings has no Sensors page.
- Syncing paired sensors across devices.

## Decisions

**1. A `core/sensors` module around sensor kinds; Kable only on phones.**
- **Common code (commonMain):**
  - In `core/location`, beside `SensorFeed`, since recording events carry them: `SensorKind` (`HeartRate` now; `Power`, `SpeedCadence`, `Location`, `Shifting` and others later, each naming its GATT service, its parser and the `ReadingChannel`s it fills); `SensorDevice` (the platform identifier, kind, advertised name, and what the Device Information Service gives: maker, model, serial, firmware, plus the Battery Service's percent); and `SensorReading(at, channel, value)`, one integer reading on a `ReadingChannel` named as the stream channel it fills.
  - `HeartRateMeasurement.parse(bytes)` for characteristic 0x2A37: the 8- or 16-bit rate, and the sensor-contact bits ("contact not detected" is no reading). Energy and R-R are skipped.
  - `SensorHub`: `isSupported`, `scan(kind): Flow<FoundSensor>`, `connect(device): Flow<SensorLink>` (`Connecting`, `Connected(device info)`, `Reading(SensorReading)`, `Lost`).
  - `PairedSensors`: the store (decision 3).
- **Platform code:** `KableSensorHub` in a `mobileMain` source set (Android and iOS; a `mobile` group in the KMP convention) binds `SensorHub` over Kable, with a platform `knownPeripheral(identifier)` (Kable builds a peripheral from an Android MAC address and from an iOS UUID with different functions) and a `BluetoothAccess` per platform for Bluetooth's state. `nonMobileMain` binds `UnsupportedSensorHub` (`isSupported = false`), as `UnsupportedLocationTracker` does, so desktop and web carry no Bluetooth dependency.
- **Dependency direction:** `core/location` gains a small `SensorFeed` interface (the live readings and the connected devices), with `SensorFeed.None` as its default. `ActivityRecorder` takes one, as it takes `LocationTracker`. `core/sensors` implements it, so `core/location` doesn't depend on Bluetooth.
- **Why Kable:** it covers both phones, scans by service, reconnects through its flows, has opt-in iOS state restoration, is Apache 2.0, and is the most-used KMP BLE library (0.46.0, November 2026). *Alternatives:* Blue Falcon (unclear licence, scanning by service undocumented) and hand-written GATT wrappers (more to own, against Prefer libraries).

**2. One sensor screen for Record and Settings (`feature/sensors`).**
- **Modules:** `:feature-sensors-api`, `-presenter` and `-ui`, with `SensorsScreen`, `SensorsState` and `SensorsEvent`.
- **Opened two ways:** Record opens it as a sheet over the map (the platform's sheet: a Material modal bottom sheet in Compose, a SwiftUI `.sheet` with medium and large detents). Settings pushes it as the Sensors page (`SettingsPage.Sensors`, in Settings search, hidden where `SensorHub.isSupported` is false).
- **Contents, one group per supported kind** (one group, Heart rate, for now):
  - The paired sensor as a row: its name, then one line of state ("Connected · 142 bpm · Battery 80%", "Not connected", "Connecting…"), and Forget as a quiet text action (DESIGN.md: never fill a destructive action).
  - Pair a sensor / Pair a different sensor: a row that starts a scan.
- **Scanning:** an inline list of found sensors under "Looking for heart rate sensors…", nearest first by signal strength, each a row with its name. Tapping one connects to it, reads its Device Information, and pairs it. Pairing a second sensor of a kind replaces the first, so there's one per kind. A scan stops after 30 s, offering Look again.
- **Bluetooth off or refused:** a notice in place of the scan ("Bluetooth is off" or "Allow Bluetooth to pair a sensor") with the platform's settings action. Recording is unaffected.
- **No location in the scan:** Android's `BLUETOOTH_SCAN` is declared `neverForLocation`.

**3. Paired sensors are kept on the phone, one per kind, for every account.**
- **Storage:** Room table `paired_sensor` (kind as the primary key, identifier, name, maker, model, serial, firmware, pairedAt), with no account column. A strap is paired to a phone, and its Bluetooth identifier means nothing on another phone (and on iOS, nothing to another app).
- **Kept on sign-out:** it's not account data, so signing out doesn't clear it. Forget deletes the row.
- **Reconnecting needs no scan:** the stored identifier is passed to Kable's peripheral-by-identifier builder. If that isn't available on a platform, the fallback scans filtered by the Heart Rate service and matches the identifier.

**4. Connections live while Record is open or a recording is in progress (`SensorSession`, app-scoped).**
- `SensorSession` holds one connection per paired sensor. It connects when Record is first composed (so the pill shows the rate on Ready) and when a recording starts or is resumed. It disconnects when neither holds, that is, when Record leaves composition with the recorder idle.
- **It never runs otherwise:** no scanning or connecting in the background, and none at app start.
- **Drop-outs:** on `Lost` it retries until the session ends: at once, then every 2 s, backing off to every 10 s. One loop per sensor, a connection then a wait (`SensorSession.retryDelay`), cancelled with the session. A reading older than 5 s counts as no reading for the pill and the stream.
- **State the UI reads:** `SensorSession.status: StateFlow<Map<SensorKind, SensorStatus>>` (`NotPaired`, `Connecting`, `Connected(bpm, battery)`, `Lost`), plus the readings flow that `SensorFeed` exposes.

**5. Readings are recording events, journaled like samples.**
- **New events:**
  - `RecordingEvent.Reading(at, channel, value)`: generic over channels, so power or cadence later is a new channel, not a new event.
  - `RecordingEvent.SensorUsed(at, device)`: once per sensor per recording, when it first connects during it, with its Device Information and battery.
- **Applied only while recording:** paused readings are dropped, as paused samples are. `RecordingState` gains, for the pill and tiles, the latest heart rate with its time, the average (over readings while recording), the maximum, and the current lap's average. Each is folded in `apply`, so a replayed journal gives the same values.
- **Room 15 → 16:** `recording_event` gains `channel` and `value` columns (kind `reading`), and a `recording_sensor` table (recordingId, kind, identifier, maker, model, serial, firmware, batteryPercent) holds `SensorUsed`. A strap at 1 Hz is one more small insert a second beside the GPS sample. `MIGRATION_15_16` and `16.json`.
- **Recovery:** `JournaledRecording` gains `readings` and `sensors`, so a recovered recording keeps its heart rate up to the stop (spec: App stops mid-ride).
- *Alternative:* keep readings in memory and write them at Finish. Rejected: `record/gps-recording` promises that nothing recorded is lost when the app stops.

**6. The live heart rate in `RecordState`.**
- `RecordState.heart: HeartField` (`@Immutable`):
  - `status`: `NotPaired`, `Connecting`, `Connected`, `Lost`;
  - `bpm: Int?`, the latest reading within 5 s;
  - `zones: LiveZonesField?`, null without zones: the current zone's label, name and seconds in it, plus each zone's share so far as `ZoneRow`s (the shared `ZoneBars` rows, hottest first, which the strip reverses);
  - `zonesMissing: Boolean`, true when connected but the athlete has no heart rate zones.
- The presenter computes time in zones incrementally per reading from the zone lows. Those come from `ZoneSnapshots.heartRate(training, sport)` over the athlete's training details as last read, and are taken once at Start so the zones don't move mid-ride.
- **New events:** `RecordEvent.OpenSensors` (the pill) and `RecordEvent.CloseSensors`. `RecordState.sensors: SensorsState?` is the open sheet's state, presented through the SubCircuit pattern (`compose-screens.md`) so the same presenter serves Settings.
- **New `FigureKind`s:** `HeartRate`, `AverageHeartRate`, `MaxHeartRate` and `LapHeartRate` (the current lap's average). `RecordTexts` formats them ("142", unit "bpm"; "–" without a reading).

**7. Layout (impeccable round, 2026-12-04; extends the established Record direction, no new world).**
- **Status pill:** the pill becomes one button, labelled for accessibility "GPS good, heart rate 142. Sensors". The GPS glyph comes first, unchanged. The heart, in ink as The Status Is Ink Rule asks:
  - Not paired: an outlined heart, the way into pairing.
  - Connecting: an outlined heart with three muted dots.
  - Connected: a filled heart and the rate in tabular figures, so the pill's width doesn't jump.
  - Lost: a slashed outlined heart with no number, in ink muted, never the error colour: a lost strap isn't a failure of the recording.
  - It's drawn as a glyph in `ui/adaptive` (`AppHeartStatus`) and `iosApp/iosApp/Design` (`HeartStatus`), with its four states in the screenshot suite and the iOS design gallery.
- **Said in words once:** on Lost, the sheet says "Heart rate sensor lost · still recording" once, as GPS's Weak and Lost are said (an ink notice with the slashed heart, not the error-container banner GPS Lost uses). On reconnect, nothing is said.
- **Middle and down heights:** unchanged. The pill carries the rate at every height.
- **Up height:**
  - The heart rate figures are choices in every tile's menu.
  - With a sensor connected, a sport still on its default tiles shows Heart rate in place of Max speed, so a first ride with a strap shows it without setup. A sport whose tiles the athlete chose keeps them.
  - Under the tiles, while a sensor is paired, a Heart rate zones card (heading outside, above it) holds the current zone, "Z3 Tempo · 12:40" in ink beside a dot in the zone's palette colour (palette text would fail contrast for the yellow zones), over the zone strip of time so far (`ZoneStrip` / `ZoneStripBar`, the zone palette).
  - With no zones set, the card says "Set your heart rate zones to see time in each" with a link to Training zones (Settings' `-api`). Before any reading, the strip is empty and the line reads "No heart rate yet".
- **Sensors sheet:** as decision 2. On iOS, a SwiftUI `.sheet` with `List` rows. On Android, a Material modal bottom sheet with `AppListItem` rows.
- **Settings page:** the same content as a page with the app's settings scaffold, listed as "Sensors" with the summary "Heart rate strap" or "None paired".

**8. Saving heart rate the way an import does.**
- **`ActivityDraft.fromRecording`** takes the result's readings and sensors:
  - **Streams:** `StreamBuilder.fromRecording(samples, readings, startedAt)` replaces `fromLocations`. Its time axis is every whole second (from start) that has a fix or a reading while recording. Distance, altitude and speed are null where only a reading exists, and heart rate is null where it has nothing within 5 s. Recorded laps gain `avgHeartRate` and `maxHeartRate`. A recording with no readings gives exactly what `fromLocations` gives today.
  - **Summary fields:** `avgHeartRate` and `maxHeartRate` from the readings while recording.
  - **Sensors:** `sensors` gets one `ActivitySensor(heartRate, maker, model)` per used sensor, and `devices` gets one entry per used sensor: role sensor, kind heart rate, connection `bluetoothLowEnergy`, maker, model, serial, software version and battery percent. There's no recorder entry: the phone isn't a device the athlete links gear to.
- **Zones:** the Save path calls the same zone step as `importDraft()` (`ZoneSnapshots.heartRate`), so the activity gets its `heartRateZones` snapshot and `ActivityZonesStore` places it as for an import.
- **Visibility:** with readings, `HEART_RATE` joins `RECORDED_CATEGORIES` for this recording, starting at the athlete's default for it, so Who sees it offers it beside Start time, Speed and Map.
- **Gear:** the presenter passes `GearSource(devices, startedAt, profile = null)` to `gearChoices.produce`, so a strap linked to gear chooses it. An unlinked, unignored strap shows the import's new-device strip (`NewDevicesFields`) on the Save step.

**9. Platform permissions and background.**
- **Android:**
  - Declares `BLUETOOTH_SCAN` (`neverForLocation`) and `BLUETOOTH_CONNECT`, plus `BLUETOOTH` and `BLUETOOTH_ADMIN` with `maxSdkVersion=30` (scanning on 29–30 uses the location permission recording already has).
  - Declares `FOREGROUND_SERVICE_CONNECTED_DEVICE`, and `RecordingService` declares `location|connectedDevice`.
  - It starts with `connectedDevice` added only when a sensor is paired and `BLUETOOTH_CONNECT` is granted. Otherwise it starts as today.
  - The runtime prompt comes the first time the athlete opens Pair. Nothing asks at Start.
- **iOS:**
  - Adds `bluetooth-central` to `UIBackgroundModes` and `NSBluetoothAlwaysUsageDescription`. The prompt comes when the central manager is first created, which happens only when the athlete opens Pair or a paired sensor connects.
  - **State restoration:** Kable's `stateRestoration` is on, with a fixed restore identifier. When iOS relaunches the app for the strap, the restored peripheral is taken back into `SensorSession` so the connection isn't dropped. The recording isn't resumed: it's offered back on Record as today (`record/gps-recording`), and readings while the app was down aren't kept.
- **Desktop and web:** no change. The hub is unsupported and the Sensors page is hidden.

## Risks / Trade-offs

- **[Kable's peripheral-by-identifier builder differs by platform]** → Decision 3's fallback (a service-filtered scan matched by identifier). A test double of `SensorHub` covers both paths in common tests.
- **[Battery: Bluetooth plus GPS]** → BLE notifications at 1 Hz cost little next to GPS. Nothing connects outside Record or a recording, and retries back off to 10 s.
- **[One more journal write a second]** → Readings are small rows in the same transaction pattern as samples. The migration test and a recorder test over a 4-hour journal guard the replay time.
- **[A weak key for straps without a serial]** → That's the existing gear-sensors behaviour for any maker + model key, shown as a weak match. The Bluetooth address is never used as a key, since it differs per phone and some straps randomise it.
- **[Bad contact gives wild readings]** → Readings flagged "contact not detected" are dropped, and readings outside 25–250 bpm are dropped as noise.
- **[iOS restoration relaunches into a stopped recording]** → Restoration only reclaims the connection, and the athlete is offered the recording back as today. Nothing records unseen.
- **[Android 14+ rejects `connectedDevice` without the permission]** → The service adds the type only when `BLUETOOTH_CONNECT` is granted, else it starts with `location` alone.

## Migration Plan

- Room 15 → 16 (`MIGRATION_15_16`, `16.json`): `recording_event.channel` and `value`, and the `recording_sensor` and `paired_sensor` tables. A recording in progress across the update replays as before, with no readings.
- No lexicon, AppView or server change: every field written (`heartRate` channel, `avgHeartRate`/`maxHeartRate`, `sensors`, `feed.activityDevices`, `heartRateZones`) already exists and is already written for imports.

## Open Questions

None. The user settled them on 2026-12-04.
