# Design

## Context

`generic-sites` made every place one `feed.site` with a kind, whose settings (`SiteKinds`, `SiteKindSettings`) decide its radius, duplicates, activation, archive delay, admitted sports and visit rule (`VisitRule`, today only `ENTRY`). Visits come from the matcher's `track` job (`SegmentMatcher.replaceVisit`): it deletes the activity's visit and inserts at most one, to the live site nearest the track's entry. `site_visits` is keyed by `activity_uri` alone, and `activityView.site` names that one site. The site page (`SiteUi.kt`, iOS `SitePage`) takes its sign's look and kicker from the kind through `signLookOf`/`kickerOf`, with `PlaceSignLook` holding Trail, Paved and Dive. The importer's `extract-sites` reads OSM dive tags only, and `publish-sites` checks duplicates through `importer.checkSites` by kind.

The design round chose direction C (granite board with an elevation tile). Its contract is the surface brief `.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`.

## Goals / Non-Goals

**Goals:**
- Add `summit` and `pass` as kinds with no change to how dive sites behave.
- Several visits per activity, one per site, for approach-rule kinds only.
- One new sign look, shared by both kinds, in Compose and SwiftUI.

**Non-Goals:**
- A map browse layer or search filter for summits (sites are reached from activities, links and name search; a browse layer is its own change).
- Peak lists, badges, prominence, and athletes creating summits.
- Recomputing old visits for dive sites: the entry rule is untouched.

## Decisions

### Two kinds, one rule
`summit` and `pass` are separate kinds so each keeps its own duplicate distance, kicker and glyph, but they share every other setting and one new `VisitRule.APPROACH`. A single `summit` kind with a subtype field was rejected: the kind already is that field, and a later `crag` or `spot` change adds kinds the same way.

### Closest approach measured to the track's line
`APPROACH` takes the track's cells (already recorded in `segment_track_cells`), reads live approach-rule sites of admitted kinds in those cells, and for each finds the first piece segment whose distance to the centre (`SegmentGeometry`'s point-to-segment distance, the one the pass corridor uses) is within the site's radius. The visit's offset is the interpolated time at that closest point, in whole seconds. Testing positions only was rejected: a 1 Hz ride at 10 m/s steps 10 m, and a 5 s smart-recording hike can step 30 m or more, so a 30 m radius would miss real summits.

### Visits keyed by activity and site
A new migration re-keys `site_visits` to `(activity_uri, site_uri)` and adds `reached_s` (nullable; the entry rule leaves it null). The entry rule still writes at most one row per activity, so the dive views are unchanged; `replaceVisit` becomes "delete the activity's visits, then insert per rule". The version is V118 or later: main holds V116 and the club-goals change has claimed V117 (`MigrationVersionsTest` and the shared dev database's rules apply).

### `activityView.sitesReached` beside `site`
`site` keeps its one-site meaning for entry-rule kinds (and `diveSite` stays its alias). Approach-rule visits go in a new `sitesReached` array of `#siteReach { site: #siteViewBasic, elevation?, reachedAfter }`, ordered by `reachedAfter`, at most 50, each filtered by the visit's tier as `site` is. Putting summits into `site` was rejected: released apps read it as "the dive site", and a list doesn't fit a single ref.

### Sign counts and the viewer's log on `getSite`
`siteView` gains `visitCounts { visits, thisYear, athletes }`, computed with the Regulars predicate (`boardRowsVisibleTo`-style tier checks plus the two leaderboard consent checks) and served only for active sites. `siteViewerState` gains `visits { count, firstOn, latestOn, firstThisYearOn? }` for the signed-in viewer's own visits, all of which they may see. Both are served by `getSite` only. A separate query was rejected: the page needs both on first paint, and the sheet's lead card (`mapSheetLead()`) is Your summits.

### Elevation on the record
`feed.site` gains optional `elevation` (integer metres, -500 to 9000). `feed` is a generated namespace, so the lexicon JSON is the only model edit; the AppView stores it in `sites.elevation_m` and serves it through the record. OSM `ele` is parsed as plain metres; anything with units or text is dropped instead of guessed.

### Sign look
`PlaceSignLook.Summit` covers both kinds: granite `PlaceSignColors.Summit` (`#3D4148`, ink `#F4F4F2`, muted `#C4C8CE`), engraved contour rings drawn behind like the trail's groove, and an elevation tile in the mark's slot (`PlaceSign.elevation`, `glyph` peak or saddle). iOS mirrors it in `PlaceSignStyle` and `PlaceSignView.swift`. DESIGN.md's Place sign section gains the granite look at the finish.

### GNIS as a second source in `extract-sites`
`extract-sites --gnis <DomesticNames file>` reads the pipe-delimited GNIS file, keeps class Summit, and drops any within 100 m of an OSM summit already in the batch, before the AppView's own duplicate check at publish. Ids are `gnis-<feature id>`. Region presets in the US name the file.

## Risks / Trade-offs

- [Visit volume: a long ridge day or a dense peak region writes many rows] → One row per site per activity, sites read by the track's cells only, and the matcher already batches a track's writes in one transaction.
- [Summits on roads near towns reached by commutes] → Admitted sports include `ride`; a named-only import and the 30 m radius keep false visits to people who really went there.
- [OSM peaks mapped off the true top by tens of metres] → The radius allows 10–100 m per site, so a later import can widen one without a schema change.
- [Migration conflicts with other branches] → Take the next free version at build time and say so in the commit.
- [Released apps don't know `summit`] → They show an unknown kind as a plain place, and ignore `sitesReached`.

## Migration Plan

Deploy the AppView first (new kinds, the migration, the matcher rule), then queue every usable track's `track` job from the admin site's Queues page so past activities gain visits, then run `extract-sites` and `publish-sites` for the regions in turn. Rollback: the importer's summits stay published but an older AppView drops their kind; the migration's extra key column is harmless to it.
