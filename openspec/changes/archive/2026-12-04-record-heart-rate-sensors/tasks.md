# Tasks

## 1. Sensor layer

- [x] 1.1 Add Kable (`com.juul.kable:kable-core`, latest stable) to `libs.versions.toml`, and a `core/sensors` module (KMP, the client conventions) with Kable only in `androidMain` and `iosMain`. Verify: `./gradlew :core-sensors:compileKotlinJvm :core-sensors:compileKotlinIosSimulatorArm64` and `checkIosDependencies`, and that `desktopApp`/`webApp` don't resolve Kable.
- [x] 1.2 Common model: `SensorKind` (heart rate; room for power, speed/cadence, location, shifting), `SensorDevice`, `SensorReading(at, channel, value)`, `FoundSensor`, `SensorLink`, the `SensorHub` interface and `UnsupportedSensorHub` (`nonMobileMain`). Verify: `./gradlew :core-sensors:jvmTest`.
- [x] 1.3 `HeartRateMeasurement.parse` for 0x2A37 (8- and 16-bit rates, sensor contact bits, skipped energy and R-R) and the 25–250 bpm noise rule. Verify: `jvmTest` with byte fixtures from the Heart Rate Service spec, including contact not detected.
- [x] 1.4 `KableSensorHub` (Android, iOS): scan by Heart Rate service, connect by stored identifier (with the service-filtered scan fallback), read Device Information (maker, model, serial, firmware) and Battery once, observe 0x2A37, report `Lost`. iOS state restoration on with a fixed identifier. Verify: compiles for both, and a manual check on a real strap noted in the change's status note (no BLE in CI). Android checked on a Pixel 9 Pro XL with a Garmin HRM 200 (pair, live rate, locked recording, drop-out and reconnect, Device Information on Save); the iPhone half waits for a device: `docs/release-checklist.md`.

## 2. Pairing and connections

- [x] 2.1 Room 15 → 16: `paired_sensor` (kind key, identifier, name, maker, model, serial, firmware, pairedAt), `recording_event.channel`/`value`, `recording_sensor`; `MIGRATION_15_16` and `16.json`. Verify: the migration test in `core/data` and `./gradlew :core-data:jvmTest`.
- [x] 2.2 `PairedSensors` store (one per kind, kept across sign-out, Forget). Verify: `jvmTest`: pair, replace, forget, survives sign-out.
- [x] 2.3 `SensorSession` (app-scoped): connect paired sensors while held by Record or a recording, release otherwise, retry on `Lost` (at once, 2 s, backing off to 10 s), 5 s staleness, `status` per kind, readings as `SensorFeed`. Verify: `jvmTest` with a fake `SensorHub` and virtual time: holds and releases, retries and recovers, stale reading reads as none, nothing connects when not held.

## 3. Recording

- [x] 3.1 `core/location`: `SensorFeed` interface (`None` default); `RecordingEvent.Reading` and `RecordingEvent.SensorUsed`; `RecordingState` folds latest, average, maximum and current-lap heart rate while recording only; `ActivityRecorder` collects the feed while recording and journals each event; `JournaledRecording` gains readings and sensors. Verify: `ActivityRecorderTest`: paused readings dropped, replay equals live state, recovery keeps readings, a 4-hour journal replays in bounded time.
- [x] 3.2 `RoomRecordingJournal` writes and reads readings and used sensors. Verify: `core/data` `jvmTest` round-trip.
- [x] 3.3 `StreamBuilder.fromRecording(samples, readings, startedAt)`: the merged one-second time line, nulls where a channel has nothing, lap averages and maxima; with no readings identical to `fromLocations` (then remove `fromLocations`). Verify: `:core-activityfile:jvmTest` cases: positions only (unchanged output), readings with a GPS gap, a drop-out gap.
- [x] 3.4 `ActivityDraft.fromRecording` sets `avgHeartRate`, `maxHeartRate`, `sensors`, `devices` (sensor role, BLE, no recorder entry); the Save path adds the heart rate zone snapshot the way `importDraft()` does. Verify: `core/data` tests that the queued records match an import's for the same heart rate (stream channel, summary fields, `feed.activityDevices` in `self`, zones record tier).

## 4. Sensors screen (`feature/sensors`)

