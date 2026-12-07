# Design

## Context

The first two feed changes generated feed's small records and its places one lexicon at a time. Neither changed a serialized form, and the drift check found every difference. The places change added `lenient` on an array's items path for blob arrays with gaps, and said `activityStreams` would need it. The pattern carries over:
- `kotlin`, `constants`, `union`, `names` and `lenient` overrides
- helpers as extensions beside the types
- `Nsid` aliasing `TYPE`
- named arguments mapped by the old parameter order

What the survey of the seven activity lexicons found:

- **Hand-written mirror.** All of it is in `app/Records.kt`, about 1,300 lines, apart from the media union in `ActivityMedia.kt`:
  - `activity`: `ActivityRecord` and its defs `combined`, `channelSource`, `dive`, `diveGas`, `diveTank`, `skiRun`, `sensor`, `image`, `aspectRatio`
  - `activityDetails`: one record
  - `activityStreams`: the record, `streamData`, and its event defs `gasSwitch`, `diveAlert`, `tankPressure`, `lap`, `length`, `set`, `leg`, `gearChange`
  - `activityTrack`, `activitySource`: one record each
  - `activityDevices`: the record and `device`
  - `activityZones`: the record, `trainingLoad` and `zoneSnapshot`
- **Existing overrides** carry over unchanged:
  - `long` on the speeds, temperatures, lengths and durations (`activity`, `#dive`, `#diveTank`, `#skiRun`, `activityDetails`, `activitySource.size`, `#device.operatingTime`)
  - `lenient` on `activitySource.file`, `activityStreams.data` and `activityTrack.track`: null only in the outbox, until the blob is uploaded
  - `default` on `#combined.sources`
  - `kotlin` on `#image` → `ActivityMedia.Image`
- **Names the convention doesn't give:**

  | Def | Convention | Kotlin today |
  |---|---|---|
  | `activity#combined` | `Combined` | `CombinedActivity` |
  | `activity#dive` | `Dive` | `ActivityDive` |
  | `activity#diveGas`, `#diveTank` | `DiveGas`, `DiveTank` | `ActivityDiveGas`, `ActivityDiveTank` |
  | `activity#sensor` | `Sensor` | `ActivitySensor` |
  | `activityDevices#device` | `Device` | `ActivityDevice` |
  | `activityStreams#streamData` | `StreamData` | `ActivityStreamData` |
  | `activityStreams#set` | `Set` | `WorkoutSet` |

  The rest match: `ChannelSource`, `SkiRun`, `AspectRatio`, `GasSwitch`, `DiveAlert`, `TankPressure`, `Lap`, `Length`, `Leg`, `GearChange`, `TrainingLoad`, `ZoneSnapshot`.
- **The media union.** `activity.media[]` is an open union of `#image`, held as the hand-written sealed `ActivityMedia` with companion `MAX = 10`. A generated union has no companion. `ActivityMedia.MAX` has no use outside `core/lexicon`. `ActivityMedia.Image.MAX_BYTES` (a `Long`) has one.
- **Open enums.** Sixteen constants objects, each matching its field's `knownValues` exactly, except one:

  | Fields | Object |
  |---|---|
  | `activity.sport`, `#leg.sport` | `Sport` |
  | `activity.subSport`, `#leg.subSport` | `SubSport` |
  | `activity.cardPreview` | `CardPreview` |
  | `#channelSource.channel` | `CombinedChannel` |
  | `#sensor.kind` | `SensorType` |
  | `#dive.waterType`, `#dive.decoModel` | `WaterType`, `DecoModel` |
  | `activityStreams.channels[]` | `StreamChannel` |
  | `#diveAlert.kind` | `DiveAlertKind` |
  | `#lap.intensity`, `#lap.trigger` | `LapIntensity`, `LapTrigger` |
  | `#length.stroke` | `SwimStroke` |
  | `activitySource.format` | `SourceFormat` |
  | `#device.role`, `.connection`, `.battery` | `DeviceRole`, `DeviceConnection`, `DeviceBattery` |

  `CombinedChannel` lists only the record-level channels today. The lexicon's `channelSource.channel` also lists the eight stream channels a combination takes from a member, so the generated object gains them. The constant names that the convention spells differently (`en13319`, `zhl16c`, `vpmBGfs`, `ppO2`, `smO2`, `n2Load`, `eBike…`) are for the drift check to list, and each gets a `names` override. `Sport` and `SubSport` group their constants under section comments, and the generated objects don't keep the grouping.
