# Design

## Context

`generic-sites` made every place one `feed.site` with a kind. Each kind's settings (`SiteKinds`, `SiteKindSettings` in `appview/index`) decide its radius, duplicates, activation, archiving, the sports it admits and its `VisitRule`. Two rules exist:
- `ENTRY` (dive): the nearest site holding the track's first position, at most one visit.
- `APPROACH` (summits and passes, `peaks-and-passes`): every site the track's line comes within the radius of.

`site_visits` is keyed by `(activity_uri, site_uri)` (V118). `activityView.site` names an entry-rule visit, and `sitesReached` lists approach-rule ones. `siteView.visitCounts` and `siteViewerState.visits` feed the sign and the viewer's own card.

The site page (`SiteUi.kt`, iOS `SitePage`) takes its sign's look and kicker from the kind (`signLookOf`, `kickerOf`; `PlaceSignLook` Trail, Paved, Dive, Summit), and `PlaceRow` takes a swatch per look. Three things don't exist yet:
- **Conditions from people.** A site's Conditions card is dive data aggregated by `getSiteConditions`. Climbers' word on a place exists only for segments, as `feed.trailReport`, shown in the trail page's Conditions card (`TrailConditions.kt`, internal to `:feature-segment-ui`).
- **Closures on a site.** Official closures (`segments/official-trail-status`) poll a mapped dataset's status field without geometry and apply it to the importer's segments through the features their records name. Steward updates (`club.trailUpdate`) name paths and segments only.
- **Picking a site.** Edit activity's Dive site strip (`ActivityFormDiveSiteStrip`) is free text, so there's no site picker.

The importer's `extract-sites` has two element passes in `OsmData.kt`: `diveSites()` (nodes, ways and relations, a way or relation at its centroid) and `peaks()` (nodes only).

The design round chose A on all six choices (`.impeccable/mocks/decision/climbing-crags-details.html`). Its contract is the site page's surface brief, "Crag round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`).

## Goals / Non-Goals

**Goals:**
- `crag` as a kind, imported from OSM, with what OSM says about its climbing.
- One visit per climbing activity: from the track, or from the athlete's pick.
- Climbers' condition reports and official seasonal closures on the crag page.
- The sandstone sign, the swatch in rows, and the Crag strip, in Compose and SwiftUI.

**Non-Goals:**
- Routes, ticks and grades per route (`climbing-route-ticks`), and climbing gyms (`indoor-venues`).
- OpenBeta, Mountain Project and theCrag (see the OpenBeta decision below).
- Areas as sites, a crag browse layer or a kind filter in site browse, and athletes creating crags.
- Changing how dive sites, summits or passes are visited.

## Decisions

### `crag` kind settings
`SiteKinds.CRAG`:
- radius 20–1000 m, 75 m by default;
- a 50 m duplicate distance;
- the matcher's count of athletes to become active, and 180 days to archive;
- sports `climb` and `mountaineering`, without the indoor sub-sports (`SegmentSport.INDOOR`);
- a new `VisitRule.DWELL`;
- not created by athletes.

`SiteKind.sportOf(crag)` is `climb`. Mountaineering keeps visiting summits too: the rules run per kind.

### Climbing details on the record
`feed.site` gains optional `climbing` (`feed.defs#siteClimbing`), read only on crags:
- `styles`: an array of the open enum `climbingStyle` (`sport`, `trad`, `topRope`, `boulder`), at most 4;
- `routes`: a whole number of routes, or problems for a boulder field;
- `gradeSystem`: an open enum (`yds`, `vScale`, `font`, `french`, `uiaa`, `british`, `ewbank`, `saxon`, `nordic`);
- `gradeMin` and `gradeMax`: strings of at most 16 characters, as OSM writes them;
- `rock`: an open string of at most 32 characters;
- `area`: the enclosing area's name, at most 100 graphemes.

Grades stay strings because the systems don't map onto one integer scale, and lexicons have no floats. `feed` is a generated namespace, so the JSON is the model edit (`lexicon-change` skill). The AppView serves the record whole in `siteView`, so this needs no column.
- *Alternative considered:* areas as parent sites with a ref. Rejected (open question 1): an area is a region, not a place you arrive at, and its name as text is all the sign shows.

