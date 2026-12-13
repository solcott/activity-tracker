# Design

## Context

`climbing-crags` (archived 2026-12-13) made crags a site kind (`SiteKinds.CRAG`, `VisitRule.DWELL`). A crag's `feed.site#climbing` carries OSM's styles, route count, grade range in one system (`feed.defs#gradeSystem`) and rock. A climbing activity gets one crag visit, from its track or the athlete's pick. The pick (`feed.activity#crag`) is a Map-category summary field. The crag page (`SiteUi.kt`, iOS `SitePage`) shows the sandstone sign, Conditions, Top regular, Your visits, Names and About, and Climbs. The activity page shows a Crag card above Summits and passes. Edit activity's About it card has the Crag strip (`ActivityFormCrag.kt`, iOS `ActivityForm.swift`).

Detail categories live in one table, `DetailCategory` (`core/lexicon`, `lexicon/app/DetailCategory.kt`):
- **Summary fields:** each is listed in `SUMMARY_FIELDS` with how to strip, copy and lay it over. The client splitter (`ActivityLayout`) and both mergers read that table.
- **Visibilities:** `actor.activityDefaults#details` (`DetailVisibilities`) holds one per category.
- **The form:** Who sees it offers the categories an activity has data in (`EditVisibility`).
- **The AppView:** `ActivityTiers.narrowestOf(category)` gives a derived row's tier. Rows built from a details record, such as `activity_best_efforts`, are indexed per origin (`ActivityTierRow`, `PlacedRow`), so re-tiering moves them with no new code.

Two boards set the pattern for derived views:
- Segment leaderboards and Regulars count only what the viewer may see.
- They leave out athletes who hide from leaderboards (`actor.segmentPrefs`).

Statuses count every visibility but reveal only the status.

The design round chose A on all six visual choices and answered the three open questions (`.impeccable/mocks/decision/climbing-route-ticks-details.html`). The decisions are in the surface brief `.impeccable/surfaces/lcott-activitytracker-app-site-routeui-kt-198c0a2c.md`:
- Ticks get their own category.
- An athlete's route is proposed until 2 climbers tick it.
- Nothing is indoors.

## Goals / Non-Goals

**Goals:**
- Route records, imported from OSM and added by athletes, with derived statuses and an ordering per grade system.
- Ticks as an activity detail under the existing split and merge machinery, with no new privacy path.
- Ascents, consensus, pyramids and the first-send mark, each derived per viewer from ticks they may see.
- The route page, the crag's Routes card and page, the tick editor, the activity's Routes card, the feed card's figure, the profile's Climbing card and the pyramid page, in Compose and SwiftUI.

**Non-Goals:**
- Grade conversion between systems (each pyramid and consensus stays in one system), and ice, aid and mixed grade systems (their grades show as written).
- Route lines, topos and route photos.
- Gym routes and ticks on indoor climbs (`indoor-venues`).
- Editing or moderating someone else's route beyond the duplicate rule. Labels take a route down as they do any record.
- Tick notifications ("kel sent your project").

## Decisions

### `feed.route`, a public record
A new record type, `app.activitytracker.feed.route` (key `any`: the importer uses `osm-<type>-<id>`, athletes a TID). Its fields:
- `crag`: a strongRef to the crag's `feed.site`;
- `name`: at most 100 graphemes;
- `style`: `feed.defs#climbingStyle`, whose open enum gains `aid`, `ice` and `mixed`;
- `grade` (at most 16 characters) and `gradeSystem` (`feed.defs#gradeSystem`), both optional;
- `length` (whole metres, 1–2,000) and `pitches` (1–100), optional;
- `position`: the foot, the site centre's position type, optional;
- `source` (`athlete` | `osm`), `license`, `credit`, `createdAt`.

`feed` is a generated namespace, so the JSON is the model edit (`lexicon-change` skill).

The AppView indexes routes from repos only into `routes`:
- **Columns:** uri, cid, crag_uri, author, name, normalized name, style, grade, grade_system, grade_index, length, pitches, status, duplicate_of, first_indexed_at.
- **Statuses:** a status pass beside the sites' derives them. The importer's routes are `active` at once. An athlete's route is `proposed`, becomes `active` at 2 distinct tickers (any tier), and is `archived` after 180 days.
- **Duplicates:** checked against the same crag's `proposed` or `active` routes by normalized name: lower case, with whitespace and punctuation stripped.

