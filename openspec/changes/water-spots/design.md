# Design

## Context

`generic-sites` made every place one `feed.site` with a kind, and each kind's settings (`SiteKinds`, `SiteKindSettings` in `appview/index`) decide its radius, duplicates, activation, archiving, the sports it admits, its `VisitRule` and whether athletes create it. `peaks-and-passes` settled the place-sign family (`PlaceSignLook`, `PlaceSignColors`, the tile in the mark's slot, the swatch in rows), and `cave-dive-sites` the band inside a sign.

This change builds on `climbing-crags`, which is being implemented now and must be archived first. It brings everything a water spot needs beyond its own look:
- `VisitRule.DWELL`: the live site whose radius held the most of the track's time, at least 10 minutes; the nearest holding the start for a short track.
- `feed.siteReport`, a public record with tags from the open enum `feed.defs#siteCondition`, a note and photos. The AppView indexes it into `site_reports` and summarizes it in `siteView.cragConditions`, with `feed.getSiteReports` and `siteViewerState.canReport`.
- The trail page's Conditions card and report sheet, moved to `:app-common-ui` as a place conditions card taking tags and labels as parameters, with the status band at its head; on the client, `SiteReports` in `core/data`, and on iOS the shared `TrailReportsSection`.
- Site closures on dataset mappings (`siteClosures`: kind, reason, a status field or a season), polled with geometry into `site_closure_features`, served as `siteView.officialStatus`.
- `activityView.site` for a non-dive site visit, the activity page's place card above Summits and passes, and the sign's optional `subtitle`.

Today the app has the sports `surf`, `kiteboard`, `windsurf`, `sup` and `swim` (sub-sports `pool`, indoor, and `openWater`). Athletes create sites only from their own dives (`CreateSiteScreen`, `CreateSitePresenter`, iOS `CreateSiteView`), with the dive's entry as the centre. The importer's `extract-sites` has element passes in `OsmData.kt` for dive sites, peaks, passes and crags.

The design round chose A on all seven choices (`.impeccable/mocks/decision/water-spots-details.html`). Its contract is the site page's surface brief, "Water round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`).

## Goals / Non-Goals

**Goals:**
- `surf` and `swim` as kinds, imported from OSM and created by athletes from their sessions.
- One spot visit per board session (by dwell) and per open-water swim (by its start).
- People's reports of size, surface, wind, water temperature and hazards, summed in a Conditions strip, under any official advisory.
- The sea-glass sign, the swatch, the Spot card and Add spot, in Compose and SwiftUI.

**Non-Goals:**
- Surf, wind or tide forecasts, buoys and tide gauges, or any outside conditions service.
- Water temperature from devices: watch sensors read the body, not the water.
- An athlete's spot pick on the activity, like the crag pick. Spots come from tracks; a later change can generalize the pick.
- A spot browse layer or a kind filter in site browse. Search finds spots by name.
- Pools and indoor swimming (`indoor-venues`), and whitewater (`whitewater-sections`).
- Changing how dives, summits, passes or crags are visited or reported.

## Decisions

### Two kinds: `surf` with a sports list, and `swim`
A kind has one visit rule, and a swim visits by its start while a board session visits by dwell, so swim is its own kind. Kite and windsurf spots share `surf` (open question 1): many breaks are kite spots on windy afternoons, and separate kinds would make near-duplicate sites at the same beach, with each session's visit landing on one of them. The record's sports list says what a spot is used for. A beach that's both a break and a swim area is two sites, one of each kind (open question 2), since the duplicate rule is per kind.

`SiteKinds.SURF`:
- radius 50–3000 m, 300 m by default, and a 200 m duplicate distance;
- the matcher's count of athletes to become active, and 180 days to archive;
- sports `surf`, `kiteboard`, `windsurf` and `sup`, with no sub-sport excluded;
- `VisitRule.DWELL`;
- athletes may create them.

`SiteKinds.SWIM`:
- radius 25–500 m, 150 m by default, and a 100 m duplicate distance;
- the same activation and archiving;
- sport `swim` without its indoor sub-sports (`SegmentSport.INDOOR` plus `pool`: built, `INDOOR` holds indoor, virtual, treadmill and indoor track but not `pool`, so the kind names it beside them);
- `VisitRule.ENTRY`;
- athletes may create them.

