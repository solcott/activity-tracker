# Proposal

## Why

Running tracks, velodromes, BMX and pump tracks, and raceways and karting circuits are closed laps, not point-to-point lines. A loop segment already gets one effort per lap (`segments/segment-efforts`). But a 400 m track session would produce dozens of efforts that flood the leaderboard, and GPS on a 400 m oval is too noisy to rank laps fairly. These places need their own treatment, and Motorsports has no segment sport group at all.

## What Changes

- **Import.** The importer reads closed, named `leisure=track` ways that aren't indoor or areas: `sport=running` / `athletics` (running track), `sport=cycling` (velodrome or cycle circuit), a pump-track tag (pump track), `sport=bmx` (BMX track), and `highway=raceway` or `sport=motor` / `karting` (circuit). An unnamed track takes the name of the named stadium, sports centre or school around it. Each becomes a candidate of the new segment kind `track` with its track type.
- **Lap tracks are a segment kind.** A `track` is a closed loop whose start line is also its finish, published only by the segment importer. An activity gets one effort per track: its lap count, its best lap in milliseconds and its time on the track. Leaderboards rank best laps to the tenth, so a 40-lap session is one entry.
- **Short tracks are recognised, not ranked.** Under a configured length (default 800 m, which catches running tracks and most velodromes and pump tracks) a track counts laps and time on track but has no leaderboard, Mayor, PR or lap time, because GPS can't time those laps fairly. Pump and BMX tracks, ridden every which way, record time on the track only.
- **Motorsports.** A new `motor` segment sport group holds circuits, matched by Motorcycle and two new activity types, Karting and Car track day. Circuits are recognised and show their best lap, but are never ranked: most are private, paid venues. They never mix with ride or run groups, and map browse gains a Motor sport.
- **Clients.** Each track type gets its own place sign (a running track's tartan, a circuit's asphalt with kerb, a pump track's park brown) with a lap-oval tile; the activity page lists tracks in a Tracks card after Segments, as it lists lifts.
- **Indoor tracks** (`indoor=yes`) are skipped here and left to `indoor-venues`.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/lap-tracks-*.html`; they're working material and aren't committed.

- **Surfaces:** the lap-track page (best laps, lap count), best-lap effort rows and leaderboard rows, and the lap track on the activity page (a Tracks card, as chosen), on Compose and iOS.
- **Builds on** the segment page and its boards (`SegmentUi.kt`, iOS `SegmentPage`, `SegmentLeaderboardScreen`). A short track's recognised-not-ranked state must read clearly apart from a ranked lap.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SegmentUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `segments/lap-tracks`: track segments and their types, track efforts (laps, best lap, time on track), the short-track and circuit rules, the track's page, the Tracks card on the activity page.

### Modified Capabilities
- `segments/segment-records`: the `track` kind, its length and shape rules, the `motor` sport group and the activity types that map to it.
- `segments/segment-efforts`: one effort per activity on a track, and track efforts kept out of the activity's segments section.
- `segments/segment-leaderboards`: ranked tracks rank best laps; short tracks and circuits have no board.
- `segments/segment-mayors`: ranked tracks have Mayors; other tracks don't.
- `segments/segment-page`: the boards row, the time goal and the efforts part on tracks.
- `segments/trail-candidates`: lap-track extraction.
- `segments/segment-browse`: the Motor sport.
- `record/live-segments`: Record leaves tracks out.
- `record/activity-type-picker`: Karting and Car track day under Motorsports.

## Impact

- **Lexicons:** `track` in `feed.defs#segmentKind`, `trackType` on `feed.segment`, a track view on segment views, `lapCount` and `bestLapMs` on `effortView`, `motor` in `feed.defs#segmentSport` (the search queries' `sports` grow to 10), and `karting` and `carTrackDay` in `feed.activity`'s sports.
- **AppView:** lap matching, the best-lap board key, the ranked-track rule (`LAP_TRACK_RANKED_METERS`), a Flyway migration for the effort and board columns.
- **Importer:** the track rules and their candidates.
- **Clients:** the track signs, the "Best laps" board, the Tracks card, the Motor sport in browse, the two new activity types (catalogue, icons, strings), on Compose and iOS.
- **Independent** of the site changes.
- **Settled in the design round:**
  1. Short tracks aren't ranked from recorded laps in this change; a later change may.
  2. Circuits are recognised only, never ranked.
  3. A pump or BMX track records time on the track, not laps.