### Extraction (`OsmData.crags()`)
A third element pass over nodes, ways and relations:
- **A crag** is a named `climbing=crag`, or a named `natural=cliff|rock|bare_rock|stone` with `sport=climbing` and no `climbing` tag.
- **A boulder field** is a named `climbing=area` whose children are all boulders, with at least one. Children are relation members, or boulders and crags inside a way or relation's polygon. A named `climbing=area` with `climbing:boulder=yes` and no crag children counts too.
- **A boulder** (named `climbing=boulder`) inside a boulder field is counted into it. Outside any area, it's a site of its own.
- **Any other `climbing=area`** is never a site. The smallest named area holding a crag gives that crag's `area`.
- **Routes** (`climbing=route` or `route_bottom`) are never sites.
- **Details:**
  - styles from `climbing:sport|trad|toprope|boulder` (`yes` or a number above 0); a boulder field is always `boulder`;
  - `routes` from `climbing:routes`, else the sum of the style keys' counts (`climbing:sport=64` is 64 routes), else a count of its route or boulder children;
  - grades from the first system that has a min or max, in the order yds, vScale, font, french, uiaa, british, ewbank, saxon, nordic. The keys (checked against the wiki's Climbing/Grading page on 2026-12-12) are `climbing:grade:<system>:min|max` with the system written `yds_class`, `hueco`, `font`, `french`, `uiaa`, `british_adjectival`, `ewbank`, `saxon` and `norwegian` (the wiki's Nordic system);
  - `rock` from `climbing:rock`.
- **Placement:** a node with the 75 m default; a way or relation at its centroid, with the farthest known point plus 30 m, clamped to 30–1000 m.
- **Ids:** `osm-<type>-<id>`, as dive sites have.

Publishing uses `importer.checkSites` and its duplicate rule by kind.
- *Trade-off:* an area node with nothing inside it can't parent anything. Its crags get no `area` until it's mapped as a polygon or relation. The `segment-import` skill notes this.

### OpenBeta stays out
Checked on 2026-12-12:
- openbeta.io/about says its climbing content (photos excluded) is under the Creative Commons public-domain licence. The `OpenBeta/climbing-data` repo is CC0.
- That repo's README says raw data files are "temporarily unavailable", and it has had one commit (Nov 2024).
- The GraphQL API (`api.openbeta.io`, AGPL code) names no terms or rate limits. Its docs still say the API will open "in 2022", and its last commit we found is Jan 2026.
- Its 2020 US route set was extracted from Mountain Project, whose data isn't openly licensed.

With no bulk source and that provenance, crags come from OSM, plus agency layers through the existing dataset mappings. A later change can revisit this if OpenBeta republishes dumps with clean provenance.

### `VisitRule.DWELL`
- **Time inside:** for each live crag in the track's cells, the matcher sums the time between consecutive positions that are both inside its radius.
- **The visit:** the crag with the most time visits, if that's at least 10 minutes; a tie goes to the nearer centre. At most one visit.
- **Short tracks:** a track shorter than 10 minutes in all visits the nearest crag holding its first position, as `ENTRY` does.
- The visit's `reached_s` is null.

`replaceVisit` already deletes an activity's visits and inserts per rule, so DWELL is a third branch.
- *Alternative considered:* `APPROACH`. Rejected: an approach walk passes under several crags, and they'd all count.

### The athlete's pick
`feed.activity` gains optional `crag` (`#cragPick { site?: at-uri }`), and so does `feed.activityDetails`:
- a `site` names the picked crag;
- an empty pick says "not at a crag";
- `DetailCategory.SUMMARY_FIELDS` adds it to Map, so the splitter keeps it wherever the polyline is kept. It's in the public record only when the Map category is at the activity's tier, where the polyline already shows where the activity was.

The AppView reads the pick from the record, or from the Map tier's details record in the athlete's space, which it already syncs. In the `track` job (and a new `crag` job queued when only the pick changes):
- **A site pick** replaces DWELL's result when:
  - it names a live crag;
  - the sport admits crags;
  - segment matching is on;
  - and, when there's a usable track, the crag's centre is within 2 km of it.

  Without a usable track, the pick alone gives the visit.
