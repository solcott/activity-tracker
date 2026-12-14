# Design

## Context

Every place is one `feed.site` with a kind (`generic-sites`). Each kind's settings (`SiteKinds`, `SiteKindSettings` in `appview/index`) give its radius, duplicates, activation, archiving, the sports it admits and its `VisitRule` (`ENTRY`, `APPROACH`, `DWELL`). Visits live in `site_visits` keyed by `(activity_uri, site_uri)`; `activityView.site` names an entry or dwell visit at the narrowest of the activity's tier and Map's.

`climbing-crags` added the pattern this change copies most:
- an athlete's pick (`feed.activity#crag`, `#cragPick { site? }`), a Map-category summary field (`DetailCategory.SUMMARY_FIELDS`): on the public record only when Map is at the activity's tier, else on the Map tier's `feed.activityDetails`;
- the AppView applies it in the `track` job, or a `crag` job when only the pick changes, with live, sport, consent and 2 km checks; without a usable track the pick alone gives the visit;
- the Crag strip (`ActivityFormCrag.kt`, iOS `ActivityForm.swift`) in Edit activity's About card, fed by the owner-only `feed.getActivityCrags`.

What doesn't exist yet:
- **A place for a session with no track.** Map is offered only when an activity has map data (`feed/detail-visibility`, "Categories chosen for each activity"), so a pool swim logged from a watch has no Map category to hold a pick.
- **A picker that uses the device's location.** `PlaceLocator` (`core/location`) gives one fix for map browse: `TrackerPlaceLocator` on phones, `DesktopPlaceLocator` on desktop, none on web. No form uses it.
- **Per-sport counts on a site.** Regulars (`getSiteRegulars`) and the site's visits (`getSiteVisits`) take no sport.
- **Indoor places in the importer.** `extract-sites` reads the full region extract (`segment-import.sh` passes the region's `.osm.pbf`, clipped to `SITES_BBOX` when set), so the trails filter `segment-fetch.sh` builds, which lap-tracks widened to `leisure=sports_centre`/`stadium`/`track`, doesn't limit it. Lap tracks leave indoor tracks out (`segments/trail-candidates`), so a venue's indoor track never overlaps a lap-track segment.

The design round's picks (1B, 2B with 2A's Your sessions here, 3A, 4A, 5B) are the site page's surface brief, "Venue round" (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`); the sketch is `.impeccable/mocks/decision/indoor-venues-details.html`.

## Goals / Non-Goals

**Goals:**
- `venue` as a kind, imported from OSM with its facilities.
- A venue visit only from the athlete's pick, suggested from a track's start but never derived.
- The Venue strip with your venues, a one-time location ask and search.
- The steel sign with facility chips, the Sports here card that narrows Regulars and Activities, and the venue on the activity page, story and feed card.

**Non-Goals:**
- Gym route setting or gym-route ticks (settled with the user: none here, and `climbing-route-ticks` stays outdoor).
- Athletes creating venues (open question 2): venues come from OSM only.
- Pool length detection from the venue; fitness centres without climbing; outdoor pools' and rinks' conditions.
- A venue layer in site browse beyond what kind filtering already gives.

## Decisions

### `venue` kind settings
`SiteKinds.VENUE`:
- radius 15–500 m, 60 m by default;
- a 40 m duplicate distance;
- the matcher's count of athletes to become active, and 180 days to archive (importer sites are active from indexing);
- sports: `climb`, `swim`, `waterFitness`, `dive` (pool sub-sports only), `iceSkate`, `curling`, `iceHockey` and `run`, with open-water swims, treadmill runs and outdoor dives left out;
- a new `VisitRule.PICK`: no visit from the track;
- not created by athletes.

Which of those sports a particular venue admits depends on its facilities: `VenueFacility.admits(sport, subSport)` in `core/lexicon`, shared by the apps and the AppView:

| Facility | Admits |
|---|---|
| `climbing`, `bouldering` | Climb, any sub-sport |
| `pool` | Swim (Pool or none), Water fitness, Dive (Pool, Pool apnea) |
| `iceRink` | Ice skate, Curling, Ice hockey |
| `indoorTrack` | Run (Indoor track or none) |

- *Alternative considered:* a kind per facility (`pool`, `rink`, `gym`). Rejected: a rec centre holding a pool and a rink would be two sites at one door, and the sign's chips already say what each holds.

### Venue details on the record
`feed.site` gains optional `venue` (`feed.defs#siteVenue`), read only on venues:
- `facilities`: an array of the open enum `venueFacility` (`climbing`, `bouldering`, `pool`, `iceRink`, `indoorTrack`), 1 to 5;
- `poolLength`: whole centimetres (1000 to 10000), from OSM, absent when unknown.

The AppView serves the record whole in `siteView`, so it needs no column for the record; a `site_venue_facilities` table indexes facilities for search. `feed` is generated, so the JSON is the model edit.

