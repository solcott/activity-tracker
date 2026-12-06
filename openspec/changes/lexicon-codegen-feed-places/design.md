# Design

## Context

`lexicon-codegen-feed-small-records` generated 13 feed lexicons one file at a time, with the rest of `feed` still hand-written. The drift check passed for both halves with no generator change. The pattern carries over:
- `kotlin`, `constants`, `union` and `default` overrides
- helpers as extensions beside the types
- `Nsid` aliasing `TYPE`
- named arguments mapped by the old parameter order

What the survey of the four place lexicons found:

- **Hand-written mirror.** All of it is in `app/Records.kt`, about 400 lines:
  - `SegmentTrackRecord`, `SegmentTrackData`, `SegmentTrackPiece`
  - `SegmentSportGroup`, with `PassTolerance` nested in it
  - `SegmentClimbs`, `SegmentKind`, `SegmentStatus`, `SegmentElevationSource`, `SegmentSource`
  - `SegmentRecord`, `OfficialFeatures`, `PathKind`, `PathRecord`, `OfficialText`, `OfficialPhoto`, `PathSection`, `DiveSiteRecord`
- **Existing overrides** carry over:
  - `segmentTrack.data` is `lenient`: null only in the outbox, until the blob is uploaded
  - `segmentTrack#piece.t[]` is `long`
  - `segmentTrack#trackData` is named `SegmentTrackData`
