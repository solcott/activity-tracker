# Design

## Context

See proposal.md for why. What this builds on:

- **Trails are paths.** The importer publishes each trail as a `feed.path` (kind `trail` or `road`) with segments along it, and `route=canoe` relations already become `paddle` trails (`segments/trail-candidates`). The Trail page (`PathUi.kt`, iOS `PathPage`) is a map with a sheet headed by the place sign, then the one Conditions card (official status, then reports), the official photo and description, "Along the way", Trail details, the groups and the credit.
- **`feed.path#sections` is taken.** It names the folds of a trail family on the Trail page (`segments/segment-paths`), so a river section can't be called a "section" in code. It is a path of the new kind **`river`**; people see the word "Section".
- **nearby-amenities has shipped** (`places/amenities`). Amenities are AppView reference data the importer loads per region with `importer.putAmenities`/`finishAmenities`; the kind is an open enum the AppView refuses at load when it doesn't know it; `AmenityTags.RULES` in `OsmData.kt` is a data table; `getPlaceAmenities` returns those along a line with `along` and `off`. The V128 `amenities` table keys rows by (dataset, OSM key, kind) and keeps details as JSON, so new kinds and details need no migration.
- **Outside polling exists.** `OfficialStatusPoller` reads land managers' ArcGIS layers through `Outbound.http` (the AppView's client for configured endpoints, naming the AppView in `User-Agent`), with a per-dataset interval, back-off on failure and "a stale feed shows no status". Gauges follow the same shape.
- **Whitewater activities match nothing today:** `SegmentSport.of(WHITEWATER)` is null; kayak, canoe and SUP map to `paddle`.
- **Flyway:** V127 (venues) and V128 (amenities) are on `web-shell-next`; add-race-organizers holds V129. This change takes **V130**, renumbered by whoever merges if the order changes.
- **Design direction** is chosen and recorded (place pages brief and map browse brief, "Whitewater round"; sketch `.impeccable/mocks/decision/whitewater-sections-details.html`): 1A the water sign with current lines and a class tile, 2A the flow leading Conditions, 3B a Rapids card before Along the way, 4B class and today's flow word on browse rows, 5A class discs and downstream chevrons.

## Goals / Non-Goals

**Goals:**
- A whitewater section imports as a downstream-only paddle path with its class, rapids, access points and gauge, and opens as the chosen Trail page.
- One AppView worker reads public USGS gauges on a schedule, keeps a day of readings and serves the latest with its trend; no viewer's request ever reaches USGS.
- Whitewater activities get paddle efforts.

**Non-Goals:**
- Flow on segment pages, the activity page or the feed; flow history charts (2B was not chosen).
- Runnable ranges from stewards or paddlers' reports; American Whitewater data; non-US gauges.
- A class filter on map browse; rapids as pages, boards or anything athletes create.
- Hazards (`whitewater=hazard`), play spots, and gauges read from OSM tags (see Decisions).

## Decisions

### A river section is a path of kind `river`
`feed.defs#pathKind` gains `river`: a whitewater section, open to `paddle` alone, run downstream. The AppView already skips a path kind it doesn't know, so it must ship knowing `river` before the importer publishes one. Alternatives: a `trail` with a whitewater flag (every client check "is this a section?" would read attributes; the sign, browse word and Rapids card all key off it) or a new record type (a second copy of every path rule). The kind is the smallest switch the clients already branch on (`trail` vs `road`).

Older clients that don't know `river` treat an unknown path kind as a trail today (the kind is an open enum in the Kotlin mirror), so a section shows as a paddle trail there.

### The class is two trail attributes
`feed.defs#trailAttributes` gains `whitewaterClass` and `whitewaterHardest`, integers 1 to 6 (lexicons have no floats and the scale has six classes; plus and minus are dropped). The importer reads `whitewater:section_grade` (Roman or Arabic numerals, with an optional `+`/`-`, or a range such as `II-III`): the class is its lower bound; the hardest is the highest of the grade's upper bound, the section's own `whitewater:rapid_grade` and the grades of the rapids kept along it, kept only when above the class. Anything unparsable is ignored, as other attributes are. Clients write "Class III (IV)" from them in Kotlin (`RiverTexts` in `:app-common-api`), and the sign's tile reads "III" over "(IV)". Being trail attributes, they also show in Trail details and on segments that lie on the section.