- **Nullable items.** Every integer channel of `ActivityStreamData` except `time` is `List<Int?>?`, 36 in all, and `TankPressure.pressure` is too: a missing sample is `null`. The lexicon allows it because a blob's contents aren't validated. `lenient` on each `x[]` path declares it.
- **Limits:**

  | Hand-written | Generated | Uses outside `core/lexicon` |
  |---|---|---|
  | `ActivityStreamsRecord.MAX_DATA_BYTES` (`Long`) | `MAX_DATA_SIZE` (`Int`) | 10 across the three blob sizes |
  | `ActivitySourceRecord.MAX_FILE_BYTES` (`Long`) | `MAX_FILE_SIZE` (`Int`) | |
  | `ActivityMedia.Image.MAX_BYTES` (`Long`) | `MAX_IMAGE_SIZE` (`Int`) | |
  | `ActivityMedia.MAX` | `ActivityRecord.MAX_MEDIA` | 0 |
  | `ActivitySensor.MAX` | `ActivityRecord.MAX_SENSORS` | 0 |
  | `ZoneSnapshot.MAX_ZONES` | `MAX_LOWS` | several |
  | `TrainingLoad.MAX_STAMINA` | `MAX_STAMINA_START`, `_END`, `_MIN` | several |
  | `ActivityDiveGas.MAX_PERCENT` | `MAX_OXYGEN`, `MAX_HELIUM` | several |
  | `ActivityDevice.MAX_NAME`, `MAX_IDENTIFIER`, `MAX_PERCENT` | per field (`MAX_MANUFACTURER_LENGTH`, …) | several |

  Every other limit already has the generated name: `ActivityRecord`'s `MAX_TITLE_GRAPHEMES`, `MAX_DESCRIPTION_GRAPHEMES`, `MAX_CARD_PREVIEW_LENGTH`, `MAX_GEAR` and `MAX_UTC_OFFSET`, `CombinedActivity.MAX_MEMBERS`, `ActivityDive`'s `MAX_GASES`, `MAX_TANKS` and `MAX_SITE_LENGTH`, `ActivityStreamsRecord.MAX_CHANNELS`, `ActivityDevicesRecord.MAX_DEVICES`, `DiveAlert.MAX_KIND_LENGTH`, and `TrainingLoad`'s `MAX_EXERCISE_LOAD` and `MAX_SWEAT_LOSS`. `ActivityRecord`'s `MAX_PREVIEW` and `MIN_UTC_OFFSET` are no field's limit (no `MIN_*` is generated).
- **Helpers on the types:**
  - `ActivityRecord.Companion`'s text rules: `BYTES_PER_GRAPHEME`, `textLength`, `textFits`, `clampText`, `publishedTitle`, `publishedDescription`. Twelve files call them.
  - `CombinedActivity.sourcesOf(channel)` (a member) and `MIN_MEMBERS`
  - `ActivityStreamData.channels` (a member property listing the channels present) and `INT_CHANNELS`, a list of the nested class `IntChannel` that code treating channels alike iterates. `IntChannel` is named only inside `core/lexicon`; callers outside it read `INT_CHANNELS`, which `core/data` does in five places.
  - `TrainingLoad.isEmpty`
  - `ActivityDevice`'s `ANT_DEVICE_NUMBERS` and `ANT_TRANSMISSION_TYPES` ranges
  - the blob constants: `ActivityStreamsRecord.MIME_TYPE`, `ActivitySourceRecord`'s `FILE_FIELD` and `MIME_TYPE`, `ActivityTrackRecord.TRACK_FIELD`
