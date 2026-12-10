# Proposal

## Why

Summits and cols are what hikers, mountain runners, ski tourers, mountaineers and road cyclists collect. OpenStreetMap maps them well worldwide, and a GPS track already says whether someone reached one, so athletes get summit logs with no new effort on their part. It's the highest-value, lowest-effort idea from the 2026-12-10 map-imports exploration.

## What Changes

- **Import.** `extract-sites` also reads named `natural=peak` and `natural=volcano` nodes, with `ele` in whole metres when tagged, as `summit` sites. It reads named `mountain_pass=yes` nodes and named `natural=saddle` nodes on a highway or path as `pass` sites. In the US, the public-domain USGS GNIS summits fill in peaks OSM lacks, under the existing duplicate rule. Prominence isn't in OSM, so peaks are not filtered by it (open question 1).
- **Visits by closest approach.** A Hike, Run, Ski tour, Snowshoe, Mountaineering or Walk activity visits a summit when its usable segment track comes within a kind-specific distance of the summit, 30 m by default. A Ride (and Run, Hike) visits a pass when its track passes within 30 m of the pass node. One visit per site per activity. Only the athlete's own track counts, and only while their segment matching is on, as for dives.
- **Privacy.** A visit is visible only at the narrowest of the activity's visibility and its Map category's. A summit inside the athlete's privacy zone gets no visible visit (open question 2).
- **Pages.** A summit or pass page uses the place sign with an elevation figure, the viewer's visits, the regulars, and "first this year" among visits the viewer may see. An activity's page lists the summits and passes it visited.
- **Not in this change:** peak lists (14ers, Munros, Hundred Highest), badges and prominence.

## Capabilities

### New Capabilities
- `sites/summits`: summit and pass sites, how they are imported (OSM and GNIS), the closest-approach visit rule, and their page and activity-page rows.

### Modified Capabilities
- `dive-sites/site-import`: extraction gains the peak and pass rules, and the GNIS source with its licence and attribution.
- `feed/activity-page-layout`: an activity shows the summits and passes it visited.

## Impact

- **Importer:** `ExtractSites` and `OsmData` site rules, a GNIS reader, and region presets that opt in.
- **AppView:** closest-approach matching over segment tracks (spatial index on site centres), and visit recompute when a track or site changes.
- **Clients:** the summit sign look, the summit/pass list on the activity page, and fixtures.
- **Depends on** `generic-sites`.
- **Open questions:**
  1. Should unnamed peaks, or peaks under a minimum `ele`, be skipped to limit volume?
  2. Should visits inside privacy zones be hidden, or does the existing privacy-zone trim of the track already cover them?
  3. Do passes count only along a road/path the track follows, or at any approach?
