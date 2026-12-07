# Proposal

## Why

This is the third of five feed codegen changes. The first two generated feed's small records and its places one lexicon at a time, with no change to any serialized form. This one takes the activity itself and the six records that hang off it: details, streams, track, source file, devices and zones. Their mirror is most of what's left of `Records.kt`, about 1,300 lines, and is the most-used part of the lexicon module: `ActivityRecord` appears in 163 files outside it and `Sport` in 234. Every new activity field (a FIT figure, a dive value, a stream channel) needs a hand edit to the record, its details twin and often the streams today, and the drift check is all that catches a slip.

## What Changes

- **Generated list.** Add the seven lexicons to `generated`, and delete their hand-written types:

  | Lexicon | Current Kotlin types |
  |---|---|
  | `feed.activity` | `ActivityRecord`, `CombinedActivity`, `ChannelSource`, `ActivityDive`, `ActivityDiveGas`, `ActivityDiveTank`, `SkiRun`, `ActivitySensor`, `ActivityMedia` (the union), `ActivityMedia.Image`, `AspectRatio` |
  | `feed.activityDetails` | `ActivityDetailsRecord` |
  | `feed.activityStreams` | `ActivityStreamsRecord`, `ActivityStreamData`, `GasSwitch`, `DiveAlert`, `TankPressure`, `Lap`, `Length`, `WorkoutSet`, `Leg`, `GearChange` |
  | `feed.activityTrack` | `ActivityTrackRecord` |
  | `feed.activitySource` | `ActivitySourceRecord` |
  | `feed.activityDevices` | `ActivityDevicesRecord`, `ActivityDevice` |
  | `feed.activityZones` | `ActivityZonesRecord`, `TrainingLoad`, `ZoneSnapshot` |

- **Names stay.** `kotlin` overrides keep every class name the convention doesn't give: `CombinedActivity`, `ActivityDive`, `ActivityDiveGas`, `ActivityDiveTank`, `ActivitySensor`, `ActivityDevice`, `ActivityStreamData` and `WorkoutSet`. The existing `#image` → `ActivityMedia.Image` override carries over, and a `union` override keeps the media union named `ActivityMedia`.
- **Constants objects generated** from the lexicons' known values, under their current names: `Sport`, `SubSport`, `CardPreview`, `CombinedChannel`, `SensorType`, `WaterType`, `DecoModel`, `StreamChannel`, `DiveAlertKind`, `LapIntensity`, `LapTrigger`, `SwimStroke`, `SourceFormat`, `DeviceRole`, `DeviceConnection` and `DeviceBattery`. `CombinedChannel` gains the stream channels the lexicon already lists for `channelSource.channel`.
- **Nullable stream samples.** Each integer channel of `activityStreams#streamData` (all but `time`) and `tankPressure.pressure` holds `null` for a missing sample. The places change's `lenient` on an items path declares that, so no generator change is needed.
- **Helpers become extensions,** in a new `app/ActivityRecords.kt`, with call sites reading the same:
  - `ActivityRecord`'s text rules (`textLength`, `textFits`, `clampText`, `publishedTitle`, `publishedDescription`, `BYTES_PER_GRAPHEME`) and `MAX_PREVIEW` and `MIN_UTC_OFFSET`
  - `CombinedActivity.sourcesOf` and `MIN_MEMBERS`
  - the blob fields and types: `ActivityTrackRecord.TRACK_FIELD`, `ActivitySourceRecord.FILE_FIELD`, and the `MIME_TYPE`s of streams and source files
  - `ActivityDevice`'s `MAX_NAME`, `MAX_IDENTIFIER`, `MAX_PERCENT`, `ANT_DEVICE_NUMBERS` and `ANT_TRANSMISSION_TYPES`
  - `ActivityDiveGas.MAX_PERCENT`, `TrainingLoad.isEmpty` and `MAX_STAMINA`, and `ZoneSnapshot.MAX_ZONES` (aliasing the generated `MAX_LOWS`)
  - `ActivityStreamData.channels` and `INT_CHANNELS`
- **`IntChannel` moves out of `ActivityStreamData`** to a top-level class of the same name, as `PassTolerance` did. A generated class can't hold a hand-written nested class. Only `core/lexicon` names it.
- **`ActivityMediaView` stays hand-written:** it is a `feed.defs` view and moves with `feed.defs`. `ActivityMedia.kt` keeps only it.
- **Limits.** Limits a field states take the generated names, and callers follow:
  - `ActivityStreamsRecord.MAX_DATA_BYTES` → `MAX_DATA_SIZE`, and `ActivitySourceRecord.MAX_FILE_BYTES` → `MAX_FILE_SIZE`, both `Long` → `Int`
  - `ActivityMedia.Image.MAX_BYTES` (a `Long`) → `MAX_IMAGE_SIZE` (an `Int`)
  - `ActivityMedia.MAX` → `ActivityRecord.MAX_MEDIA`, and `ActivitySensor.MAX` → `ActivityRecord.MAX_SENSORS`, since a generated union has no companion and an array's limit belongs to the record holding it
- **`Nsid`.** The seven `FEED_ACTIVITY*` constants alias the generated `TYPE`s.
- **No serialized change.** No serialized form, package or class name changes, other than `IntChannel`'s nesting. Positional calls are named by the old parameter order. In particular, `ActivitySourceRecord.file`, `ActivityStreamsRecord.data` and `ActivityTrackRecord.track` stay nullable through their existing `lenient` overrides, and they move into the constructors' required group.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/lexicon-mirror`: adds where what a generated type can't hold goes. A class nested in a hand-written type moves to top level under its name, and a limit held on a generated union is read from the record whose field holds the union.

## Impact

- **`core/lexicon`:**
  - `Records.kt` loses about 1,300 lines and keeps only `BskyBlockRecord` and the invite extensions.
  - `ActivityMedia.kt` keeps only `ActivityMediaView`.
  - A new `ActivityRecords.kt` holds the extensions and `IntChannel`.
  - `lexicon-overrides.json` gains the entries.
  - `config/detekt/generated-lexicon.yml` is regenerated.
  - The lexicon JSON takes over KDoc it doesn't already say, notably each sport, sub-sport and stream channel's meaning, with no schema change.
- **Dependents:** imports, renamed limits and named arguments, mostly in:
  - `core/data` (about 110 files)
  - `core/activityfile`, `app/common`, `feature/record`, `app/fixtures`, `feature/settings`
  - `server/appview` (28 files)
  
  The constructors with the most positional calls are `ActivityRecord`, `ActivityStreamData`, `Lap` and `ActivityDive`.
- **iOS:** no Swift file names these types' helpers. The iOS build's stub check must stay clean.
- **No behaviour change:**
  - no lexicon schema change
  - no AppView migration
  - no client data change
  - no generator change