- **Refs out:**
  - external: `com.atproto.repo.strongRef`
  - hand-written feed: `feed.defs#trailAttributes` (`TrailAttributes`, the convention's name) and `feed.activity#aspectRatio` (`AspectRatio`, in `ActivityMedia.kt`)
- **Open enums:**

  | Fields | Kotlin today |
  |---|---|
  | `segment.sport`, `path.sports[]` | `SegmentSportGroup`, plus `snow`, `MAX_METERS`, `minMeters`, `maxSpeedMmPerS`, `passTolerance` and nested `PassTolerance` |
  | `segment.kind` | `SegmentKind`, plus `of`, `isKnown`, `isRanked` and `ranked` |
  | `segment.climb` | `SegmentClimbs`, plus `of` |
  | `segment.source`, `path.source`, `diveSite.source` | `SegmentSource` |
  | `path.kind` | `PathKind` |

  `SegmentStatus` and `SegmentElevationSource` are values of `feed.defs` view fields, not of these lexicons.
- **Limits:**

  | Hand-written | Generated | Uses |
  |---|---|---|
  | `SegmentRecord.MAX_LINE_CHARS` | `MAX_LINE_LENGTH` | 6 |
  | `PathRecord.MAX_PIECES` | `MAX_LINES` | 8 |
  | `PathRecord.MAX_PIECE_CHARS` | none (an item's limit) | 2 |
  | `OfficialText.MAX_GRAPHEMES`, `MAX_LENGTH` | `MAX_TEXT_GRAPHEMES`, `MAX_TEXT_LENGTH` | 5 |
  | `OfficialPhoto.MAX_BYTES` (`Long`) | `MAX_IMAGE_SIZE` (`Int`) | 4 |
  | `OfficialFeatures.MAX_ON_SEGMENT`, `MAX_ON_PATH` | `SegmentRecord.MAX_FEATURES`, `PathRecord.MAX_FEATURES` | 5 |
  | `OfficialFeatures.MAX_LENGTH` | none (an item's limit) | 2 |
  | `DiveSiteRecord.MIN_RADIUS` | none (no `MIN_*` is generated) | 2 |
  | `DiveSiteRecord.MAX_RADIUS` | the same name | 8 |

  `DEFAULT_RADIUS`, `OSM_RADIUS`, `OfficialPhoto.MAX_SIDE`, both `MIME_TYPE`s and `SegmentTrackRecord.DATA_FIELD` are no field's limit.
- **Nullable items.** `SegmentTrackPiece.alt` is `List<Int?>?`: a missing altitude sample is `null`, which the lexicon's description allows because a blob's contents aren't validated. `SegmentTrackEncoding` writes nulls. The generator writes items non-null and has no override for this, so a generated `alt` would fail to decode real tracks.
- **Field order.** Required fields already come first in each record, but optional fields move:
  - `SegmentRecord`: `kind, attribution, oneWay, climb, trail, derivedFrom, features`, where today's order is `derivedFrom, attribution, kind, …`
  - `PathRecord`: `trail` moves ahead of `regions` and `sections`
  - `DiveSiteRecord`: `attribution` moves ahead of `derivedFrom`
- **Swift.** `CreateDiveSiteView.swift` reads `DiveSiteRecord.Companion.shared.MIN_RADIUS` and `MAX_RADIUS` for its slider's range. No Swift file names the other types.

## Goals / Non-Goals

**Goals:**
- Generate the four lexicons with no change to any serialized form, and keep every class name except `PassTolerance`'s nesting.
- Keep segment tracks with missing altitude samples decoding exactly as today.
- Keep every Kotlin call site's spelling, with an import added, except the renamed limits and `PassTolerance`.
- Keep the iOS app building, with the stub check clean.

**Non-Goals:**
- The activity records, `feed.defs` and the queries. Later changes take them. `SegmentStatus` and `SegmentElevationSource` move with `feed.defs`.
- Changing any segment rule's values: lengths, speed caps, pass tolerances, radii.
- Generating `OfficialFeatures` or `SegmentSport`, which are no lexicon's defs.

## Decisions

1. **Four `generated` entries**, one per lexicon, as in the first feed change.
2. **Names by override:**
   - `path#officialText` → `OfficialText`
   - `path#officialPhoto` → `OfficialPhoto`
   - `path#section` → `PathSection`
   - `segmentTrack#piece` → `SegmentTrackPiece`
   - `feed.activity#aspectRatio` → `AspectRatio`, if the drift check reports the convention's name differs
   
   The drift check's report is the list.
3. **Nullable array items through `lenient` on the items path** (`segmentTrack#piece.alt[]`). Today `lenient` means "the lexicon requires it, the Kotlin is nullable". On an items path it means the same thing one level down: the lexicon's items are non-null, the Kotlin items are nullable.
   - The generator makes the element type nullable.
   - The drift check counts the override as used, so it isn't reported stale.
   - A fixture test in `GeneratorTest` covers it.
   - *Alternative:* keep `segmentTrack` hand-written. Rejected: it would leave one lexicon behind for one field, and the generic need (blob arrays with gaps) will recur in `activityStreams`.
   - *Alternative:* a `type` override naming a hand-written `List<Int?>`. Rejected: `type` names a class for a copy, not a parameterised type.
4. **Constants overrides** for the five objects in the table. `SegmentSource` is shared by three fields, as `ModStatus` is. Per-value KDoc (backcountry vs lift-served skiing, run vs lift) moves into each field's description.
5. **Helpers become extensions** in a new `app/SegmentRecords.kt`, so `Records.kt` keeps only the activity records:
   - `SegmentSportGroup`'s `snow`, `MAX_METERS`, `minMeters`, `maxSpeedMmPerS` and `passTolerance`, with their private constants
   - `SegmentKind`'s `of`, `isKnown`, `isRanked` and `ranked`
   - `SegmentClimbs.of`
   - companion extensions: `DiveSiteRecord.Companion`'s `MIN_RADIUS`, `DEFAULT_RADIUS` and `OSM_RADIUS`; `OfficialPhoto.Companion`'s `MAX_SIDE` and `MIME_TYPE`; `SegmentTrackRecord.Companion`'s `DATA_FIELD` and `MIME_TYPE`; `PathRecord.Companion.MAX_PIECE_CHARS`
   
   `SegmentStatus`, `SegmentElevationSource` and `OfficialFeatures` move there unchanged. `OfficialFeatures.MAX_ON_SEGMENT` and `MAX_ON_PATH` alias the generated `MAX_FEATURES`, so their callers don't change.
6. **`PassTolerance` becomes top-level** in `SegmentRecords.kt`, the same data class under the same name. Callers name it `PassTolerance` instead of `SegmentSportGroup.PassTolerance`: one test and the extension.
   - *Alternative:* a `SegmentSportGroup.PassTolerance` typealias. Rejected: Kotlin has no nested typealias on an object it doesn't own.
7. **Renamed limits take the generated names** (the table). `OfficialPhoto.MAX_IMAGE_SIZE` is an `Int`, so callers comparing a `Long` size compare against it widened. The values don't change.
8. **Swift reads the radius range from the state.** `CreateDiveSiteState` gains `val minRadius: Int` and `val maxRadius: Int`, getters returning the record's limits. `CreateDiveSiteView.swift` and the Compose UI read them, and the Swift slider no longer names `DiveSiteRecord`. This follows the `dev/lexicon-mirror` requirement that helpers Swift reads stay reachable from Swift.
   - *Alternative:* a `DiveSiteTexts` function. Rejected: the range is a condition both UIs need, which this repo puts on the `State`.
9. **Named arguments by the old order**, as before (`git show <pre-change commit>:<file>`). The optional-field moves in `SegmentRecord`, `PathRecord` and `DiveSiteRecord` are where a positional call could change meaning. Most of those swaps change the argument's type and stop compiling. Any call whose meaning changed goes in the commit message.

## Risks / Trade-offs

- **Stored and synced data.**
  - **Risk:** segments, paths and sites are public records in thousands of repos, the importer's included. Segment tracks are private blobs the AppView decodes. A changed serialized form would break matching or indexing.
  - **Mitigation:** serial names and `$type`s don't change. These tests keep their round trips and run in `check`: the existing segment, path and dive site tests, `SegmentTrackEncoding`'s tests, the AppView's matcher and index tests, and the importer's publish tests. A test decodes a track whose `alt` holds a `null`.
- **The generator change.**
  - **Risk:** `lenient` on an items path could change a field that already uses `lenient`.
  - **Mitigation:** only items paths (`x[]`) take the new meaning, and the fixture test pins both meanings.
- **Rule extensions.**
  - **Risk:** `SegmentSportGroup`'s rules (lengths, speed caps, tolerances) move files.
  - **Mitigation:** `SegmentSportTest` and the AppView's leaderboard tests hold their values. The move changes no number.
- **Swift export.**
  - **Risk:** the two new getters must export.
  - **Mitigation:** they are plain `Int` getters on an exported contract, and the stub check runs in the iOS build.
