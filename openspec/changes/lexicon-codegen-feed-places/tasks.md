# Tasks

## 1. Generator: nullable array items

- [x] 1.1 Make `lenient` on an array's items path (`x[]`) write the element type nullable in `Generator`, and count it as used in `MirrorCheck`. Document the meaning on `FieldOverride.lenient`.
- [x] 1.2 Add a `GeneratorTest` fixture with an integer array whose items are `lenient`, asserting `List<Int?>` and a round trip of a `null` item. Assert that an array without the override stays non-null.

## 2. Generate the four lexicons

- [x] 2.1 Add `feed.segment`, `feed.path`, `feed.diveSite` and `feed.segmentTrack` to `generated`. Run `generateLexiconModels` and the drift check.
- [x] 2.2 Add `kotlin` overrides: `path#officialText` → `OfficialText`, `path#officialPhoto` → `OfficialPhoto`, `path#section` → `PathSection`, `segmentTrack#piece` → `SegmentTrackPiece`, and `feed.activity#aspectRatio` → `AspectRatio` if reported. Add any other name the drift check reports.
- [x] 2.3 Add `constants` overrides:
  - `segment.sport` and `path.sports[]` → `SegmentSportGroup`
  - `segment.kind` → `SegmentKind`
  - `segment.climb` → `SegmentClimbs`
  - `segment.source`, `path.source` and `diveSite.source` → `SegmentSource`
  - `path.kind` → `PathKind`
- [x] 2.4 Add `lenient` on `segmentTrack#piece.alt[]`.

## 3. Replace the hand-written mirror

- [x] 3.1 Delete the four lexicons' types and the five constants objects from `Records.kt`.
- [x] 3.2 Create `app/SegmentRecords.kt` holding:
  - the `SegmentSportGroup`, `SegmentKind` and `SegmentClimbs` extensions
  - the companion extensions: `DiveSiteRecord`'s `MIN_RADIUS`, `DEFAULT_RADIUS` and `OSM_RADIUS`; `OfficialPhoto`'s `MAX_SIDE` and `MIME_TYPE`; `SegmentTrackRecord`'s `DATA_FIELD` and `MIME_TYPE`; `PathRecord.MAX_PIECE_CHARS`
  - top-level `PassTolerance`
  - `SegmentStatus`, `SegmentElevationSource` and `OfficialFeatures` moved unchanged, with `MAX_ON_SEGMENT` and `MAX_ON_PATH` aliasing the generated `MAX_FEATURES`
- [x] 3.3 Point `Nsid`'s `FEED_SEGMENT`, `FEED_PATH`, `FEED_DIVE_SITE` and `FEED_SEGMENT_TRACK` at the generated `TYPE`s.
- [x] 3.4 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions, notably the per-value meanings of the sport groups, kinds and climbs. Run `lintLexicons`.
- [x] 3.5 Remove overrides the drift check reports as stale until `:core-lexicon:jvmTest` passes.
- [x] 3.6 Add a test that decodes a segment track piece whose `alt` holds a `null`, and encodes it back unchanged.

## 4. Dependents

- [x] 4.1 Add the extension imports across `core/data`, `feature/segment/*`, `feature/divesite/*`, `app/fixtures`, `server/appview` and `server/segment-importer`.
- [x] 4.2 Rename the limits at their call sites:
  - `SegmentRecord.MAX_LINE_CHARS` → `MAX_LINE_LENGTH`
  - `PathRecord.MAX_PIECES` → `MAX_LINES`
  - `OfficialText.MAX_GRAPHEMES` and `MAX_LENGTH` → `MAX_TEXT_GRAPHEMES` and `MAX_TEXT_LENGTH`
  - `OfficialPhoto.MAX_BYTES` → `MAX_IMAGE_SIZE`, widened where compared with a `Long`
  
  Rename `SegmentSportGroup.PassTolerance` → `PassTolerance`.
- [x] 4.3 Name the arguments of every positional call to the new types that detekt reports, mapping each by the pre-change parameter order. Record any call whose meaning the new order would have changed.
- [x] 4.4 Add `minRadius` and `maxRadius` to `CreateDiveSiteState`, with a test. Switch `CreateDiveSiteView.swift`'s slider and the Compose UI to them.
- [x] 4.5 Extend `GeneratedNsidTest`'s feed record test to the four records.

## 5. Docs and verification

- [x] 5.1 Update the generated-lexicon list in `.agents/rules/lexicons.md` and `AGENTS.md`, and describe `lenient` on an items path in `lexicons.md`.
- [x] 5.2 Run `:core-lexicon:generateLexiconDetektTypes` and `:tools-lexicon:test`, then `./gradlew check`. Fix what fails.
- [x] 5.3 Run the iOS `xcodebuild` build and confirm the stub check is clean.