- [x] 4.1 `-api`: `SensorsScreen`, `SensorsState` (per-kind group: paired row with state line, scanning, found rows, Bluetooth off or refused), `SensorsEvent` (look, pair, forget, look again, open settings), texts; samples in `:app-fixtures`. Use the `new-screen` skill. Verify: `composeStabilityCheck`, `checkSwiftExportSources`.
- [x] 4.2 `-presenter`: scan for 30 s nearest first, pair (replacing), forget, permission flow on first look. Verify: presenter tests with a fake hub and store.
- [x] 4.3 `-ui` (Compose): list rows through `ui/adaptive`, Forget as a quiet text action, the notices. Settings gains `SettingsPage.Sensors` (with its summary, in Settings search, hidden where the hub is unsupported). Verify: UI tests, `ContentLoadingConformanceTest`, `checkModuleBoundaries`.
- [x] 4.4 iOS: `SensorsView` (`List` rows), the Settings page entry, and the generated strings. Verify: the iOS build and the Swift export stub check.

## 5. Record

- [x] 5.1 Contract: `RecordState.heart` (`HeartField`: status, bpm, `LiveZonesField`, zones missing), `RecordState.sensors: SensorsState?`, `OpenSensors`/`CloseSensors`, the four heart `FigureKind`s, `RecordTexts` (bpm, zone line, "No heart rate yet", lost notice), and the default-tile swap while connected. Samples: not paired, connecting, connected, lost, sheet up with zones, no zones, Sensors sheet open. Verify: `composeStabilityCheck` and `RecordTexts` tests.
- [x] 5.2 Presenter: hold `SensorSession` while composed; zone lows taken at Start from `ZoneSnapshots.heartRate`; time in zones per reading; the lost notice once per drop-out; `HEART_RATE` in Who sees it at the athlete's default when the recording has readings; `GearSource` from the used sensors, and the new-device strip on Save. Verify: presenter tests: pill states, zones, lost notice once, visibility offered only with readings, linked strap picks gear, unlinked strap offered.
- [x] 5.3 Design system: `AppHeartStatus` (`ui/adaptive`) and `HeartStatus` (`iosApp/iosApp/Design`) in four states, the pill as one button with its combined accessible name; the iOS design gallery and screenshot suite entries. Verify: screenshot references and the gallery snapshot.
- [x] 5.4 Compose `RecordUi`/`RecordSheet`: the heart in the pill opening the Sensors sheet (modal bottom sheet), the heart rate tiles, the Heart rate zones card (`ZoneStrip`), the lost notice. Verify: `./gradlew :feature-record-ui:jvmTest` and Android screenshots for the new samples, light, dark and large text (`updateDebugScreenshotTestDefaultTestSuite`, then look at them).
- [x] 5.5 SwiftUI `RecordView`: the same, with the sheet as `.sheet` with medium and large detents and `ZoneStripBar`. Verify: iOS 26.0 snapshots and `RecordTextTests`.
- [x] 5.6 A recovered recording keeps its sport: the recording's sport and sub-sport kept on the device (Room 17, `RecordingJournal.useSport`), set at Start and on a change while recording, and Record showing a recovered recording as that sport rather than the athlete's last one. Verify: migration, journal, recorder and presenter tests, and a killed Ride on the Pixel coming back as a Ride.

## 6. Platforms

- [x] 6.1 Android manifest: `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_CONNECT`, legacy `BLUETOOTH`/`BLUETOOTH_ADMIN` (`maxSdkVersion=30`), `FOREGROUND_SERVICE_CONNECTED_DEVICE`; `RecordingService` declares `location|connectedDevice` and adds `connectedDevice` only with a paired sensor and the permission. Verify: Android lint in `check`, and a manual locked-phone recording with a strap (Pixel 9 Pro XL, HRM 200: the service ran as location and connected device, `0x18`).
- [ ] 6.2 iOS `Info.plist`: `bluetooth-central` in `UIBackgroundModes`, `NSBluetoothAlwaysUsageDescription`; bind the hub and restoration in the iOS graph. Verify: the iOS build, and a manual locked-phone recording with a strap, which waits for an iPhone in `docs/release-checklist.md`.
- [x] 6.3 Metro: bind `SensorHub`, `PairedSensors`, `SensorSession` (`AppScope`) and pass `SensorFeed` to `ActivityRecorder` on Android and iOS; desktop and web bind the unsupported hub. Verify: each app builds; desktop Settings shows no Sensors page.

## 7. Finish

- [x] 7.1 `./gradlew check` and the iOS tests pass. `scripts/check-public-safety.sh` passes.
- [x] 7.2 Finish review of the pill, tiles, zones card and Sensors sheet and page (`impeccable-finish-reviewer`), its fixes, and DESIGN.md's Live capture and GPS status sections updated for the heart and the Sensors sheet, plus the Record surface brief.
