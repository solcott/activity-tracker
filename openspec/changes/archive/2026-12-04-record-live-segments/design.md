# Design

## Context

Record is a full-screen map with a figures sheet at three heights (`record/record-screen-layout`). Its contract is `RecordState` in `feature/record/api`, drawn by Compose `RecordUi`/`RecordSheet` and by SwiftUI `RecordView`. `RecordPresenter` reads `ActivityRecorder`'s `track` (every `LocationSample` so far) and `lastFix`.

The AppView times efforts in `SegmentMatcher.replaceEfforts`. It runs `SegmentGeometry.passes` over each piece of the uploaded segment track: the track cut by the athlete's privacy zones and hidden ends, and split at recording gaps. It uses each segment's resampled reference line and `SegmentSportGroup.passTolerance(group, kind)`. `SegmentGeometry`, `SegmentCells` and `SegmentSport`/`SegmentSportGroup` are already in common code (`core/location`, `core/lexicon`), so the phone can run the very same pass detection.

`searchSegments` takes a box and sport groups and serves `segmentView.viewer.best`, the viewer's own fastest effort as the AppView may show it to them. `SegmentRepository.areaSegments` already pages a box with a cap. `SegmentPrefsRepository` holds the matching choice, and `PrivacyZones` the athlete's zones.

The open questions were put to the user on 2026-12-04, who answered:
- no "segment coming up" line;
- compare only with your own best;
- keep fetched segments on the device for 7 days;
- show results in the app only, with nothing in the background.

## Goals / Non-Goals

**Goals:**
- Show the segment you're on (progress, elapsed, gap to your best), the segments done on this ride, and a short Segment done card. Their times agree with the AppView's to the second.
- Work without signal for areas loaded in the last 7 days.
- Cost little battery: no extra GPS, no background work, matching only over new samples.

**Non-Goals:**
- A coming-up line, a list of what's next, leader's or Mayor's times (user decision).
- Notifications, a Live Activity or a lock-screen result (user decision).
- Any effort, rank or leaderboard on the phone. The AppView stays their only source (`segments/segment-efforts`).
- New AppView queries or lexicon changes.
- Desktop and web, which don't record.

## Decisions

**1. Matching shares the AppView's geometry, with one new entry point for an unfinished pass.**
- A finished segment is a `SegmentGeometry.passes` result, with the same tolerance, over the same kind of pieces, so its time is the AppView's rule.
- For the segment you're on, `SegmentGeometry` gains `openPass(piece, ref, …)`: the pass that has begun and is still following the line when the piece ends, with its start time and how far along the line it has reached.
- `follow` already walks a pass. It is refactored to say how it stopped: failed, finished, or ran out of samples. `passes` keeps its behaviour, which the server's `SegmentMatcherTest` and `SegmentGeometryTest` guard.
- Considered and rejected: a simpler "near the line" live matcher. It would disagree with the posted effort at exactly the moments athletes notice (starts and finishes), and it would be a second set of rules to keep in step.

**2. A live matcher is incremental and pure (`LiveSegmentMatcher` in `core/location`).**
- It holds, per loaded segment, the index from which its passes can still change. It advances that index past each finished pass. With no open pass and the last sample outside the start circle, it moves the index to the last sample.
- Each new fix scans only from there, so the cost per fix doesn't grow with the ride. It looks only at segments whose cells (`SegmentCells`) are within 1 km of the last fix.
- Its output is `LiveSegments`: the open passes (segment, start time, metres along) and the finished ones (segment, start, end), from which the presenter builds state.
- It runs on `Dispatchers.Default`, inside the presenter (decision 5).

**3. The track is cut the way the segment track will be, as far as is knowable mid-ride.**
- Privacy zones cut it (`TrackMath.trimPieces` with the zones `PrivacyZones.current` holds), so a segment through a zone is never live (spec: Through a privacy zone).
- The hidden start (`hideEndsMeters`) is cut from the start.
- The hidden end can't be known until the athlete stops. A segment finished within that distance of where the ride ends shows live but won't be an effort. This is accepted and is rare: hidden ends are a few hundred metres, around home.
- `RouteBreaks` splits a published route at long gaps measured against the whole ride's gap limit. That isn't known mid-ride either, so live matching doesn't split. A long dropout in the middle of a segment can therefore differ, also accepted.
- Without zones known (never read, offline), nothing is cut.