- **Field order.** Required fields come first in every hand-written class already, except the three blob records: `file`, `data` and `track` are required in the lexicon but `lenient`, and are last today. They move into the required group. Optional fields of `ActivityRecord`, `ActivityDetailsRecord`, `ActivityDive`, `Lap` and `ActivityDevice` move too. The pre-change constructors at `37af61d8` give the old orders.
- **Swift.** No Swift file reads these types' helpers or limits. The iOS app reads activity fields through contracts and `ActivityCardContent`, so the build only needs to confirm that the stub check is clean.

## Goals / Non-Goals

**Goals:**
- Generate the seven lexicons with no change to any serialized form, and keep every class name except `IntChannel`'s nesting.
- Keep streams with missing samples decoding exactly as today.
- Keep every Kotlin call site's spelling, with an import added, except the renamed limits.
- Keep the iOS app building, with the stub check clean.

**Non-Goals:**
- `feed.defs` and the queries. Later changes take them. `ActivityMediaView` moves with `feed.defs`.
- Changing any lexicon's schema, or any limit's value.
- A generator change: the places change already gave everything this one needs.
- Splitting `Sport` into groups again. Its section comments become each value's description, read with the lexicon.

## Decisions

1. **Seven `generated` entries,** one per lexicon. `Overrides.isGenerated` matches a whole NSID segment (`nsid == it || nsid.startsWith("$it.")`), so `app.activitytracker.feed.activity` doesn't take `feed.activityDetails`, and each lexicon needs its own entry.
2. **Names by override,** from the table above. The drift check's report is the list; any name it reports that the table misses gets one too.
3. **The media union by a `union` override** naming `ActivityMedia`, with `#image`'s existing `kotlin` override as its member. The union's `Unknown` member and its serializer become generated, which the `dev/lexicon-mirror` requirement "Generated types keep the serialized form" already holds them to.
   - Its limit moves to the record (`ActivityRecord.MAX_MEDIA`), as the new requirement says, and `ActivitySensor.MAX` follows the same rule to `ActivityRecord.MAX_SENSORS`.
   - *Alternative:* a hand-written `ActivityMedia.MAX` extension. Rejected: a generated union has no companion to extend, and the record already states the limit.
4. **Constants overrides** for the sixteen objects, with `names` overrides for the constants the drift check reports. `CombinedChannel` takes the lexicon's full list, so it gains the stream channels. Nothing reads `CombinedChannel.all` today, so the extra values change no behaviour.
5. **`lenient` on the 37 items paths** (`streamData.<channel>[]` for each integer channel, and `tankPressure.pressure[]`). The overrides file grows by 37 entries, each giving the same reason. The drift check would report each missing one, since the generated items would be non-null.
6. **Helpers become extensions** in a new `app/ActivityRecords.kt`, so `Records.kt` keeps only `BskyBlockRecord` and the invite extensions:
   - `ActivityRecord.Companion`'s text rules, `MAX_PREVIEW` and `MIN_UTC_OFFSET`
   - `CombinedActivity.sourcesOf` (a member becoming an extension function, called the same) and `CombinedActivity.Companion.MIN_MEMBERS`
   - `ActivityStreamData.channels` (an extension property) and `ActivityStreamData.Companion.INT_CHANNELS`
   - `TrainingLoad.isEmpty` and `TrainingLoad.Companion.MAX_STAMINA`, aliasing `MAX_STAMINA_START`
   - `ZoneSnapshot.Companion.MAX_ZONES`, aliasing `MAX_LOWS`
   - `ActivityDiveGas.Companion.MAX_PERCENT`, aliasing `MAX_OXYGEN`
   - `ActivityDevice.Companion`'s `MAX_NAME`, `MAX_IDENTIFIER` and `MAX_PERCENT` (each aliasing the generated limit of a field it covers) and the two ANT ranges
   - the blob constants (`MIME_TYPE`s, `FILE_FIELD`, `TRACK_FIELD`)
   
   An alias keeps callers' spelling where the hand-written name says more than a field's (`MAX_ZONES` over `MAX_LOWS`). Where only one caller reads a limit, the implementer may switch it to the generated name instead; either way the value doesn't change.
