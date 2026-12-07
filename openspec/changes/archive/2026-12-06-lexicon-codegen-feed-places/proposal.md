# Proposal

## Why

This is the second of five feed codegen changes. The first proved that feed can be generated one lexicon at a time. This one takes the four place records: segments, the paths they lie on, dive sites, and the private segment tracks that are matched against them. Their Kotlin mirror is about 400 lines in `Records.kt`, and a large share of it is behaviour: the sport groups' length, speed and pass rules, and the segment kind and climb rules. Every lexicon change to them needs a hand edit today. The segment importer and the AppView's segment code both build on these types.

## What Changes

- **Generated list.** Add `feed.segment`, `feed.path`, `feed.diveSite` and `feed.segmentTrack` to `generated`, and delete their hand-written types:

  | Lexicon | Current Kotlin types |
  |---|---|
  | `feed.segment` | `SegmentRecord` |
  | `feed.path` | `PathRecord`, `OfficialText`, `OfficialPhoto`, `PathSection` |
  | `feed.diveSite` | `DiveSiteRecord` |
  | `feed.segmentTrack` | `SegmentTrackRecord`, `SegmentTrackData`, `SegmentTrackPiece` |

- **Names stay.** `kotlin` overrides keep `OfficialText`, `OfficialPhoto`, `PathSection` and `SegmentTrackPiece`, and the existing ones keep `SegmentTrackData` and `ActivityMedia.Image`. `feed.activity#aspectRatio` gets one naming the hand-written `AspectRatio` if the convention doesn't.
- **Constants objects generated:**
  - `SegmentSportGroup` (`segment.sport`, `path.sports[]`)
  - `SegmentKind` (`segment.kind`)
  - `SegmentClimbs` (`segment.climb`)
  - `SegmentSource` (`segment.source`, `path.source`, `diveSite.source`)
  - `PathKind` (`path.kind`)
- **Helpers become extensions**, with call sites reading the same:
  - `SegmentSportGroup`'s `snow`, `MAX_METERS`, `minMeters`, `maxSpeedMmPerS` and `passTolerance`
  - `SegmentKind`'s `of`, `isKnown`, `isRanked` and `ranked`
  - `SegmentClimbs.of`
  - limits no field states: `DiveSiteRecord`'s `MIN_RADIUS`, `DEFAULT_RADIUS` and `OSM_RADIUS`; `OfficialPhoto`'s `MAX_SIDE` and `MIME_TYPE`; `SegmentTrackRecord`'s `DATA_FIELD` and `MIME_TYPE`; `PathRecord.MAX_PIECE_CHARS`, an array item's limit
- **`PassTolerance` moves out of `SegmentSportGroup`** to a top-level class of the same name, since a generated object can't hold a hand-written nested class. Its one test follows.
- **Stay hand-written:**
  - `SegmentStatus` and `SegmentElevationSource`, which are `feed.defs` view fields and move with `feed.defs`
  - `OfficialFeatures`, no lexicon's def. Its `MAX_ON_SEGMENT` and `MAX_ON_PATH` alias the generated `MAX_FEATURES`.
- **Limits.** Limits a field states take the generated names, and callers follow:
  - `SegmentRecord.MAX_LINE_CHARS` → `MAX_LINE_LENGTH`
  - `PathRecord.MAX_PIECES` → `MAX_LINES`
  - `OfficialText.MAX_GRAPHEMES` and `MAX_LENGTH` → `MAX_TEXT_GRAPHEMES` and `MAX_TEXT_LENGTH`
  - `OfficialPhoto.MAX_BYTES` (a `Long`) → `MAX_IMAGE_SIZE` (an `Int`)
- **Generator: nullable array items.** A segment track's `alt` holds `null` for a missing sample. The lexicon allows that, because blob contents aren't validated, and the Kotlin type is `List<Int?>`. The generator can't write a nullable item type, so `lenient` on an array's items (`alt[]`) gains that meaning, with a fixture test.
- **Swift.** The iOS dive site form reads `DiveSiteRecord`'s `MIN_RADIUS` and `MAX_RADIUS` as members. `MIN_RADIUS` becomes an extension, which Swift can't see as a member. So `CreateDiveSiteState` gains `minRadius` and `maxRadius`, and both UIs read those.
- **`Nsid`.** `FEED_SEGMENT`, `FEED_PATH`, `FEED_DIVE_SITE` and `FEED_SEGMENT_TRACK` alias the generated `TYPE`s.
- **No serialized change.** No serialized form, package or class name changes, other than `PassTolerance`'s nesting. Positional calls are named by the old parameter order.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/lexicon-mirror`: adds that an override can make an array's items nullable, for values that a lexicon allows but can't declare, such as blob contents.

## Impact

- **`core/lexicon`:**
  - `Records.kt` loses about 400 lines.
  - Extensions join it, or a new `SegmentRecords.kt` beside it.
  - `lexicon-overrides.json` gains the entries.
  - `config/detekt/generated-lexicon.yml` is regenerated.
- **`tools/lexicon`:** the nullable-items override, with a fixture test.
- **Dependents:** imports, renamed limits and named arguments, in:
  - `core/data`: segments, segment tracks, dive sites, paths
  - `feature/segment/*`, `feature/divesite/*` and the segment browse
  - `app/fixtures`
  - `server/appview`: the segment, path, dive site and matcher code
  - `server/segment-importer`, which writes segments, paths, sites and official media
  
  `SegmentSportGroup` alone appears in 82 files.
- **iOS:** `CreateDiveSiteView.swift` reads the two state getters. The iOS build's stub check must stay clean.
- **No behaviour change:**
  - no lexicon JSON change beyond descriptions that take over KDoc
  - no AppView migration
  - no client data change