### Importing sections
- **Candidates:** `whitewater=section` ways and relations become trails for `paddle` only, of kind `river`, named by `name`, else `whitewater:section_name`; unnamed ones are skipped (as other trails without names are). A relation's member ways are joined in order as `route=canoe` relations are.
- **Downstream:** each joined line is oriented to run with the water: by the direction of the `waterway=river|stream|canal` ways it follows (the most length agreeing), else, when the terrain profile clearly descends one way (`segments/segment-direction`'s net-change rule), downhill. A line the importer can't orient is published both ways as any paddle trail and gets no `river` kind. Segments on a `river` path are one-way in its direction, and their way is worded "Downstream only".
- **Overlap with canoe routes:** a `route=canoe` relation along the same water stays its own trail; where both make segment candidates over the same stretch, the existing duplicate rules of `segments/segment-candidates` choose, as for any two overlapping trails.

### What OSM actually tags (checked 2026-12-15)
Counted with `osmium tags-filter` over Geofabrik's Idaho extract of 2026-12-15 and with taginfo's worldwide counts the same day:

| Tag | Idaho | Worldwide (nodes / ways / relations) |
|---|---|---|
| `whitewater=section` | 0 | 0 / 23 / 0 |
| `type=route` + `route=whitewater` | 0 | 0 / 1 / 19 |
| `whitewater:section_name` | 0 | 5 / 396 / 0, 395 of them on `waterway` ways |
| `whitewater:section_grade` | 0 | 32 / 2,320 / 3, 2,282 on `waterway` ways |
| `whitewater=put_in` | 2 | 1,051 / 8 / 0 |
| `whitewater=egress` | 0 | 827 / 7 / 0 |
| `whitewater=put_in;egress` | 2 | 1,477 / 47 / 0 (also `put_in_out` 59, `put-in;egress` 10) |
| `whitewater=portage_way` | 0 | 0 / 439 / 0 (`whitewater=portage`: none) |
| `whitewater=rapid` | 0 | 32 / 15 / 0 (also `whitewater=rapids`: 3 / 66 / 0) |

Grades seen on `whitewater:section_grade`, most common first: `1`, `2`, `3`, `4`, `0`, `5`, `2+`, `3+`, `1-2`, `2-`, `2 (3)`, `X`, `2-3`, `1+`, `4-5`, `6`, `3-4`, `4+`, `3 (5)`, `B`, `II+`; on `whitewater:rapid_grade`: `3`, `2`, `4`, `II`, `1`, `II+`, `X`, `V`, `5`, `VI`. Arabic numerals far outnumber Roman ones.

What this changes (a departure from the plan, recorded here and in the trail-candidates and amenities deltas):
- **Sections.** `whitewater=section` is rare and sections are never relations of it; most are `waterway` ways carrying `whitewater:section_name` (and usually a grade), and a few are `route=whitewater` relations, which the OSM wiki's scheme describes. So the importer also reads a `type=route` + `route=whitewater` relation as a section, and a `waterway=river|stream|canal` way with `whitewater:section_name` as a section way named by it (never by `name`, which there is the river's). Adjacent ways with the same section name join as one section, as named trail ways do. A waterway way with a grade and no section name is not a section: its name is the whole river's.
- **Grades.** A parenthesised harder grade (`2 (3)`, `3 (5)`, `4(5)`) reads as the class and a hardest rapid, like a range's upper bound. `0`, `X`, `B` and other letters give no class.
- **Access and rapids.** `put_in_out` and `put-in;egress` read as `putInEgress`, and `whitewater=rapids` as `rapid`. `whitewater=portage` (no uses) stays in the rule table as planned.
- **Counts.** Idaho alone has no section, rapid, egress or portage to test against, so every kind is covered by worldwide counts and by the synthetic extract of the end-to-end check (8.4), not by one US region.

### Rapids and access are amenities
They are OSM points along the river, loaded, kept and replaced per region like amenities, so they reuse the whole amenity path (load, along-line query, discs, selection) rather than a second table and query. New `amenityKind` values and their `AmenityTags.RULES` rows:

| Kind | OSM | Shown as |
|---|---|---|
| `putIn` | `whitewater=put_in`, without `egress` among its values | Put-in |
| `egress` | `whitewater=egress`, without `put_in` | Take-out |
| `putInEgress` | `whitewater=put_in` with `egress` among its values (`put_in;egress`) | Put-in and take-out |
| `portage` | `whitewater=portage_way` (a way, at its centroid) and `whitewater=portage` | Portage |
| `rapid` | `whitewater=rapid` (nodes, and ways at their centroid) | the class tile, "Rapid" |

The `needs`/`unless` columns already express the put-in/egress split, so a `put_in;egress` node is one row, not two. `amenityDetails` gains `whitewaterClass` (1-6, from `whitewater:rapid_grade` on a rapid) and `about` (OSM `description`, at most 200 graphemes; not `description`, which Swift export drops). Names fall back to `whitewater:rapid_name` for a rapid.

**Reach.** The importer keeps the five kinds only within 500 m of a `paddle` candidate or path (not near bike trails along a river). The AppView returns them along a path or segment only when it is open to `paddle`: rapids and portages within 150 m of the line, put-ins and take-outs within 150 m or within 300 m of either end, as trailheads. `getPlaceAmenities` keeps its 200 cap; the client splits rapids into the Rapids card and the rest into Along the way.