`SiteKind.sportOf` gives `surf` for `surf` and `swim` for `swim`, and `SiteKind.radiusOf` gains both bounds, so the apps and the AppView agree (`sites/site-kinds`).
- *Alternative considered:* a third `wind` kind. Rejected for the duplicates above.
- *Trade-off:* a kite session at a surf-only break visits it. That's where it was; the sports list is descriptive, not a filter.

### DWELL reused, with the surf kind's bounds
DWELL is crags' rule as written: time inside counts between consecutive positions both inside the radius, a tie goes to the nearer centre, and a track under 10 minutes visits the nearest site holding its start. The rule runs per kind, so a board session can't take a crag or a swim spot, and a 1500 m kite beach holds a session that covers its bay.
- *Checked:* paddling out past a break for 6 minutes gives it no visit; the 10-minute threshold that keeps a crag's approach out does the same for the paddle.

### Water details on the record
`feed.site` gains optional `water` (`feed.defs#siteWater`), read only on surf and swim spots:
- `sports`: an array of the open enum `waterSport` (`surf`, `kite`, `windsurf`, `sup`), at most 4, read only on a surf spot;
- `break`: the open enum `surfBreak` (`beach`, `reef`, `point`, `rivermouth`);
- `water`: the open enum `waterBody` (`sea`, `lake`, `river`, `reservoir`).

`feed` is a generated namespace, so the JSON is the model edit (`lexicon-change` skill). The AppView serves the record whole in `siteView`, so this needs no column, and clients ignore it on other kinds.

### Extraction (`OsmData.waterSpots()`)
A fifth element pass over nodes, ways and relations:
- **Surf spots:** a named element whose `sport` (split on `;`) includes `surfing`, `kitesurfing` or `windsurfing`, giving the sports surf, kite and windsurf in that order.
- **Swim spots:** a named `leisure=swimming_area` or `leisure=bathing_place`, or a named `natural=water|beach|bay` with `sport=swimming`.
- **Excluded:** `leisure=swimming_pool|water_park|sports_centre`, `building=*`, `indoor=yes`, and `location=indoor`. Pools are `indoor-venues`'.
- **Both:** an element that is both gives two entries, `osm-<type>-<id>` for the surf spot and `osm-<type>-<id>-swim` for the swim spot, so each id stays stable.
- **Break:** confirmed at build time, the OSM wiki documents no break key (there is no `Key:surfing` page; `sport=surfing` is documented with `natural=beach` and `natural=reef`). So the break comes from the element's own tags: `natural=reef` is a reef and `natural=beach` a beach. Point and river-mouth breaks are left to athletes.
- **Water:** from the element's own `water=lake|river|reservoir`, `natural=bay` as sea, else the water of the smallest named `natural=water` area (`water=lake|river|reservoir`) whose outline holds the centre in the extract. Built without `natural=coastline` membership: the extract keeps no coastline, so an open-coast spot with none of these tags carries no water.
- **Placement:** a surf node takes 300 m, or 1000 m when its sports are only kite and windsurf; a swim node 150 m; a way or relation sits at its centroid with its farthest known point plus 50 m, clamped to the kind's bounds.

Publishing uses `importer.checkSites` and its per-kind duplicate rule. OSM maps few breaks, so the `segment-import` skill gains a note to expect thin coverage and to rely on athletes' spots.

### Athletes add spots
`sites/site-creation` generalizes from dives to any kind athletes may create, from an activity of a sport that kind admits:
- **The offer:** the dive page's prompt card, worded for water ("Not at a spot yet", Add spot), shown to the owner of a board session or open-water swim with a usable track and no visit to a live spot of that kind.
- **The centre:** a swim's start, as a dive's entry. A board session's is the median of its track's latitudes and longitudes: it lands in the lineup or the middle of a kite session's bay, not at the car park the session started from.
- **Privacy:** the centre must lie outside every privacy zone and outside the hidden start distance of both the activity's start and end, because a median can still sit near a home beach. The check runs on the client before the form opens, as today, and the record names its source activity only when the activity and its Map are both Public.
- **The form:** `CreateSiteScreen` gains the kind, taken from the activity's sport. Radius bounds and default come from `SiteKind.radiusOf`, and a surf spot's `water.sports` is prefilled from the session's sport. The route `/new-dive-site` stays for dives; a new `/new-spot` serves spots.