There's a 20-per-24-hours creation limit, and `feed.checkRoute` reports duplicates and the remaining allowance, as `feed.checkSite` does.
- *Alternative considered:* routes as `feed.site`s of a `route` kind. Rejected: sites carry a centre and radius that drive visit matching, which routes must not do. A route also needs a parent, and the sites' kind machinery (visits, Regulars, reports) doesn't apply.
- *Alternative considered:* a duplicate distance, as sites have. Rejected: OSM gives few route positions, and athletes don't place routes. Name within a crag is what climbers recognise.

### Grade scales
`GradeScale` in `core/lexicon` (`lexicon/app`) is shared by every client and the AppView. It holds one ordered list per known `gradeSystem`:
- **YDS:** 5.0–5.9, then 5.10a–5.15d, with 5.10 to 5.10b and similar slash and plain forms mapped to their letter.
- **V-scale:** VB, V0–V17, with V0+ and V0- mapped.
- **Font:** 3–9A, with +.
- **French:** 3–9c+.
- **UIAA:** I–XII, with + and -.
- **British:** M–E11, adjectival only.
- **Ewbank:** 1–39. **Saxon:** I–XIII. **Nordic:** 3–9, with + and -.

`index(system, grade)` parses the usual written forms (case, spaces, a leading "5." optional on YDS ≥ 10) and returns the position or null. `step(system, grade, delta)` moves the Felt like stepper. The AppView stores `grade_index` per route and `felt_index` per tick for sorting and grouping. Clients use the same table for chips and steppers.
- *Alternative considered:* an index field on the record. Rejected: it's untrusted input, and the scale can be corrected without rewriting records.
- *Trade-off:* British adjectival grades without the technical grade sort only by adjective. They're acceptable for bands.

### Ticks: a Ticks category and a summary field
`DetailCategory.TICKS = "ticks"` joins `all` (after Gear). `defaultWhenUnset` gives it the activity's tier. `actor.activityDefaults#details` gains `ticks`.

`feed.activity` and `feed.activityDetails` gain `ticks`: an array of at most 100 `feed.activity#tick` objects, each:
- `route`: a strongRef;
- `result`: an open enum `tickResult` of `onsight`, `flash`, `redpoint`, `pinkpoint`, `repeat`, `attempt`, `topRope`, `follow`;
- `feltGrade`: at most 16 characters, optional;
- `note`: at most 280 graphemes, optional.

`SUMMARY_FIELDS` gains the `ticks` field under `TICKS`, so `ActivityLayout` writes ticks to the record or to Ticks' tier's details record. Category moves, the outbox, offline saves and "never loses data" come for free. `TickResult.isSend` (`core/lexicon`) is the one definition of a send. Boulder "Send" is stored as `redpoint`.
- *Alternative considered:* a `feed.tick` record per route in the athlete's space. Rejected: it duplicates the category machinery, needs its own tier moves, and a tick has no meaning apart from its activity.
- *Alternative considered:* riding on Map. Rejected in the round: what you climbed is not where you were, and the activity page would lose ticks whenever the map is hidden.