### Extraction (`OsmVenues.kt`)
A pass over nodes, ways and relations in `OsmData`:
- **Containers:** a named `leisure=sports_centre` or `leisure=fitness_centre` is a venue when it holds, or is tagged as, a facility below. It takes the facilities of everything inside it.
- **Climbing:** `sport=climbing` (or `climbing` in a `;` list) on a sports or fitness centre gives `climbing`; `climbing:boulder=yes` adds `bouldering`; a centre whose only climbing is bouldering (`climbing:boulder=yes` with `climbing:toprope` or `climbing:sport` tagged `no` and neither tagged yes) gives `bouldering` alone; with neither tagged, it gives both.
- **Pool:** `leisure=swimming_pool`, or `sport=swimming` on a sports centre, gives `pool`. A pool tagged `access=private`, `access=no` or `access=customers`; or, unless tagged `access=yes` or `access=public`, in a house, apartment or hotel building, or in a residential landuse when it lies in no named centre (a rec centre in a neighbourhood's residential area keeps its pool); or tagged `swimming_pool=wading|plunge|hot_tub|reflecting`, gives nothing. `length` in metres becomes `poolLength`.
- **Rink:** `leisure=ice_rink` gives `iceRink`.
- **Indoor track:** `leisure=track` with `indoor=yes` gives `indoorTrack`.
- **Standalone:** a named pool, rink or indoor track outside any named centre is its own venue. An unnamed one outside a centre gives nothing.
- **Placement:** a way or relation at its centroid; the radius is half its bounding box's diagonal, clamped to the kind's bounds; a node takes the default.
- **Ids:** `osm-node-N`, `osm-way-N`, `osm-relation-N` of the container, as other sites.

`publish-sites` writes `venue`. The osmium trails filter is unchanged; the `segment-import` skill notes why.

### The athlete's pick
`feed.activity` and `feed.activityDetails` gain optional `venue` (`#venuePick { site? }`), exactly as `crag`:
- a `site` names the picked venue; an empty pick says "not at a venue";
- `DetailCategory.SUMMARY_FIELDS` adds it to Map. On the public record only when Map is at the activity's tier, where the polyline would be; otherwise on the Map tier's details record in the athlete's space. The proposal's "never in a public record" holds for every activity whose Map is narrower than Public; a Public activity with Public Map already shows where it was.
- **Map has data when a pick names a site.** "Categories chosen for each activity" gains the venue pick as Map data, as gear counts for Gear, so a pool swim with no GPS is offered Map once it has a venue, prefilled from the athlete's Map default.

The AppView reads the pick from the record or the Map tier's details record. A `venue` job (queued when only the pick changes, and run in the `track` job) gives the visit when:
- it names a live venue whose facilities admit the sport;
- the athlete's segment matching is on;
- and, with a usable track, the venue's centre is within 2 km of it.

Otherwise there's no venue visit: `PICK` derives nothing from the track. The visit's tier is the narrowest of the activity's and Map's, and `reached_s` and `inside_s` are null. `activityView.site` serves it.
- *Alternative considered:* a separate link record in the tier's space. Rejected, as for crags: the splitter and Map's tier already govern it.
- *Alternative considered:* generalising `crag` and `venue` into one `site` pick. Rejected: released apps read `crag`, and a climb at a crag and a pool swim never share a picker.

### The track-start suggestion (open question 1: suggest only)
`feed.getActivityVenues(activity)`, owner only, returns:
- `yours`: up to 10 live venues the athlete has a venue visit at, at any tier, whose facilities admit the activity's sport, with their session counts, most first;
- `trackStart`: the live venue whose radius holds the first position of the activity's usable segment track, when its facilities admit the sport. Segment tracks have privacy zones cut out, so a start inside a zone suggests nothing.

The open strip puts `trackStart` first, marked "Your track starts here". Nothing is visited until the athlete picks it.

### The Venue strip and the one-time location ask
`ActivityFormVenueStrip` in `:app-common-ui` and iOS `ActivityFormVenueStrip` in `ActivityForm.swift`, after Title in the About card, for sports some facility admits. It shows Map's audience on its row, as every detail row does.
- **Closed:** "Northwest Aquatics · your pick", or "None".
- **Open:** the track-start venue; Your venues ("Pool · 14 sessions"); the Nearby row; None; Search venues (`feed.searchSiteNames`, kind `venue`, the sport's facilities, `near` the last fix when there is one).
- **Nearby:** the row names the sport's noun ("Find pools near you", "climbing gyms", "rinks", "tracks") over "Uses your location once to list venues. It isn't saved or shared." Tapping "Use my location" asks `PlaceLocator` for one fix (the OS prompt shows then, iOS offering Allow Once). The presenter rounds the fix to 0.01° and calls `feed.searchSites` with kind `venue`, the sport's facilities and a box 25 km each way, pages up to 100 venues, and lists them nearest first by distance from the fix. The fix lives in the presenter's state only and is dropped when the strip closes; it is never written, queued or sent anywhere else.
- **Refused or no fix:** one line, "Location is off. Search by name below.", and no second ask while the editor is open. None within 25 km: "No pools mapped near you."
- **Web:** `PlaceLocator` has no web binding, so there's no Nearby row.

`searchSites` and `searchSiteNames` gain `facilities` (any of), read only with kind `venue`. Saving names the change ("Venue") and writes the pick through `ActivityRepository`.
- *Alternative considered:* a new nearby query taking a point. Rejected: the box query exists, and a box carries no more than map browse already sends.

### The venue page
`SiteUi.kt` and iOS `SitePage` with `PlaceSignLook.Venue`:
- **Sign:** steel `#2C4757`, ink `#EAF1F5`, muted `#B4C8D3`, faint horizontal lines; the roof tile reading "Venue"; the kicker "Indoor venue"; a chip row (`PlaceSign.chips`, new) of each facility's glyph and word, "Pool 50 m" or "Pool 25 yd" with a length (yards when the length is a whole number of yards within 1 cm); figures Visits, This year, Athletes.
- **Your sessions here** as `mapSheetLead()`: `siteViewerState.visits` (count, first, latest, first this year), as the summit's Your summits. Absent with none.
- **Sports here:** `siteView.venueSports`, one `#venueSport { sport, visits }` per sport with at least one visit counted under the Regulars rule (visible visits, active venue, athletes who don't hide from leaderboards, off excluded tracks), most first. Each row shows the sport's icon, the facility that admits it, and the count.
- **The sport choice:** All plus each sport in Sports here, a segmented control for 2–4 sports and a menu button for more, none for one. It sets `sport` on `getSiteRegulars` and `getSiteVisits`, which both gain the parameter (an activity sport; only visits of that sport).
- **Regulars and Activities** follow, with no leader cards or leaderboards.

### On the activity, the story and the feed card
- A **Venue card** of one place row above Summits and passes: the steel swatch with the lead facility's glyph, the name, the facilities as its line; trailing the owner's session number there ("14th" over "your session"), from a new `activityView.siteSession`: which of the athlete's own visits to the venue this is, by start time, served to the athlete alone; others see nothing trailing.
- The **feed card** shows the venue where it shows a dive's site (item 4), and the activity page's story gains the venue's name first, with a 16 px swatch. Both read `activityView.site`, so both appear only where the visit is visible.

### Texts, samples and iOS
Strings in `:ui-resources` (kicker, facility words, the strip's lines, the ask's lines, Sports here, "your session"), glyphs `ic_venue_roof`, `ic_venue_hold`, `ic_venue_pool`, `ic_venue_skate`, `ic_venue_track` traced from the sketch, then `generateIosResources`. `SiteSamples` gains `venueGym`, `venueRecCentre` (pool and rink, three sports) and `venueNoSessions`; the edit samples gain `venuePicker`, `venuePickerNearby` and `venuePickerDenied`; feed and activity samples gain a pool swim at a venue.

## Risks / Trade-offs

- **[Picks inflate Regulars]** → One visit per activity, the 2 km check when a track exists, the facility check and matching consent. A pick without a track is the weakest signal, the same trust a manual crag pick gets.
- **[The Nearby box hints at where the athlete is]** → It's a query, not a record: rounded to about 1 km, kept only in the presenter, never stored. The AppView's request logging must not keep query strings for `searchSites` (task 4.4 checks it).
- **[Steel reads close to granite and dive navy]** → The swatch carries a facility glyph the others don't, and the finish review checks a mixed browse list in both themes.
- **[OSM private pools]** → Access and landuse rules drop them, and an unnamed pool outside a centre is never imported; the segment-import skill's per-region check samples them.
- **[Older apps editing an activity drop `venue`]** → `AtJson` ignores unknown keys, as with `crag`: an older app's edit loses the pick. Same accepted risk as crags.
- **[Matching off means no visit]** → The strip still saves the pick, and with matching off its closed line adds "Counts once segment matching is on", a new string (the Crag strip has none; adding it there is a follow-up).

## Migration Plan

1. The migration: the next free Flyway version after V126 (climbing-route-ticks' claim), so **V127**, renumbered at merge if another branch takes it: `site_venue_facilities (site_uri, facility)`, and `activity_venue_starts` (an activity's track-start venue, which only the track job can read from the blob, for `getActivityVenues`; dropped with segment use). `site_visits` needs no change. The `crag` and `venue` jobs share one handler that places both picks, since each clears its activity's pick visits.
2. Ship the lexicons, then the AppView (it ignores `venue` sites until it knows the kind), then the apps, then `publish-sites` for the region.
3. Rollback: the apps hide the strip with the kind unknown; the importer's records stay public and harmless.