7. **`IntChannel` becomes top-level** in `ActivityRecords.kt`, the same class under the same name, as the new requirement says. `ActivityStreamsSerializationTest` and `INT_CHANNELS` itself name it; nothing outside `core/lexicon` does.
   - *Alternative:* keep `ActivityStreamData` hand-written. Rejected: it is the largest def here, and the one whose channels change most often.
8. **Renamed limits take the generated names** (the table). The three blob sizes become `Int`, so callers comparing a `Long` size compare against them widened. The values don't change.
9. **Named arguments by the old order,** as before. `ActivityRecord` has about 50 parameters and many test builders. Most of those calls already name their arguments, since `ActivityRecord` has four required parameters before its optional ones. Positional calls to `ActivityStreamData`, `Lap` and `ActivityDive` are the risk. A swap between two `List<Int?>?` channels, or two `Int?` lap figures, would still compile, so the naming script maps strictly by the pre-change order (`git show 37af61d8:…/Records.kt`), never by the new one. Any call whose meaning the new order would have changed goes in the commit message.
10. **KDoc into descriptions.** The hand-written types carry the units and meanings the lexicon mostly also states. What the lexicon lacks moves into its descriptions: notably the meanings of sports and sub-sports and the units of each stream channel. Then `lintLexicons` runs. This changes no schema.

## Risks / Trade-offs

- **Stored and synced data.**
  - **Risk:** activities, their details, streams, tracks, sources, devices and zones are records in every athlete's repo and tier spaces. The AppView indexes them, the outbox replays them, and streams and tracks are blobs that every client decodes. A changed serialized form would break all of it.
  - **Mitigation:** serial names and `$type`s don't change. These tests keep their round trips and run in `check`: `ActivityStreamsSerializationTest`, the activity, media and dive serialization tests in `core/lexicon`, `core/activityfile`'s import tests, `core/data`'s outbox and combine tests, and the AppView's index and view tests. A test decodes a streams blob with a `null` in an integer channel and in a tank's `pressure`, and encodes it back unchanged.
- **The media union.**
  - **Risk:** the generated union could encode an `Unknown` member differently from the hand-written one.
  - **Mitigation:** both use `OpenUnionSerializer`, and the existing unknown-member round-trip test on `ActivityRecord.media` stays.
- **Positional swaps that still compile.**
  - **Risk:** a positional call to a type whose parameters reorder, between two of the same type, changes meaning silently.
  - **Mitigation:** detekt's `NameGeneratedLexiconArguments` finds every such call. The naming script maps each by the old order, which was correct before the change. Then `check` and the serialization tests run.
- **The size of the change.**
  - **Risk:** about 300 files change, most only by an import. A review can miss a real change among them.
  - **Mitigation:** commit by concern, as before: generation and overrides; the extensions file; imports alone; renamed limits; named arguments; docs. The import-only commit is mechanical and reviewed by its diffstat.
- **`CombinedChannel` gains values.**
  - **Risk:** code iterating `CombinedChannel.all` would start treating stream channels as record channels.
  - **Mitigation:** nothing reads `CombinedChannel.all` today. A later reader that wants the record channels alone filters them where it reads them.
- **Swift export.**
  - **Risk:** a contract signature that names one of these types could be generated as a stub after the change.
  - **Mitigation:** the class names don't change, and the stub check runs in the iOS build.
