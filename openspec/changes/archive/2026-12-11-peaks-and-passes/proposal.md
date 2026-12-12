# Proposal

## Why

Summits and cols are what hikers, mountain runners, ski tourers, mountaineers and road cyclists collect. OpenStreetMap maps them well worldwide, and a GPS track already says whether someone reached one, so athletes get summit logs with no new effort on their part. It's the highest-value, lowest-effort idea from the 2026-12-10 map-imports exploration.

## What Changes

- **Import.** `extract-sites` also reads named `natural=peak` and `natural=volcano` nodes, with `ele` in whole metres when tagged, as `summit` sites. It reads named `mountain_pass=yes` nodes and named `natural=saddle` nodes on a highway or path as `pass` sites. In the US, the public-domain USGS GNIS summits fill in peaks OSM lacks, under the existing duplicate rule. Only named peaks are imported; prominence isn't in OSM, so peaks aren't filtered by it.
- **Visits by closest approach.** A Hike, Run, Ski tour, Snowshoe, Mountaineering or Walk activity visits a summit when its usable segment track comes within a kind-specific distance of the summit, 30 m by default. A pass is visited the same way, at any approach within its radius, whatever road or path the track used. One visit per site per activity. Only the athlete's own track counts, and only while their segment matching is on, as for dives.
- **Privacy.** A visit is visible only at the narrowest of the activity's visibility and its Map category's. A summit inside the athlete's privacy zone gets no visit, because segment tracks reach the AppView with the zones already cut out.
- **Pages.** A summit or pass page uses a granite place sign whose elevation tile stands where a trail sign's rating tile does, then the viewer's own summit log (Your summits: how many times, first, latest, first this year), the Regulars and the visits. An activity's page lists the summits and passes it reached, in order, with how long in.
- **Not in this change:** peak lists (14ers, Munros, Hundred Highest), badges and prominence.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/peaks-and-passes-*.html`; they're working material and aren't committed.

- **Surfaces:** the summit and pass page (its sign with the elevation figure, the viewer's visits, Regulars and "first this year"), and the summits and passes row on the activity page, on Compose and iOS.
- **Builds on** `SiteScreen` (`feature/site/ui/.../SiteUi.kt`, iOS `SitePage`) and the activity page (`ActivityDetailUi.kt`, iOS `ActivityPage`). The sign is one of the place-sign family the trailhead place pages started (park brown for a trail, navy with the diver-down flag for a dive site): the first site-kind round to run settles how a kind's sign differs, and later site-kind changes extend it rather than start again.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SiteUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `sites/summits`: summit and pass sites, how they are imported (OSM and GNIS), the closest-approach visit rule, and their page and activity-page rows.

### Modified Capabilities
- `sites/site-kinds`: `summit` and `pass` become known kinds, the record gains an optional elevation, and the page takes the granite sign for them.
- `sites/site-import`: extraction gains the peak and pass rules, and the GNIS source with its licence and attribution.
- `feed/activity-page-layout`: an activity shows the summits and passes it visited.

## Impact

- **Importer:** `ExtractSites` and `OsmData` site rules, a GNIS reader, and region presets that opt in.
- **AppView:** closest-approach matching over segment tracks (spatial index on site centres), and visit recompute when a track or site changes.
- **Clients:** the summit sign look, the summit/pass list on the activity page, and fixtures.
- **Depends on** `generic-sites`.
- **Settled in the design round (2026-12-11):** named peaks only; passes count at any approach within their radius; privacy zones are already covered by the trimmed segment tracks; Your summits leads the page; the sign is granite with an elevation tile (direction C).
