# Proposal

## Why

Running tracks, velodromes, BMX and pump tracks, and raceways and karting circuits are closed laps, not point-to-point lines. A loop segment already gets one effort per lap (`segments/segment-efforts`). But a 400 m track session would produce dozens of efforts that flood the leaderboard, and GPS on a 400 m oval is too noisy to rank laps fairly. These places need their own treatment, and Motorsports has no segment sport group at all.

## What Changes

- **Import.** The importer reads closed `leisure=track` ways with `sport=running` / `athletics` (track), `sport=cycling` (velodrome), `sport=bmx` or a pump-track tag (pump track), and `highway=raceway` / `sport=motor` / `karting` (circuit). Each becomes a lap-track candidate with its lap length.
- **Lap tracks are a segment type.** A lap track keeps one effort per activity, its best lap, with the lap count and total time in the effort. Leaderboards rank best laps, so a 40-lap session is one entry.
- **Short tracks are recognised, not ranked.** Under a configured length (default 800 m, which catches running tracks and most velodromes and pump tracks), a track is recognised for the activity (laps counted, a "Track" badge, a link to the place) but gets no leaderboard, because GPS can't time those laps fairly. Laps from a lap button or a dive/footpod file could be ranked later (open question 1).
- **Motorsports.** A new `motor` segment sport group covers circuit laps from Motorsports activities. Circuits never mix with ride or run groups.
- **Indoor tracks** (`indoor=yes`) are skipped here and left to `indoor-venues`.

## Capabilities

### New Capabilities
- `segments/lap-tracks`: lap-track candidates, best-lap efforts, the short-track recognition rule and the lap-track page.

### Modified Capabilities
- `segments/segment-efforts`: one best-lap effort per activity on a lap track.
- `segments/segment-leaderboards`: lap tracks rank best laps, and short tracks have no board.
- `segments/segment-groups`: the `motor` group.
- `segments/trail-candidates`: lap-track extraction.

## Impact

- **Lexicons:** a segment type or flag for lap tracks, lap fields on an effort, and `motor` in `SegmentSportGroup`.
- **AppView:** effort matching for laps and the leaderboard rule.
- **Importer:** track rules.
- **Clients:** lap-track page and effort rows, plus the activity badge.
- **Independent** of the site changes.
- **Open questions:**
  1. Can short tracks ever be ranked, from recorded laps instead of GPS?
  2. Many circuits and karting tracks are private, paid venues. Should circuits have boards at all, or recognition only?
  3. Should a pump track's "lap" be the loop, or should it be treated as time on the track?
