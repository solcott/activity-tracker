# Tasks

## 1. Generate the seven lexicons

- [x] 1.1 Add `feed.activity`, `feed.activityDetails`, `feed.activityStreams`, `feed.activityTrack`, `feed.activitySource`, `feed.activityDevices` and `feed.activityZones` to `generated`. Run `generateLexiconModels` and the drift check.
- [x] 1.2 Add `kotlin` overrides:
  - `activity#combined` → `CombinedActivity`
  - `activity#dive`, `#diveGas`, `#diveTank` → `ActivityDive`, `ActivityDiveGas`, `ActivityDiveTank`
  - `activity#sensor` → `ActivitySensor`
  - `activityDevices#device` → `ActivityDevice`
  - `activityStreams#streamData` → `ActivityStreamData`
  - `activityStreams#set` → `WorkoutSet`
  
  Add any other name the drift check reports.
- [x] 1.3 Add a `union` override naming `activity.media[]`'s union `ActivityMedia`, keeping `#image` → `ActivityMedia.Image`.
- [x] 1.4 Add `constants` overrides for the sixteen objects in the design's table (`Sport`, `SubSport`, `CardPreview`, `CombinedChannel`, `SensorType`, `WaterType`, `DecoModel`, `StreamChannel`, `DiveAlertKind`, `LapIntensity`, `LapTrigger`, `SwimStroke`, `SourceFormat`, `DeviceRole`, `DeviceConnection`, `DeviceBattery`), with `#leg.sport` and `#leg.subSport` sharing `Sport` and `SubSport`. Add a `names` override for each constant name the drift check reports.
- [x] 1.5 Add `lenient` on `activityStreams#streamData.<channel>[]` for each of the 36 integer channels other than `time`, and on `activityStreams#tankPressure.pressure[]`.

## 2. Replace the hand-written mirror

- [x] 2.1 Delete the seven lexicons' types and the sixteen constants objects from `Records.kt`, leaving `BskyBlockRecord` and the invite extensions. Trim `ActivityMedia.kt` to `ActivityMediaView`.
- [x] 2.2 Create `app/ActivityRecords.kt` holding:
  - `ActivityRecord.Companion`'s `MAX_PREVIEW`, `MIN_UTC_OFFSET`, `BYTES_PER_GRAPHEME`, `textLength`, `textFits`, `clampText`, `publishedTitle` and `publishedDescription`
  - `CombinedActivity.sourcesOf` and `CombinedActivity.Companion.MIN_MEMBERS`
  - `ActivityStreamData.channels` and `ActivityStreamData.Companion.INT_CHANNELS`, with `IntChannel` top level under the same name
  - `TrainingLoad.isEmpty` and `MAX_STAMINA`; `ZoneSnapshot.MAX_ZONES` aliasing `MAX_LOWS`; `ActivityDiveGas.MAX_PERCENT`
  - `ActivityDevice`'s `MAX_NAME`, `MAX_IDENTIFIER`, `MAX_PERCENT`, `ANT_DEVICE_NUMBERS` and `ANT_TRANSMISSION_TYPES`
  - the blob constants: `ActivityStreamsRecord.MIME_TYPE`, `ActivitySourceRecord`'s `FILE_FIELD` and `MIME_TYPE`, `ActivityTrackRecord.TRACK_FIELD`
- [x] 2.3 Point `Nsid`'s seven `FEED_ACTIVITY*` constants at the generated `TYPE`s.
- [x] 2.4 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions, notably the sports' and sub-sports' meanings and each stream channel's unit. Run `lintLexicons`.
- [x] 2.5 Remove overrides the drift check reports as stale until `:core-lexicon:jvmTest` passes.
- [x] 2.6 Add a test that decodes a streams blob holding a `null` in an integer channel and in a tank's `pressure`, and encodes it back unchanged. Point `ActivityStreamsSerializationTest` at the top-level `IntChannel`.

## 3. Dependents

- [x] 3.1 Add the extension imports across `core/data`, `core/activityfile`, `app/common`, `app/fixtures`, the features and `server/appview`.
- [x] 3.2 Rename the limits at their call sites:
  - `ActivityStreamsRecord.MAX_DATA_BYTES` → `MAX_DATA_SIZE`
  - `ActivitySourceRecord.MAX_FILE_BYTES` → `MAX_FILE_SIZE`
  - `ActivityMedia.Image.MAX_BYTES` → `MAX_IMAGE_SIZE`
  - `ActivityMedia.MAX` → `ActivityRecord.MAX_MEDIA`, and `ActivitySensor.MAX` → `ActivityRecord.MAX_SENSORS`
  
  Widen the three sizes where they are compared with a `Long`.
- [x] 3.3 Name the arguments of every positional call to the new types that detekt reports, mapping each by the pre-change parameter order (`git show 37af61d8:core/lexicon/src/commonMain/kotlin/io/github/solcott/activitytracker/lexicon/app/Records.kt`). Record any call whose meaning the new order would have changed.
- [x] 3.4 Extend `GeneratedNsidTest`'s feed record test to the seven records.

## 4. Docs and verification

- [x] 4.1 Update the generated-lexicon list in `.agents/rules/lexicons.md` and `AGENTS.md`, add `app/ActivityRecords.kt` to the helper files `lexicons.md` names, and say where a nested class and a union's limit go.
- [x] 4.2 Run `:core-lexicon:generateLexiconDetektTypes`, then `./gradlew check`. Fix what fails.
- [x] 4.3 Run the iOS `xcodebuild` build and confirm the stub check is clean.