- **An empty pick** gives no crag visit.
- **No pick, or a pick that fails those checks:** DWELL decides.

The visit's tier is the narrowest of the activity's and Map's, as today.
- *Alternative considered:* a separate `crag` record in the space. Rejected: it duplicates what the Map category already governs, and the splitter handles it for free.

### The Crag strip
`ActivityFormCragStrip` in `:app-common-ui`, and iOS `ActivityFormCragStrip` in `ActivityForm.swift`. Edit activity places it in the About card after Title, for sports that admit crags.
- **Closed:** it reads "Left Flank · from your track", "· your pick" or "None".
- **Open:** `AppChoiceList` rows: the crags the track passed, nearest first, each with its line ("Most of your track · 40 m", "On your track · 310 m"), then None, then a Search crags field over `feed.searchSites` with kind `crag`.

The candidates come from a new `feed.getActivityCrags` (activity), owner only. It returns the live crags within 2 km of the activity's usable track with their distance, and which one DWELL chose. Without a track, the list is search alone. Save names the change ("Crag"), and the presenter writes the pick through `ActivityRepository` like any edit.

### Conditions reports
A new public record, `feed.siteReport`: site (strongRef), `conditions` (the open enum `siteCondition`: `dry`, `damp`, `wet`, `seeping`), a note of at most 300 graphemes, at most 4 images, and createdAt.

The AppView accepts one when:
- the site is an active crag;
- the author has a crag visit at it from an activity that started in the previous 30 days, at any visibility;
- the author has sent at most 5 that UTC day;
- it holds a known tag or a photo.

These are the trail report's rules with the visit in place of the effort. Blocks, mutes and labels filter as `getTrailReports` does.

`getSite` serves `siteView.cragConditions` (`#cragConditions`, shaped like `#trailConditions` with climbers in place of riders: lead, leadClimbers, climbers, latestAt, tags, latestNote, lastReportAt, lastReportTags, photoCount, photos). `feed.getSiteReports` (site, limit, cursor) lists them. `siteViewerState.canReport` says whether the viewer may report.
- *Alternative considered:* widening `feed.trailReport` to name a site. Rejected: its tags, acceptance rule and views are all segment-shaped.

The trail page's Conditions card pieces (`TrailConditions.kt`: the card, chips, `StatusBand`, thumbnails) move to `:app-common-ui` as a place conditions card, taking tags and labels as parameters. The report sheet moves the same way. The segment page keeps using them, and iOS's equivalents move to `Design/` or a shared Screens file.

### Official closures for crags
A dataset mapping gains an optional `siteClosures` block:
- `kind` (`crag`), a `reason` (at most 60 graphemes, such as "Raptor nesting"), `source`, and an optional organization DID;
- either `status` (field, values and interval, as `segments/official-trail-status`) or `season` (`from` and `to` as `MM-DD`, with a time zone) for layers that list closure areas only.

Closure areas can't be named by an OSM crag's record, so the AppView polls these datasets *with* geometry, at the same interval, keeping each feature's polygon (or point, read as 100 m around it). Then:
- **Closed:** an imported crag whose centre lies in a closed feature.
- **Seasonal closure:** a feature in a `season` mapping is closed between `from` and `to` each year, in the mapping's time zone.
- **Since and checked:** the start and the stale rule (three intervals) are the existing ones.