**Order of shipping.** The AppView refuses unknown kinds at `putAmenities`, so the AppView release that knows the five kinds ships before the importer sends them, and the `river` kind before the importer publishes river paths. The segment-import skill says so.

### Gauges: the AppView polls USGS
Settles open question 1. Clients don't call USGS: a viewer's page view must not tell an outside service what they're looking at, the wasm web app would need USGS's CORS, and every client would multiply USGS's load. The AppView fetches on its own schedule and serves the latest reading in the path view.

- **Source:** USGS's Water Data OGC API on `api.waterdata.usgs.gov` (its `latest-continuous` collection for discharge, parameter `00060`, and `monitoring-locations` for the gauge's name). The legacy `waterservices.usgs.gov` Instantaneous Values service is being decommissioned in early 2027, so it isn't used. The base URL is configuration (`USGS_WATER_URL`, defaulting to `https://api.waterdata.usgs.gov/ogcapi/v1`) so tests and the local end-to-end check point it at a stub; an optional `USGS_API_KEY` (api.data.gov key, sent as `X-Api-Key`) raises the rate limit in production. The exact request is confirmed against USGS's docs as the worker's first task.
- **Requests (checked 2026-12-15 against the API and its docs at `api.waterdata.usgs.gov/docs/ogcapi/`):** v1 is current (`/ogcapi/v1/`). Latest discharge, many gauges at once: `GET {USGS_WATER_URL}/collections/latest-continuous/items?f=json&monitoring_location_id=USGS-09163500,USGS-09180000&parameter_code=00060&properties=monitoring_location_id,time,value,unit_of_measure&skipGeometry=true&limit=1000` (a comma list of ids works, though the docs don't show one). Names: `GET {USGS_WATER_URL}/collections/monitoring-locations/items?f=json&id=<ids>&properties=monitoring_location_name&skipGeometry=true&limit=1000`. Both answer a GeoJSON `FeatureCollection`; each latest-continuous feature's `properties` hold `monitoring_location_id`, `time` (ISO 8601 with offset) and `value` (a string, cfs when `unit_of_measure` is `ft^3/s`); a location may list more than one discharge series, so the latest `time` wins; an id with no discharge is simply absent. A location's name is `properties.monitoring_location_name`, its id the feature's `id`. Paging is a `links` entry with `rel: next` (offset), present whenever a page is full; with batches of 50 and `limit=1000` a page is never full, so one request a batch. Pages hold up to 50,000 records. The docs give no numbers for the rate limits: a key (`X-Api-Key` header or `api_key` query) "means you can make more requests per hour", a limit hit answers 429, and `X-RateLimit-Limit`/`X-RateLimit-Remaining` headers report them (none came back on unkeyed requests). Fixtures: `server/appview/src/test/resources/usgs/`.
- **Client:** `Outbound.http`, the configured-endpoint client, since the host is fixed configuration, not learned from a record; it names the AppView in `User-Agent`.
- **Schedule and limits:** `GaugePoller`, a worker beside `OfficialStatusPoller`, polls the gauges linked to indexed `river` paths every 15 minutes (USGS posts readings every 15 to 60 minutes), asking for many gauges per request (batches of 50 ids), one request at a time with a 2-second pause between them. A failure or a 429 keeps the last readings and backs off, doubling up to 4 intervals and honouring `Retry-After`. A gauge's name is fetched when first seen and refreshed daily. No path, no gauge: nothing is polled without an indexed section linking it.
- **Stored (V130):** `river_gauges` (USGS site id such as `USGS-09180000`, its name, when the name was read, next poll, failures, last success) and `river_gauge_readings` (site, observed time, flow in litres per second as an integer), pruned to the last 24 hours. The path index keeps each `river` path's gauge and runnable range from its record (columns on `paths`). Flow is litres per second because lexicons have no floats and low flows need sub-cfs precision; clients show cfs (US) or m³/s (metric).
- **Served:** `feed.defs#pathView` gains an optional `river` object: the gauge id and name, the latest reading's flow and observed time, the runnable range when known, a trend, and (on `getPath` only) the count of rapids along it. The trend is the AppView's from its own readings: rising when the latest is at least 10% above the reading nearest six hours before, falling when at least 10% below, else steady; absent with fewer than two readings in the window. The verdict (Low, Runnable, High) and staleness are a Kotlin rule in `:core-model` (`RiverFlow.verdict(now)`), which both UIs and browse rows ask: no verdict without a range or once the reading is three hours old. Serving raw facts keeps the rule testable in one place and lets "7 hours ago" follow the device's clock.
- **Privacy:** gauge readings are public US government data about rivers, the same for every viewer, signed out included; nothing about any athlete is stored or derived; requests to USGS carry no viewer data and are never triggered by a viewer. `privacy-model.md` gains a "River gauges" entry saying so.

### The gauge mapping file links sections to gauges and sets ranges
Settles open question 2 for this change, and the proposal's "by OSM's gauge tag or a mapping file". OSM has no settled tagging that links a section to a USGS gauge (gauges are mapped as `man_made=monitoring_station` with assorted `ref` keys, rarely as section members), so this change reads links only from an operator-reviewed mapping file, `scripts/river-gauges/<region>.json`: entries keyed by the section's OSM element (`r123`, `w456`), each naming the USGS site, and optionally a runnable range (from and to, with its unit, cfs or m³/s) and the public source the range came from (a land manager's permit page, say). The importer converts the range to litres per second and writes the gauge and range onto the section's `feed.path` record as `river` (`#riverGauge`: `usgsSite`, `runnableFromLps`, `runnableToLps`); a range is only ever public data, so it can live in a public record. Changing a range means editing the file and republishing the region's paths, which `putRecord`s only what changed. Stewards (`clubs/trail-stewards`) and paddlers' reports may set ranges in a later change.

American Whitewater's data isn't used (open question 3): its reuse terms aren't an open licence the project can rely on, and the mapping file's cited sources cover the sections the operator imports.

### Clients
- **Sign:** a `river` path takes the water sign with current lines (`PlaceSignLook.River`; iOS `PlaceSignStyle.river`), its tile the class over the hardest, kicker "Whitewater · Paddle", figures Length, Gradient ((descent − climb) ÷ length from the path profile, ft/mi or m/km, left out without a profile) and Rapids (from `river.rapidCount`, left out at zero). Row swatch: sea glass holding the river glyph.
- **Conditions:** `RiverFlowBlock` (Compose) and its SwiftUI twin, drawn from Kotlin's `RiverFlowTexts`, after the official status band and before reports: the word, the figure, the trend, the range bar, the gauge line opening `https://waterdata.usgs.gov/monitoring-location/<site>/`. A section with no gauge shows "No flow gauge for this section."
- **Rapids card:** the amenity card's rows with `BrowseMark.Rapid(class)` (the numeral on the neutral tile), before Along the way, on the Trail page and on the segment page of a segment of a river (after the profile). Shared selection with the map as amenities.
- **Map:** rapid discs hold the numeral (a text label on the existing amenity symbol layer; iOS draws it in its annotation view); downstream chevrons are a symbol layer along the selected or shown `river` line from about zoom 12 (iOS: arrow annotations spaced along the polyline).
- **Browse:** "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments": the list query's path views carry `river` without `rapidCount`, so a row asks the same `RiverFlow` rule.
- iOS draws every piece natively from the same Kotlin texts.

### Whitewater activities match paddle segments
`SegmentSport.of(WHITEWATER)` becomes `paddle`, so a whitewater activity gets efforts on paddle segments, sections included, and a `whitewater` board beside `kayak`, `canoe` and `sup`. Existing whitewater activities get efforts on their next rematch.

## Risks / Trade-offs

- [USGS changes or retires its API version] → the base URL is configuration, the request lives in one class with a fixture test, and a failing poll only makes flow stale (the page says "Last reading … ago"), never breaks the page.
- [Rate limits without a key] → batches of 50, one request at a time, 15-minute intervals and back-off keep a region's few hundred gauges to a handful of requests per interval; production sets `USGS_API_KEY`.
- [Orientation wrong where OSM's section way is drawn upstream] → orientation follows the waterway, not the section way, and falls back to terrain, and an unorientable line isn't made a `river`; the end-to-end check includes a section drawn against the flow.
- [Ranges go stale or are wrong] → each entry cites its source; the operator reviews them; the verdict is a word beside the raw figure, so a paddler always sees the number.
- [Rapid grades disagree with the section grade] → the hardest is computed from both, never lower than the class.
- [Shared files with other changes] → `OsmData.kt`, `PathUi.kt`/`PathPage.swift`, `PlaceSignView`, the amenity card and `SegmentsMap` are touched by nearby-amenities' successors; the parent session merges in order and the V130 number may move.

## Migration Plan

1. Ship the AppView: V130, the `river` path kind, the five amenity kinds, `river` in the path view, `GaugePoller` (with `USGS_API_KEY` set in production).
2. Ship clients (they show nothing new until sections exist; older ones show sections as paddle trails).
3. Run a region's import with the mapping file: paths publish as `river`, amenities load the new kinds, the poller picks up the linked gauges.

Rollback: stop the importer's rules (republish the region without them, which turns sections back into nothing and removes the new amenity kinds at the next finish); the poller polls nothing once no `river` path links a gauge; V130's tables can stay.
