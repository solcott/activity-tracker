# Design

## Context

See proposal.md for why. The design round (`.impeccable/mocks/decision/lap-tracks-details.html`, picks recorded in the place pages surface brief's Lap round) settled the three open questions and how tracks show. What the code already gives:

- **Segment kinds.** `feed.defs#segmentKind` knows `run` and `lift`. Lifts are the precedent for a kind the importer alone publishes, matched like runs but never ranked or named: `SegmentKind.isRanked` and `SegmentSportGroup.isRanked(group, kind)` in `core/lexicon` (`SegmentRecords.kt`) are the one predicate every board, name and screen asks, and `UNRANKED_GROUPS` already holds `snowmobile` (winter-trails).
- **Matching.** `SegmentMatcher.passes` calls `SegmentGeometry.passes` (`core/location`) per piece and segment; each pass is an effort keyed by its start offset. Efforts store whole seconds (`segment_efforts.elapsed_s`, `start_offset_s`) and are only deleted through `deleteEfforts`/`rewriteEfforts`. A loop segment already gives one effort per lap.
- **Boards** read `segment_board_efforts` (one row per rankable effort, with its board type and tier level), ranking `MIN(elapsed_s)` per athlete; `rankable()` asks the segment's status and kind, `rankableEffort()` consent and the speed cap. Mayors count the same rows.
- **Importer.** `LiftCandidates` turns single named ways into whole-line candidates of a kind, with ids hashed on a group key of their own; `TrailTags` and the candidate cutter never see them.
- **Sports.** `Sport.RUN` has the outdoor sub-sport `track` (maps to `run`) and `indoorTrack` (indoor, no group); `Sport.RIDE` has `bmx`. Motorsports has Motorcycle, Motocross, ATV and Overland, none mapped to a group; there is no karting or car sport.
- **Clients.** The activity page's Lifts card (`LiftRidesCard`, `ActivitySegmentsUi.kt`, and its iOS twin) groups lift efforts per lift. The place sign (`PlaceSign`, drawn by `PlaceSignView` in Compose and SwiftUI) picks a look by what's underfoot; the summit sign added a tile and a swatch.
- **Lengths.** Segments must be 200 m (ride 500 m) to 50 km, which would drop velodromes and pump tracks.

## Goals / Non-Goals

**Goals:**
- OSM's closed running tracks, cycle tracks, pump and BMX tracks and circuits become importer segments of kind `track`, with their type.
- An activity gets one effort per track: laps, best lap to the millisecond, time on the track.
- Ranked tracks (running and cycling tracks of 800 m and over) rank best laps to the tenth; every other track is recognised only, and a short track never shows a lap time.
- A `motor` group for circuits, matched by Motorcycle and two new activity types, Karting and Car track day.
- Each track has its sign, its sessions and its row in the activity's Tracks card, on Compose and iOS.

**Non-Goals:**
- Ranking short tracks from recorded laps (lap button, footpod, FIT laps): a later change with its own trust rules.
- Circuits mapped as several ways or as `type=circuit` relations; running tracks mapped only as `area=yes` outlines; motocross tracks.
- Indoor tracks (`indoor-venues`).
- Athlete-created tracks, track name proposals, segment time goals on tracks, live track laps on Record.
- FIT/GPX import of karting or car track days by file sport (FIT has no karting sport; files keep their mapped type and the athlete can change it).

## Decisions

### A third segment kind, `track`, importer-only
`track` joins `segmentKind`'s known values. A track is a closed loop (its line ends within 25 m of its start; the importer closes it exactly) drawn the way athletes go, and names its type in a new `feed.segment#trackType` (`running`, `cycling`, `pump`, `bmx`, `circuit`; open enum, unknown means not indexed). The indexer accepts a `track` only from `SEGMENT_IMPORTER_DID`, only with its type's group (running→`run`; cycling, pump, bmx→`ride`; circuit→`motor`), with a 50 m minimum in place of the group's. Duplicates are checked among tracks only, as lifts are among lifts. Name proposals are refused (`mayPropose` false), and `checkSegment` refuses `track` for athletes. Pins work as for lifts: a `duplicate` pin must name another track.
- *Alternative:* a `lapTrack: true` flag on `run` segments, rejected: every query that tells lifts apart already reads the kind, and a flag would need the same checks in every one of them.

### Ranked tracks, decided when read
`SegmentKind.isRanked` stays `run`-only; a new `SegmentTracks.isRanked(type, lengthM, rankedMeters)` in `core/lexicon` says a track is ranked when its type is `running` or `cycling` and its computed length is at least `LAP_TRACK_RANKED_METERS` (AppView env, default 800). `rankable()` becomes "active and (a run, or a ranked track)", reading the length and type from `segments` at query time, so a changed threshold applies at the next read with no rematch. `motor` joins `UNRANKED_GROUPS`. Views serve `segmentView.track` and `segmentViewBasic.track` as `#trackView { type, ranked }`, so clients never apply the threshold themselves.

### Laps on the track, one effort per activity
A new `SegmentGeometry.laps(piece, loop, corridor)` returns each lap of a piece: consecutive forward crossings of the start line (across the loop at right angles to its first stretch, as an effort's start line is), each crossing interpolated to the millisecond, the samples between them following the loop in order within the corridor (30 m) and covering it to its end. It reuses the start-line crossing and follow tests `passes` already has. For `pump` and `bmx` tracks, `SegmentGeometry.timeWithin(piece, line, corridor)` sums the time between samples both within the corridor of the line, either direction, and gives the first entry.

The matcher, for a `track` segment, merges a track's pieces into one effort: `lap_count`, `best_lap_ms` (the fastest lap under the group's speed cap; null on `pump`/`bmx`), `start_offset_s` (first lap's start, or first entry), and `elapsed_s` as time on the track (per piece, first lap's start to last lap's end, summed; for pump/bmx the time within, needing 60 s of one piece). With no lap (or under 60 s), no effort. The effort id stays deterministic (activity, segment, start offset). Elevation and line fit are recorded over the laps as for any pass.
- *Alternative:* one effort per lap with a best-lap view on top, rejected: boards, Mayors, effort lists and the activity page would all need to group laps, and 40 rows per session is the flood the proposal is about.

### Storage and the board key
A Flyway migration (the next free version when implemented; V119 and V120 are claimed by outside-verifications and climbing-crags, and water-spots takes the one after) adds `segments.track_type`, `segment_efforts.lap_count INTEGER` and `best_lap_ms BIGINT` (null for non-tracks), and `segment_board_efforts.rank_ms BIGINT NOT NULL`: `elapsed_s * 1000` for a run, `best_lap_ms` rounded down to the tenth (100 ms) for a ranked track, written by `refreshBoardEfforts` and backfilled from `elapsed_s` for existing rows. `placesOn`, `topRanks`, `boardsOf` and the keyset cursor rank by `MIN(rank_ms)` instead of `MIN(elapsed_s)`; ties to the tenth share a rank, earlier effort first, as now. The plausibility check uses `best_lap_ms` over the lap length for tracks. Mayors need no change beyond `rankable()`: a session is one effort, so it counts once.

### Serving
`effortView` gains `lapCount` and `bestLapMs` (integers). `bestLapMs` is served only for a ranked track or a `circuit`, to every viewer alike (the athlete included): a short track's GPS lap never leaves the AppView. `elapsed` on a track effort is time on the track. `best` and `rank` on a ranked track follow the best lap; on any other track they are never set, nor `notRanked`. `getSegmentEfforts` orders ranked tracks by `best_lap_ms` and other tracks newest first (`started_at` descending). `leaderboardEntry.effort` carries the lap fields, so rows show "of N laps". Every field is part of the effort, so it sits at the effort's narrowest tier through the existing `visibleTo` checks; `privacy-model.md` notes the new columns as effort data, never served apart from it.
- Old clients see track efforts as ordinary efforts in Segments (time on the track as the time, no PR). Accepted: tracks start empty and the new clients follow.

### The motor group and two new sports
`motor` joins `segmentSport` after `paddle` (search queries' `sports` `maxLength` 9→10, as winter-trails grew them). `SegmentSport` maps `motorcycle`, `karting` and `carTrackDay` to `motor`; motocross, ATV and overland stay unmapped. `karting` and `carTrackDay` join `feed.activity`'s sport known values and `SportCatalog`'s Motorsports (speed sports, no subs, after Motorcycle), with labels and icons through `SportIconNames` (the Material Symbols `sports_motorsports` helmet for Karting, which Motocross and ATV already use, and `directions_car` for Car track day, as Overland; their SF Symbol counterparts), and export to FIT's `driving` sport (`ExportMetadata`, `FitSports`). `ClubStatSport` keeps them in Other, as snowmobiling.
- *Alternative:* boards for circuits, rejected in the round: mostly private, paid venues.

### Importer: `TrackCandidates`
A new `TrackCandidates` beside `LiftCandidates` reads closed single ways by the tag rules in `segments/trail-candidates`, skipping `indoor=yes`, `area=yes`, `building` and unclosed ways, and removes those ways from the trail rules (`TrailTags` gains `isTrack` so a track way gives no trail candidate). Names fall back to the smallest named stadium, sports centre, school, college or university holding the way (point-in-polygon over closed ways and multipolygons the reader already keeps, else a new venue-area pass in `OsmReader`), plus the kind word. Direction: running and cycling oriented counterclockwise by signed area, starting at the first node; pump/bmx as drawn; circuits by `oneway`, else both ways named with "(clockwise)"/"(counterclockwise)". Ids hash a key of their own per type (`track-<type>`) with the way id and direction. Candidates carry `segmentKind = track` and `trackType`; the candidates file's format version goes up, and staging (`importer.defs#candidate`) and publish write `trackType` into the record. Surface from the way's `surface` tag goes into `trail.surface` as for trails, which picks the paved pump track's sign.

### Clients
- **Texts in Kotlin**, drawn twice: the kind labels ("Running track", "Velodrome" under the ranked length, "Cycle circuit", "Pump track", "BMX track", "Circuit"), "Motor", "Best laps", "of %d laps", "best lap", "on track", "Your sessions", the four unranked lines, the lap format to the tenth (`LapTimeFormat`: "52.8", "2:58.1"), the Tracks heading, Karting and Car track day, in the segment and detail `-api` texts; `generateIosResources` carries them.
- **Sign.** `PlaceSign` gains three looks, `TRACK_TARTAN`, `TRACK_ASPHALT` (asphalt with the kerb band in the centre line's row) and the existing park brown, picked from `track.type` and the paved share; and a `LapTile` (lap oval over the lap length, at least 52px, growing with text, read as "Lap 400 m"). The 20px track swatch for rows draws the oval in the sign's ink on its board colour. Colours come from new design tokens (`trackTartan #9C3B26`, ink `#FFF4EE`, kerb red `#C8312A` on the asphalt's white), the same in light and dark like the other signs; DESIGN.md's Place sign section gains the track signs.
- **Segment page.** `SegmentScreen` state gains the track (type, ranked) and the unranked line; the boards row hides on unranked tracks, reads "Best laps" with the lap to the tenth on ranked ones; the efforts part lists best laps (ranked) or "Your sessions" (unranked) and drops Set a time goal on tracks.
- **Leaderboard.** `SegmentLeaderboardScreen` titles "Best laps" and formats rows and the pinned gap to the tenth with "of N laps" when the segment is a ranked track.
- **Activity page.** `ActivityDetailPage` gains `tracks` (one per track effort), split from segments as lifts are; a `TrackSessionsCard` after Segments.
- **Browse.** `BrowseSport.MOTOR` after Paddle; track rows show as any segment row.
- **Record.** The live-segments loader drops `kind == track` beside lifts.
- **iOS** draws the sign looks and tile in `PlaceSignView.swift`, the sessions in `SegmentPage`, the board in `SegmentLeaderboardView`, the Tracks section on the activity page, and the Motor sport in `SegmentBrowseView`, from the Kotlin texts and getters only.

## Risks / Trade-offs

- **Many running tracks are mapped only as `area=yes` outlines or inside `leisure=pitch` without their own way.** They give nothing here; the quality report counts skipped area tracks so a later change can derive a lap line (lane 1 is 0.3 m inside the kerb).
- **GPS on a 400 m track miscounts at times** (a lap cut short by drift fails the corridor test). The corridor is the segment default (30 m), wider than a track's lanes, so drift rarely drops a lap; short tracks show no lap time, so a lost lap only lowers the count.
- **Lap timing on ranked tracks depends on 1 Hz samples.** Interpolated crossings are good to a few tenths at cycling speeds on a straight; ties to the tenth reflect that.
- **Changing the board key** touches the hottest query. `rank_ms` replaces `elapsed_s` in one indexed column (the board index moves to `(segment_uri, board, rank_ms)`), backfilled in the migration; `BoardEffortsTest` and the read-path tests guard the rewrite.
- **New activity types** reach old clients as unknown sports, which they already show as Other.
- **Shared files** with other open changes: `feed/defs.json` and `SegmentRecords.kt` (water-spots, climbing-crags edit `feed/defs.json` too), `SegmentUi.kt`, `PlaceSignView` (Compose and iOS; crags and water-spots add signs), `ActivityDetailUi`/`ActivitySegmentsUi`, `strings.xml`, Flyway numbering. Run it after the B-track changes that add signs, or rebase carefully.

## Migration Plan

Lexicon first (new known values and optional fields only), then the AppView with the migration (existing boards keep their order since `rank_ms = elapsed_s * 1000`), then the importer, then clients. Tracks appear only once the importer publishes a region, so nothing changes for athletes until then. Rollback: unpublish the importer's track records; the AppView drops their efforts with them.

## Open Questions

None left from the proposal; the round settled them. Ranking short tracks from recorded laps is a later change.