### Spot reports on `feed.siteReport`
`feed.siteReport` gains an optional `waterTemp` (integer tenths of °C, -20 to 400), and `siteCondition` gains these known values:
- size: `flat`, `ankleKnee`, `waistChest`, `headHigh`, `overhead`;
- surface: `glassy`, `clean`, `choppy`, `blownOut`;
- wind: `calm`, `light`, `steady`, `strong`, `gusty`;
- hazards: `current`, `algae`, `jellyfish`, `closurePosted`.

The groups live in shared code (`SiteConditionGroup` in `core/lexicon` beside the enum), so the AppView and the apps sort tags the same way.

The indexer keeps per kind:
- a crag keeps the crag tags;
- a surf spot keeps size, surface and wind (the first known of each), plus hazards;
- a swim spot keeps surface and hazards;
- `waterTemp` is kept on spots only.

A report left with no tag, temperature or photo is dropped. Acceptance otherwise follows crags, with a window of 24 hours instead of 30 days: these conditions change by the hour, and a report must come from someone who was in the water today. Size is body-relative, so it needs no units and localizes as words.

`site_reports` gains a nullable `water_temp` column (the migration below).
- *Alternative considered:* a separate `feed.spotReport` record. Rejected: the crag's record, its acceptance, moderation and listing are the same, and the tags are already an open enum.
- *Privacy:* the report is public and dated, so it shows the author was at the spot that day, even from an Only me session. The sheet says so above Post, as the crag sheet does; nothing else about the session is exposed. `privacy-model.md` notes the window and the temperature.

### The spot's conditions
`siteView` gains `spotConditions` (`#spotConditions`):
- `groups`: for Size, Surface and Wind, the lead tag with its count, from each reporter's latest report in the last 6 hours (the newest breaking a tie);
- `waterTemp` and `waterTempCount`: the median of reporters' latest temperatures from the last 3 days;
- `hazards`: every hazard named in those 3 days, with counts;
- `reporters`, `latestAt`, `latestNote`, `photoCount` and `photos`: the 4 newest;
- `lastReportAt` and `lastReportTags`, served when nothing counts in either window.

The two windows are separate on purpose. Size and wind are stale by afternoon, while a cold lake or a bloom lasts days, and a hazard must never be hidden by a majority.

### Advisories through site closures
Crags' `siteClosures` mapping accepts kind `surf` or `swim`. Its status values may map to `closed`, `advisory` or `open`, and `feed.defs#officialTrailState` gains the known value `advisory`. Polling, geometry, the 100 m point rule, seasons and the three-interval staleness are crags' as written. State beach programmes publish advisories as point or polygon layers, often ArcGIS, so the existing dataset probing applies. Mapping a real programme is an operator step after deploy, not a task here.

### Sign, kicker, row
- **The look:** `PlaceSignLook.Water`, with `PlaceSignColors.Water`: panel `#0B5563`, ink `#EAF6F4`, muted `#A9D2CD`, a detail of faint swell arcs (white at 6%), edge `#33FFFFFF`.
- **The tile:** `PlaceSign.glyph`, the light tile holding a glyph over a word:
  - glyphs `ic_spot_wave`, `ic_spot_kite` and `ic_spot_swim`, drawn for the app from the sketch's paths. The existing `surfing` and `kitesurfing` sport icons are line art at a different weight and stay for sports;
  - the word: the break for a surf spot, else the water; the glyph alone when neither is known.
- **The kicker:** `kickerOf` builds "Surf · Kite · Spot" (at most two sports, in record order), "Surf spot" with no sports, or "Swim spot". A spot whose sports are only kite and windsurf takes the kite glyph, and its athletes figure reads Riders.
- **The figures:** Visits, This year and Surfers, Riders or Swimmers, from `visitCounts`.
- **The status slot:** Advisory or Closed under an official status.
- **The row:** `BrowseMark.Water(glyph)`, the sea-glass swatch with the glyph, and the line of the kicker's words and the break or water ("Surf · Kite · Reef break", "Swim spot · Lake").
- **iOS:** mirrors all of this in `PlaceSignStyle`, `PlaceSignView.swift`, `PlaceRow.swift` and asset colours.
- **Contrast:** checked in `PlaceSignColorsTest`: ink on panel about 7.6:1, muted above 4.5:1.

