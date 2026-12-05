# Proposal

## Why

The redesigned Record screen (`record-import-redesign`) has room for live heart rate: a heart and the current rate in its status pill, a heart rate tile and a zone bar when the sheet is pulled up. A phone recording reads no sensors today, so a recorded activity has no heart rate unless it's imported from a watch. This change was split out of the redesign because pairing and reading a sensor is new behaviour, not layout.

## What Changes

- Pair a Bluetooth heart rate sensor (the standard Heart Rate Service) on Android and iOS, from Record (the status pill opens a Sensors sheet) or from a new Sensors page in Settings, and forget it from either. Remember it on the phone and reconnect to it whenever Record is open or recording.
- Build the sensor layer around sensor kinds, so power meters, external GPS and electronic shifting can join later without reshaping it. Only heart rate is built now.
- While recording, read the rate and show it in the status pill and the sheet's heart rate tile, plus a time-in-zone bar from the athlete's heart rate zones (the zone palette, as `DESIGN.md`'s Zone Palette Rule asks).
- Keep each reading with the recording as it happens, so a recovered recording keeps its heart rate.
- Save the rate as the recording's heart rate stream, with its average and maximum and a snapshot of the athlete's heart rate zones, as an imported file's is. The activity page's heart rate chart and time in zones then work as they do for an import.
- Offer Heart rate in the Save step's Who sees it when the recording has any, starting at the athlete's default.
- Record the strap as a sensor on the activity (the public `sensors` list and the private `feed.activityDevices`), so the gear-sensor links (`gear/gear-sensors`) choose its gear on the Save step as they do for an import.
- Say when the sensor drops out, keep recording without it, and reconnect when it's back.
- Desktop and web stay manual-entry only.

Not in this change: heart-rate-based training load. No such computation exists today (`TrainingLoad` holds only what a device file reports), so a recording gets none, as an import with no device figures gets none. Other sensors (power, cadence, speed) are also out.

## Capabilities

### New Capabilities
- `record/sensors`: pairing and forgetting (Record and Settings), remembering, connecting, live heart rate in the pill and the sheet, drop-outs and reconnection, permissions and background use.

### Modified Capabilities
- `record/gps-recording`: a recording keeps its heart rate readings and saves them as the activity's heart rate.
- `record/record-screen-layout`: heart rate figures among the tiles, and heart rate in a default tile while a sensor is connected.
- `feed/activity-devices`: a recorded activity lists its paired sensor.
- `gear/gear-sensors`: a recorded activity's gear starts from its sensor's link, and the Save step offers an unlinked sensor as gear.

## Impact

- A new `core/sensors` module (sensor kinds, the Heart Rate Measurement parser, the paired-sensor store, a Kable-backed hub on Android and iOS) and a `feature/sensors` screen shared by Record and Settings.
- Platform Bluetooth access, its permission prompts and background modes on Android (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, the `connectedDevice` foreground service type) and iOS (`bluetooth-central`, `NSBluetoothAlwaysUsageDescription`, CoreBluetooth state restoration).
- Kable (`com.juul.kable:kable-core`), through `libs.versions.toml`, in the phone source sets only.
- `ActivityRecorder`, `RecordingJournal` and the Room recording store (a migration for heart rate events).
- `ActivityDraft.fromRecording` and `StreamBuilder.fromLocations` (heart rate channel, average and maximum, zone snapshot, sensors and devices).
- The Record contract (`RecordState` gains the sensor's state, the live rate and time in zones).
- The native and Compose Record UIs, the design system's status pill, samples, screenshots and snapshots.

Depends on the Record layout from `record-import-redesign`.