`siteView.officialStatus` reuses `#officialStatus`, which gains optional `reason` and `until` (a seasonal closure's end). The mapping's interval bounds stay 5 minutes to 24 hours.

**Stewards:**
- `club.stewardshipApplication`'s `area` already covers a box, so an approved area also holds the crags inside it.
- `club.trailUpdate#subjects` may name `feed.site` records of kind `crag`.
- The AppView applies a crag update only within an approved stewardship.

`siteView` gains `stewardship` and `landManager` (`#trailStewardship`), as segment views have, and the board's stricter-first rule picks which band shows.
- *Alternative considered:* static closures typed in by operators. Rejected: closures go stale, and this keeps the staleness rule and the one source of truth.

### Sign, kicker, row
- **The look:** `PlaceSignLook.Crag`, with `PlaceSignColors.Crag`: panel `#7A3B1E`, ink `#F7EADB`, muted `#E2C6AA`, detail a 5.5% white cross-bedding line, edge `#33FFFFFF`.
- **The tile:** `PlaceSign.grades` holds the cream tile with the carabiner (`ic_carabiner`) or the boulder glyph (`ic_boulder`) over the range, or the glyph alone.
- **The kicker:** `kickerOf` builds "Sport · Trad · Crag" (at most two styles in record order) or "Bouldering".
- **The area line:** `PlaceSign.subtitle`, a new optional line under the name.
- **The figures:** Routes or Problems, Visits and Climbers, from `visitCounts`.
- **Closed:** the status slot reads Closed while an official or steward closure applies.
- **The row:** `PlaceRow` takes `BrowseMark.Crag(boulder)`, the sandstone swatch with the glyph, with the line "Sport · Crag · Red River Gorge" and the range trailing over the count.
- **iOS:** mirrors all of this in `PlaceSignStyle`, `PlaceSignView.swift` and `PlaceRow.swift`.
- **Drawables:** both glyphs are drawn for the app (the sketch's paths), added to `:ui-resources`, and generated for iOS by `generateIosResources`.
- **Contrast:** checked in `PlaceSignColorsTest`. Cream on rust is about 8:1, and muted on rust is above 4.5:1.

### The crag page
- **Order:** the sign; the Conditions card as `mapSheetLead()` (official or steward band first, then climbers' word); Top regular and Your visits; Names and About (About adds "Rock" and "Styles" lines); then the visits worded "Climbs".
- **Photos:** there are no dive photos. Report photos show inside the Conditions card.
- **The activity page:** a climbing activity with a visible crag visit shows a "Crag" card with that one place row, above Summits and passes. This is recorded in the brief as a decision taken while recording.
- **`activityView.site`:** carries the crag. `diveSite` stays dive-only.

### Strings and fixtures
New strings go in `strings.xml`: the kicker parts, styles, figures, tags, the strip's lines, the band's reason line and About's lines. Then `generateIosResources`. `SiteSamples` gains `crag`, `cragClosed`, `boulderField` and `cragNoConditions`, and the edit samples gain `cragPicker`. Screenshots and iOS snapshots follow.

## Risks / Trade-offs

- **[OSM coverage is uneven]** Many crags are mapped only as area nodes or not at all. → Agency mappings can add more, a later OpenBeta review may too, and the skill lists per-region checks.
- **[Grade strings are free text]** A mistagged grade shows as written. → Strings over 16 characters are dropped. The sign shows exactly what OSM says, and OSM edits fix it.
- **[Picks inflate Regulars]** → One visit per activity, the 2 km check when a track exists, and matching consent. A pick without a track is the weakest signal, which is the same trust a manual dive gets.
- **[Closure geometry polling]** Polygons are heavier than status fields. → Closure layers are small (tens of features), and polls stay at the mapping's interval.
- **[Released apps]** They show an unknown kind as a plain place, ignore `climbing`, `cragConditions` and `crag`, and show `site` on a climb as a plain link.
- **[Lexicon breadth]** `feed.site`, `feed.activity`, `feed.activityDetails`, `club.trailUpdate`, a new record and two queries. → All are additive and optional, done in one `lexicon-change` pass with `LexiconMirrorTest`.

## Migration Plan

The AppView ships first:
1. **The migration**, the next free version (V119 or later; check main at build time): `site_closure_features` (dataset, key, geometry, state, since, polled_at) and `site_reports`, keyed like `trail_reports`.
2. **The code:** the new kind, the DWELL rule, picks, reports and closures.
3. **Backfill:** queue every usable climbing track's `track` job from the admin Queues page.
4. **Import:** run `extract-sites` and `publish-sites` per region with climbing.

Rollback: an older AppView drops the unknown kind and ignores the new fields. The new tables are harmless to it.