**4. Segments are fetched by tile and kept in Room for 7 days (`LiveSegmentStore` in `core/data`, schema 15).**
- **Tiles:** 0.05° tiles (about 5.5 km). The tile the athlete is in is loaded, plus any neighbour within 1 km of them. That gives at least 1 km of cover in every direction for the spec.
- **Fetching:** each tile is fetched with `searchSegments` over its box for the sport group, through `areaSegments`, capped at 200.
- **What is kept:** what the AppView would match (proposed or active, not lifts). Each segment keeps its URI, current name, precision-6 line, kind, length and the athlete's best elapsed seconds.
- **Tables:** `live_segment_tile` (account, group, tile, fetchedAt) and `live_segment` (account, group, tile, uri, name, line, kind, lengthMeters, bestSeconds). A segment crossing two tiles is stored in both and deduplicated by URI when read.
- **Refresh and expiry:** a tile fetched within a day isn't fetched again. Tiles older than 7 days are deleted with their segments on each load. A failed fetch keeps what's there.
- **Accounts:** rows are keyed by account DID, so another account on the device never reads them, and they expire like any others.
- Considered and rejected: memory only for this recording. The user chose the 7-day cache so trailheads without signal work, and so a recovered recording keeps its segments.

**5. Matching lives in the presenter, so it's in-app only.**
- `RecordPresenter` collects the loaded segments for the sport's group and the recorder's `track`. It feeds new samples to a `rememberRetained` matcher.
- With Record gone from composition (screen off on iOS, another screen on top), nothing runs.
- On return, the matcher catches up from its indexes. A fresh one (process death, recovery) rescans the whole track once, so the Segments group is complete (spec: Recovered recording).
- The Segment done card shows only for a pass that ended within 10 s of the presenter seeing it, for 8 s. Catch-up never shows one (spec: Screen off).
- **Battery:** no extra location requests, no wake-ups. Matching runs per fix over a few nearby segments. Fetching is at most a request per new tile a day.

**6. Gap to your best mid-segment is a distance-scaled estimate.**
- We have only the best's total time, not its splits. Fetching splits would need the effort's stream, a query per segment and the activity's Pace category.
- So the gap at d metres along a segment of length L is `elapsed − best × d / L`. At the finish it's exact: the live time minus the best.
- The card labels it "vs your best" like the mockup. The spec says "estimated by distance".

**7. Contract.**
- `RecordState` gains `segments: LiveSegmentsField`, an `@Immutable` holder:
  - `current: LiveSegmentCard?` (name, metres along, length, elapsed seconds, gap seconds or null, metres to go);
  - `done: ImmutableList<DoneSegmentRow>` (key, name, seconds, versus best or null), newest first;
  - `justDone: DoneSegmentRow?`.
- The map's highlight is the current segment's line, passed as `RouteMap.of(…, highlight = …)` at precision 5 and drawn amber, as an activity's selected segment is. The route's fixed key keeps the map from reframing.
- Text comes from `RecordTexts` (for example "1.2 of 2.0 km", "12 s faster than your best", "Segment done"), so both UIs agree. Numbers use the athlete's units.

**8. Layout (from `record-states.html` 11–13, without the coming-up line).**
- **Middle height:**
  - On a segment, the timer shrinks to the 44 size with "Time · 26.1 km" under it, and the segment card takes the figures' place: name, "1.2 of 2.0 km", a progress bar, and two Stat Blocks, elapsed and vs your best (or "to go" without a best).
  - A just-done segment shows the Segment done card above the timer, at the 44 size over its plain label, in place of the segment card and the figures. The card leads with the segment's time, the name beside it, and the comparison muted under them.
- **Up height:** a Segments heading (outside, above what it names) over the live card, then a card of rows for done segments: name over "Done · 18 s faster than your best", with the time trailing.
- **Down height:** unchanged.
- **Colour:** the progress bar uses the theme's progress colour (violet, as the mockup has it). The map stretch is amber. Status text is ink.
- **Platforms:** Compose in `RecordSheet` through `ui/adaptive`, SwiftUI in `RecordView` with `Design/` pieces.

## Risks / Trade-offs

- **[A live time differs from the posted effort]** → The same pass code. The phone has full-precision times where the segment track has whole seconds, so the rounding differs by at most a second (spec: give or take a second). The hidden end and route breaks (decision 3) are the known exceptions.
- **[Many segments in dense networks]** → The cap of 200 per tile, cell filtering and incremental scans keep a fix's work small. A matcher test bounds work over a 4-hour track.
- **[Stale bests]** → A best is as of the tile's fetch (at most a day old online). A faster effort uploaded since shows after the next refresh. Live results never update bests (spec: Live results stay on the phone).
- **[Room growth]** → Lines only, 7-day expiry, per account. A busy area is a few hundred KB.
- **[The matching choice unknown offline]** → `SegmentPrefsRepository.current` is read from the network. Offline with nothing read yet, Record shows no segments, which is the safe side of the spec.

## Migration Plan

- Room 14 → 15 adds the two tables (`MIGRATION_14_15`), with `15.json` generated. No lexicon, AppView or server change.
- A recording in progress when the app updates starts matching with the next composition of Record.

## Open Questions

None. The user settled the open ones on 2026-12-04.
