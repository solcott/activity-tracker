# Proposal

## Why

The redesigned Record screen (`record-import-redesign`) has room for live heart rate: a heart and the current rate in its status pill, a heart rate tile and a zone bar when the sheet is pulled up. A phone recording reads no sensors today, so a recorded activity has no heart rate unless it's imported from a watch. This change was split out of the redesign because pairing and reading a sensor is new behaviour, not layout.

## What Changes

- Pair a Bluetooth heart rate sensor (the standard Heart Rate Service) from Record on Android and iOS, and reconnect to it on later recordings.
- While recording, read the rate and show it in the status pill and the sheet's heart rate tile, plus a time-in-zone bar from the athlete's heart rate zones (the zone palette, as `DESIGN.md`'s Zone Palette Rule asks).
- Save the rate as the recording's heart rate stream, so the activity page, zones and power-free training load work as they do for an imported file.
- Record the strap as a sensor device on the activity, so the gear-sensor link (`gear/gear-sensors`) can add its gear as it does for imports.
- Say when the sensor drops out, and keep recording without it.
- Desktop and web stay manual-entry only.

## Capabilities

### New Capabilities
- `record/heart-rate-sensors`: pairing, reconnecting, live readings, drop-outs and what the recording keeps.

### Modified Capabilities
- `record/gps-recording`: a recording carries a heart rate stream when a sensor is connected.
- `feed/activity-devices`: a recorded activity lists its paired sensor.

## Impact

- Platform Bluetooth access, its permission prompts and background modes on Android and iOS.
- A Bluetooth library, through `libs.versions.toml`. Look for a Kotlin Multiplatform one first, per CLAUDE.md's Prefer libraries.
- `ActivityRecorder` and the recording store.
- The Record contract (`RecordState` gains the sensor's state and live rate).
- The native and Compose Record UIs, samples, screenshots and snapshots.

Depends on the Record layout from `record-import-redesign`.