### Indexing ticks per origin
The indexer writes `route_ticks` rows from every place the field is found, as best efforts are written:
- **Placement:** the activity record (origin `record`, at the activity's tier) and each details record (origin `details`, at its tier). Rows are `ActivityTierRow` and `PlacedRow`, keyed `(activity_uri, origin, idx)`.
- **Columns:** author, route_uri, result, is_send, felt_grade, felt_index, note, started_on (the activity's local date), visibility.
- **What's dropped:** rows only for outdoor Climb activities, and none for recordings or members of a combined activity (as `goalCounted` rules).

Rows are replaced whole when their origin changes and dropped with it. Re-tiering moves them with `HeldRows`, as it moves best efforts. A route's status pass counts distinct authors across all rows. A tick naming a `duplicate` route resolves to its original when read.

Since Ticks is never wider than the activity, a row's `visibility` is the narrowest of the activity and Ticks. Every read filters through `visibleTo(viewer)` on that column, plus blocks, take-downs and served accounts.

### Derived views, per viewer
All are computed live in `api/RouteViews.kt` from the rows the viewer may see. None is stored.
- **Ascents** (`feed.getRouteAscents`): rows for the route and its duplicates, less athletes hiding from leaderboards (but not the viewer's own), newest `started_on` first, sends before others on a day. Ascents and Climbers on `routeView` count the same set (sends, distinct authors). `getCragRoutes` serves each route's count from one grouped query.
- **Consensus** (`routeView.consensus`): per distinct author, their latest row's felt grade or else the given grade, grouped by grade. It's served only at 3 or more authors, so no single tick's felt grade is singled out.
- **First send** (`tickView.firstSend`): no earlier send of that route among the author's rows the viewer may see.
- **Pyramid** (`feed.getPyramid`, actor and period): the author's visible sends with a known `grade_index`. It keeps the first send per route and groups by system and grade, with route systems and boulder systems (`vScale`, `font`) apart. Each grade lists its routes.
- **Timeline summary:** `activityView.tickSummary` (count and hardest send's grade and system) comes from the same filter. Only `getActivity` hydrates the full `ticks` (`#tickView`: the tick, a `#routeViewBasic`, `firstSend`).

These follow the privacy invariant: what's derived from non-public ticks is served at the tick's own tier (rows) or as counts from rows the viewer may see. Statuses count every tier but reveal only the status.
- *Alternative considered:* consensus counted over every tick, as statuses are. Rejected: a grade bar with one or two Only me votes would reveal them. Per-viewer counting plus the 3-climber floor keeps it a count.

### Queries
All are in `feed` (generated):
- `getRoute` (uri): `routeView`, with record, status, crag basic view, ascents, climbers, consensus, and the viewer's best result.
- `getCragRoutes` (crag, style?, cursor): routes and `styleCounts`.
- `searchRoutes` (q, crag?).
- `checkRoute` (crag, name), signed-in only.
- `getRouteAscents` (route, cursor).
- `getPyramid` (actor, period `year` | `all`).

Proposed routes are served only to their author and their tickers. Every query applies the account-served and signed-out rules (`visibleTo(null)` gives Public-tier ticks only).

### Importer: `OsmData.routes()`
This runs after `crags()` in `extract-sites`. It reads named `climbing=route|route_bottom` nodes, ways (at the first node) and relation members. A route's crag is:
1. the crag relation or boulder field that holds it as a member or child;
2. else the nearest extracted crag whose radius holds its foot.

Orphans are counted in the report. Grades come from `climbing:grade:<system>` (the crag's system first, then the crags' order, with the same OSM key spellings). Style, length and pitches come from their tags. `publish-sites` publishes routes after their crags, as `feed.route` with rkey `osm-<type>-<id>`, through a new `importer.checkRoutes` that lists which rkeys exist and their CIDs, so re-imports update in place. The crag's strongRef uses the crag's current CID. When a crag is republished, its routes are republished with the new CID.
- *Alternative considered:* routes as a second import command. Rejected: a route needs its crag's extraction (areas, polygons), which `extract-sites` already holds in memory.

### Clients
- **Lexicon models:** generated. `TickResult`, `GradeScale`, and `DetailCategory.TICKS` with its texts ("Ticks", help "Which routes you climbed").
- **Data:** routes come through a new `RouteRepository` in `:core-data-sites`: get, crag routes, search, check, publish through the outbox, ascents and pyramid. The `site` domain's layer already depends on `activity`. Ticks ride on `ActivityRepository`'s edit as a field of the activity.
- **Screens:**
  - `RouteScreen` and `CragRoutesScreen` in `feature/site` (`-api`, `-presenter`, `-ui`).
  - `CreateRouteScreen` in `feature/site`: strips with a `PublishBar`, returning the new route to Edit activity as a Circuit result.
  - `ClimbingPyramidScreen` in `feature/profile`.
  - Each gets URLs in `:app-links` and samples in `:app-fixtures`.
- **Shared pieces in `:app-common-ui`:**
  - `GradeChip`.
  - `ResultChip` (send: ink outline; else outline variant).
  - `RouteRow`.
  - `ActivityFormTicks.kt`: the Routes strip, the Add route list and search, and the tick sheet with `AppSheetHeader`, `AppChoiceList` and a grade stepper.
  - `PyramidChart`, drawn from a Kotlin `PyramidChart` model in `:app-common-api` (`app.chart`), as the period bars are, so iOS draws the same bars.
- **Pages:**
  - The route page reuses the place page (`PlacePageLayout`, `PlaceSignView` with `PlaceSignLook.Crag`). `PlaceSign.grades` takes a single grade and the kicker "Sport route · 25 m".
  - The Grade card is a new card with the consensus bars.
  - The Ascents card reuses the boards' rank row without its rank (`showRank = false`) and the "you" tint.
  - The crag page gains the Routes card after Your visits, and the sign's Routes figure prefers `siteView.activeRoutes` (a new count, served with the crag) when it's above 0.
  - The activity page gains the Routes card after the Crag card. The feed card's figures read `tickSummary`. The profile gains the Climbing card after Goals.
- **iOS:** SwiftUI over the same presenters through Swift export:
  - `RoutePage`, `CragRoutesView`, `CreateRouteView`, `ClimbingPyramidView`;
  - `GradeChip`, `ResultChip` and `PyramidChartView` in `Design/`;
  - the Routes strip and tick sheet in `ActivityForm.swift`;
  - the Routes card in `ActivityPageCards.swift`, the Climbing card in `ProfilePage.swift`.

### Strings and fixtures
New strings go in `strings.xml`, then `generateIosResources`:
- results and their one-line meanings;
- styles (Aid, Ice, Mixed added);
- Routes, Hardest send, New, Ascents, Climbers;
- the Grade card's lines, the pyramid's figures and "Easier";
- the strip's lines and the form's labels;
- the Ticks category.

Samples: `RouteSamples` (route, proposed route, no consensus, boulder problem), `CragRoutesSamples`, `PyramidSamples` (routes, boulders, empty), and in the edit and detail samples, ticks and tick sheet states.

## Risks / Trade-offs

- **[OSM route coverage is thin and uneven]** → Athlete-added routes fill gaps, and the crag sign keeps OSM's count until route records exist.
- **[Grade strings vary]** → Unparsed grades show as written and sort last. The scale can learn new spellings without rewriting records.
- **[Route duplicates under different names]** ("Chris Snyder" vs "Return of Chris Snyder") → Only exact normalized names merge. A later change can add operator merges on the admin site.
- **[A crag republished with a new CID]** leaves routes' strongRefs pointing at the old CID → Routes are resolved by the crag's URI. The CID is informational, and the importer republishes routes with their crag.
- **[Tick lists inflate the activity record]** → At most 100 ticks with notes of at most 280 graphemes is well under the record size limit. Notes are counted in `LexiconMirrorTest`'s size check.
- **[Released apps]** `AtJson` ignores unknown keys, so an older app that saves an edit to a climb rewrites its record without `ticks`, as it would drop the crag pick. Older apps also show no Ticks row in Who sees it. → The same stance as earlier additive fields: clients ship together and the store builds update.
- **[Per-viewer counting costs]** → Ascents and consensus are grouped queries on `route_ticks(route_uri, visibility)` with an index on `(route_uri, author_did)`. Pyramids query `(author_did, is_send)`.

## Migration Plan

1. **Lexicons first:** add the record, the queries and the fields. All are additive.
2. **AppView:** the migration takes the next free Flyway version at build time. V122 is the latest on main; water-spots and lap-tracks claim the next ones, so check first. It adds `routes` and `route_ticks` with their indexes. Then deploy the indexer, the status pass and the queries.
3. **Backfill:** none for ticks (new data). Routes come from running `extract-sites` and `publish-sites` per region with climbing.
4. **Clients ship after the AppView.**

Rollback: an older AppView ignores `feed.route` and `ticks`, and the new tables are harmless to it.
