# Tasks

## 1. Matching

- [x] 1.1 Refactor `SegmentGeometry.follow` to say how a pass stopped (failed, finished, ran out of samples) and add `openPass`: the pass begun and still following the line at a piece's end, with its start time and metres along. `passes` keeps its behaviour. Verify: `./gradlew :core-location:jvmTest` with new `openPass` cases (on the line, left the corridor, finished, two laps of a loop), and `./gradlew :server-appview:test --tests "*SegmentMatcher*"` unchanged.
- [x] 1.2 Add `LiveSegmentMatcher` in `core/location`: incremental per-segment scan indexes, nearby segments by `SegmentCells`, the track cut by privacy zones and the hidden start, open and finished passes out. Verify: unit tests that a track fed one fix at a time gives the same finished passes as `passes` over the whole track, a zone hides a segment, the hidden start hides one at the start, and a 4-hour track's last fix scans only a few samples.

## 2. Loading and keeping segments

- [x] 2.1 Add Room schema 15: `live_segment_tile` and `live_segment` tables, keyed by account, with `MIGRATION_14_15` and the generated `15.json`. Verify: the migration test in `core/data` and `./gradlew :core-data:jvmTest`.
- [x] 2.2 Add `LiveSegmentStore` (session-scoped): the tiles around a position (0.05°, neighbours within 1 km), fetch through `areaSegments` for the sport group, keep proposed and active non-lift segments with the athlete's best, skip tiles fetched within a day, delete tiles over 7 days, keep what's there when a fetch fails, nothing while segment matching is off. Verify: `jvmTest` with `MockEngine`: fetch, refresh after a day, offline reuse, 8-day expiry, other account, matching off, lifts and archived left out.

## 3. Record contract and presenter

- [x] 3.1 Extend `RecordState` with `LiveSegmentsField` (current card, done rows newest first, just done) and its texts in `RecordTexts` (progress, gap, versus best, Segment done, to go). Add samples to `RecordSamples` in `:app-fixtures` (on a segment with and without a best, sheet up with done rows, segment done). Verify: `./gradlew :feature-record-api:compileKotlinJvm composeStabilityCheck` and `RecordTexts` tests.
- [x] 3.2 Presenter: load segments for the chosen sport's group from Ready, feed the track to a retained matcher off the main thread, build the card (the least distance to go), the done rows and the Segment done card (only for a pass that ended within 10 s, shown 8 s), and the map's amber highlight. Write nothing. Verify: presenter tests in `feature/record/presenter` `jvmTest`: on a segment, done, catch-up shows no card, matching off shows none, saved activity unchanged.

## 4. Record on Android, desktop and web

- [x] 4.1 Compose `RecordSheet`: the segment card at middle height (timer at the smaller size with the time-and-distance line), the Segment done card, and the Segments group at up height. Highlight on the live map in amber. Verify: `./gradlew :feature-record-ui:jvmTest` (a UI test finds the card, the group and the done card) and `ContentLoadingConformanceTest`.
- [x] 4.2 Android screenshots for the new samples, light, dark and large text. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then look at the new references.

## 5. Record on iOS

- [x] 5.1 SwiftUI `RecordView`: the same card, Segment done card and Segments group from `RecordState.segments`, with `RecordTexts`. The live map draws the highlight in the kudos colour. Verify: the iOS build (`xcodebuild … build`) and the Swift export stub check.
- [x] 5.2 iOS snapshots of the new samples on iOS 26.0, and `RecordTextTests` for the new strings. Verify: `xcodebuild test` for `RecordSnapshotTests` and `RecordTextTests`.

## 6. Finish

- [x] 6.1 `./gradlew check` and the iOS tests pass. `scripts/check-public-safety.sh` passes.
- [x] 6.2 Finish review of the new states against `record-states.html` 11–13 (`impeccable-finish-reviewer`), the fixes it asks for, and DESIGN.md's Record entry updated for live segments.