### The spot page and the Conditions strip
- **Order:** the sign; the Conditions card as `mapSheetLead()`; Top regular and Your visits; Names and About (About adds "Break" or "Water"); then the visits, worded "Sessions" or "Swims".
- **The card:** the shared place conditions card with a new body:
  - `ConditionCells`: one cell per group, each the lead answer over its count, or a dash. A surf spot shows Size, Surface, Wind and Water; a swim spot Water, Surface and Hazards;
  - hazards as chips under the cells, then the "From 3 surfers · latest 40 min ago" line, the latest note, and report photos;
  - with nothing current, "No recent reports" with the last report's date and tags;
  - the status band at its head, as on a crag. A swimmer's Closure posted stays a chip.
- **The cells:** they're Stat Blocks in a row, so they reuse the Stat Block's type and the card's hairlines rather than a new component. iOS draws them in the shared `TrailReportsSection`'s card with a `Grid`.
- **The report sheet:** the shared report sheet with a `SpotReportFields` body:
  - a row of single-choice chips per group, Hazards multi-select;
  - the water stepper in the viewer's units (0.5° steps, starting empty);
  - note and photos, and the public notice. Post is in the header, enabled once one answer or photo is given.

  `CragReportHolder` is the model for a `SpotReportHolder`, posting through `SiteReports`.

### The activity's Spot card
A board session or swim with a visible spot visit shows a Spot card holding the place row, above Summits and passes, as the Crag card does. A board session's row trails its time inside, from a new `activityView.siteInside` (seconds the dwell counted; built there because the lexicon has no `siteVisitView`, and `activityView.site` is where the spot reaches the activity), stored as `site_visits.inside_s` by the DWELL branch. A swim's row trails nothing. `activityView.site` carries the spot.

### Strings and fixtures
New strings go in `strings.xml`: the kickers, sports, breaks, waters, groups and their tags, the hazards, figures, the strip's lines, the sheet's labels and notice, the Add spot card, and "Advisory". Then `generateIosResources`. `SiteSamples` gains `surfSpot`, `kiteSpot`, `swimSpot`, `swimAdvisory` and `spotNoReports`. The detail samples gain `surfSession` and `surfNoSpot`, and the create samples gain `createSpot`. Screenshots and iOS snapshots follow.

## Shared files with `climbing-crags`

`climbing-crags` and this change edit the same places: `SiteKinds.kt`, the matcher's visit rules, `OsmData.kt`, `feed/defs.json`, `site.json`, `siteReport.json`, the `site_reports` indexer and summary, `PlaceSignLook`, `PlaceSignColors`, `PlaceSignView` (Compose and iOS), `PlaceRow` and `BrowseMark`, `SiteUi.kt`, `SitePage.swift`, `ActivityDetailUi.kt`, `ActivityPageCards.swift`, the shared Conditions card and report sheet, `strings.xml`, `SiteSamples` and the next Flyway version. They can't run side by side. This change starts once `climbing-crags` is archived and merged. Its `sites/crags` delta (the report rule naming spots) only applies after that archive.

## Risks / Trade-offs

- **[Thin OSM coverage]** Few breaks are mapped. → Athletes add spots, and the skill notes the gap. A later change can add agency beach lists (state beach programmes) as datasets.
- **[Surf spot radii overlap]** Breaks along one beach overlap at 300 m. → DWELL picks the one holding most of the session, and creation's duplicate check (200 m) stops stacking.
- **[A 24-hour window is strict]** A surfer who uploads a day late can't report. → Conditions from yesterday aren't today's. The window is a constant, easy to widen.
- **[Presence disclosure]** A report shows its author was there today. → It's the author's explicit public act, the sheet says so, and nothing reveals the session itself.
- **[Median centre on a long downwinder]** A kite downwinder's median lies mid-route. → Such a track spends under 10 minutes in any one place, so it gets no visit; Add spot still shows, and the form's map lets the athlete see the ring before publishing.
- **[Released apps]** They show an unknown kind as a plain place and ignore `water`, `spotConditions` and `inside`.

## Migration Plan

The AppView ships first:
1. **The migration**, the next free version after `climbing-crags`' (check main at build time): `site_reports.water_temp` (nullable integer) and `site_visits.inside_s` (nullable integer).
2. **The code:** the two kinds, DWELL for surf, the report groups and summary, `advisory`, and the create route.
3. **Backfill:** queue every usable surf, kite, windsurf, SUP and open-water swim track's `track` job from the admin Queues page.
4. **Import:** run `extract-sites` and `publish-sites` per coastal or lake region.

Rollback: an older AppView drops the unknown kinds and ignores the new fields. The new columns are harmless to it.
