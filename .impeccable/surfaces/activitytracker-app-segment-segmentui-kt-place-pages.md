---
version: 1
slug: "activitytracker-app-segment-segmentui-kt-place-pages"
primary_target: "feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentUi.kt"
related_targets: ["feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/PathUi.kt","feature/divesite/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/divesite/DiveSiteUi.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/PlaceSignView.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/MapSheetLayout.kt","iosApp/iosApp/Screens/SegmentPage.swift","iosApp/iosApp/Screens/PathPage.swift","iosApp/iosApp/Screens/DiveSitePage.swift","iosApp/iosApp/Design/PlaceSignView.swift","iosApp/iosApp/Design/MapSheetLayout.swift","feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/SiteUi.kt","iosApp/iosApp/Screens/SitePage.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/PlaceRow.kt","iosApp/iosApp/Design/PlaceRow.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/SegmentsMap.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityMap.kt","iosApp/iosApp/Screens/SegmentsMapView.swift","iosApp/iosApp/Screens/RouteMapView.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/MapBrowseLayout.kt","iosApp/iosApp/Screens/MapBrowse.swift"]
---

# Place pages: segment, trail and dive site

Mode: Operate. Audience: a rider or diver at or planning a place, on a phone at the trailhead or on a wide screen. Job: know at a glance what this place is, how hard, whether it's open and its numbers, then read the boards, efforts, conditions and details. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every behaviour in `segments/segment-page`, `segments/path-page` and the dive-site specs stays; OpenSpec change `trailhead-place-pages`.

## Direction contract

THESIS: Every place page is the trailhead board itself: the map fills the page and a sheet over it is headed by the place's sign, coloured by what the place is underfoot, so the name, rating, status and numbers read as one signboard and the bar says nothing twice.

OWN-WORLD: Park-brown board with cream lettering and a routed groove for trails and unpaved segments, rating shapes on a cream plate; asphalt with white edge lines and a dashed yellow centre line between name and figures for paved trails and roads; dive-flag navy with a drawn red-and-white diver-down flag for dive sites. Sign colours stay on the sign, the same in light and dark; below the sign, the system's plain cards and strips.

FIRST VIEWPORT (phone): the map full bleed under the bar (back and Star, no title); the sheet open halfway, its grabber on the sign; the sign's kicker, name, status badge and up to four figures; the first card of the list under it.

FORM: map and sheet (the "post" option), sign colours chosen 2026-12-07: public-lands brown for dirt, mixed and unknown; ink-sign asphalt for paved (80% or more) and roads of unknown surface; dive navy with the big flag. Routed groove kept.

Signature interaction: the sheet drags between the sign alone, halfway and full; the sign stays at its top while the list scrolls under it; the map frames the place above the sheet.

Decisions taken while building:
- The Middle detent stays at half the height, not the sign plus the first card: a measured first card made the sheet jump as content loaded.
- A dive site's Conditions card says "From N dives" without "latest": the lexicon holds no latest dive date.
- A trail's climb moved from the dropped summary line to under the profile's heading.

## Lap round (lap-tracks, 2026-12-12)

Mode: Operate, inside the locked Trailhead Board. The round adds lap tracks (segments of kind `track`: running tracks, velodromes, pump and BMX tracks, race circuits) to the segment page, its leaderboard and the activity page; the direction contract above stands. Related targets added: `feature/segment/ui/.../SegmentLeaderboardUi.kt`, `feature/detail/ui/.../ActivitySegmentsUi.kt`, `iosApp/iosApp/Screens/SegmentLeaderboardView.swift`, the iOS activity page's segments section.

Picks from `.impeccable/mocks/decision/lap-tracks-details.html` (the recommended A options, chosen 2026-12-12):
1. **A · Track surfaces.** Three track signs beside the place signs: a running track's terracotta tartan (`#9C3B26`, ink `#FFF4EE`) with white lane lines in the row the paved sign gives its centre line; a paved velodrome or circuit on the asphalt board with a red-and-white kerb band in that row; a dirt pump or BMX track on the trail's park brown. The tile is a lap oval over the lap length ("400 m"). The kicker is the track's kind then its sport group ("Running track · Run", "Velodrome · Ride", "Pump track · Ride", "Circuit · Motor"). Tartan and kerb red stay on the sign, apart from the error red and the rating colours.
2. **A · A short track has no boards row.** Its efforts part is headed "Your sessions" and ends with the muted line "Laps on tracks under 800 m aren't ranked: GPS can't time them fairly.", standing alone when there are none (the snowmobile precedent). The sign shows the lap alone.
3. **A · Best laps to tenths.** Lap times are kept in milliseconds and shown and ranked to tenths ("52.8", "1:52.4"); each row has a muted "of 18 laps" under its time; the board is titled "Best laps". Chips, ties, the pinned place and its gap ("+3.4 behind first") are the existing board's.
4. **A · A Tracks card after Segments**, like Lifts: each track once, the sign's 20px swatch holding the lap oval, the name, the kind and the lap count ("Circuit · 15 laps · 14:31 on track"); a ranked track trails its best lap with PR and its top-10 rank, any other trails its time on track. A row opens the track's page.
5. **A · A short track never shows a lap time**, to anyone: its sessions show laps and time on track only.

Product picks in the same round (not in the sketch):
- Circuits (`motor`) are recognised, never ranked, whatever their length: no board, Mayor, PR or rank, because they're mostly private, paid venues. GPS times their long laps well, so their sessions show the best lap, with the muted line "Circuit laps aren't ranked." in place of the short-track line.
- The `motor` group is matched by Motorcycle and two new Motorsports types, Karting and Car track day.
- Pump and BMX tracks record time on the track only: no laps, no lap time, never ranked.
- Short tracks are never ranked from recorded laps in this change.

### Finish review (2026-12-13)

Verdict: ship with fixes, all applied. Reviewed on the Compose screenshot references and the iOS snapshots, light and dark, against the sketch and the picks above.
- Kept as built: the three track surfaces with their band in the centre-line row, the inverted lap-oval tile, the "Best laps" board with "of N laps" and the gap to the tenth, "Your sessions" ending in the unranked line, and a pump track's row naming its kind alone with its time trailing.
- Fixed: the samples showed the 400 m Highland High Track ranked, with a board, a lap time and a rank, which picks 2 and 5 rule out. It is now unranked (laps and time on track, the short-track line), and the ranked examples (the page's Best laps card with its leader, the Best laps board, the Tracks card's ranked row) moved to the 3.6 km Riverside Cycle Circuit. The sample ride's Tracks card is the cycle circuit, the velodrome and the pump track.
- Fixed: the tartan's name reached 6.3:1, short of DESIGN.md's 7:1 for a sign's name; the panel is now `#8F3522` (7.2:1 with `#FFF4EE`, muted `#F5D5C8` 5.6:1), on both platforms, and the 7:1 test covers it.
- Checked: a kart circuit's sessions end with "Circuit laps aren't ranked." (UI tests on both platforms).

## Amenities round (nearby-amenities, 2026-12-13)

Mode: Operate, inside the locked Trailhead Board. The round adds OpenStreetMap amenities (trailheads, parking, drinking water, toilets, shelters, huts, viewpoints, waterfalls, bike repair stations, slipways and boat launches, dive centres; later whitewater put-ins, take-outs and portages) beside places: the trail and segment pages, any site page (dive centres on a dive site), their maps and map browse. Amenities are reference data: no page, visits, boards or creation, and they never compete with the sign, which keeps every figure. Related targets added: `feature/site/ui/.../SiteUi.kt`, `iosApp/iosApp/Screens/SitePage.swift`, `PlaceRow` (Compose and iOS), `SegmentsMap.kt`, `ActivityMap.kt`, iOS `SegmentsMapView.swift` and `RouteMapView.swift`, `MapBrowseLayout.kt` and iOS `MapBrowse.swift`.

Picks from `.impeccable/mocks/decision/nearby-amenities-details.html` (all the recommended A options, chosen 2026-12-13):
1. **A · An "Along the way" card of place rows** on the trail page, after Conditions and the official photo and description, before Trail details. Each row is a place row: the kind's glyph in ink on a 26px neutral tile (never a sign colour, violet, amber or a water blue), the name or, unnamed, the kind ("Drinking water"), a muted line of the kind and its useful tags ("Seasonal · May–Oct", "Trailhead · Parking · Fee"), and the distance from the start trailing as value over unit. Five rows, then "Show all 8". The heading carries the count. No card when there are none.
2. **A · Glyph discs from street zoom.** On the page's map each amenity is a 24px disc in the surface colour with its glyph in ink and the small shadow of the cave line arrow's mark, drawn from about zoom 14 and always for the selected one. Not read on the map; the rows carry them.
3. **A · Selecting one frames it and opens its row in place.** The map and list share the page's selection: a row frames its disc, a disc selects its row. The selected row opens key and value lines for its useful tags (water quality, season or opening hours, fee, website and phone for a centre) and one outlined Directions that hands the point to the system's maps. Tapping again closes it. No second sheet, no page.
4. **A · "3.2" over "mi in".** Within 150 m of the start or end the value reads Start or End; more than 50 m from the line the muted line adds "0.1 mi off trail" ("off segment"). Read as one phrase: "Drinking water, seasonal, 3.2 miles in".
5. **A · The same card on the Segment page, after the profile,** measured along the segment in its direction; boards, efforts and the sheet's lead are unchanged. The segment's map gets the same discs.
6. **A · "Dive centres nearby" on a dive site's page,** a card of place rows before the Names and About strips: dive centres within the site kind's reach (20 km for dive sites), nearest first, up to five, trailing "6.2" over "mi away", then boat launches and parking near the entry. Selecting one behaves as on a trail. Summits, passes and crags show trailheads and parking the same way, headed "Nearby".
7. **A · Discs on map browse at street zoom,** never in the list or its count. Tapping one pins the browse card with its lines and Directions and no Open. Trails & roads shows the trail kinds; Dive sites shows dive centres and boat launches.

Product picks in the same round (not in the sketch):
- Amenities are AppView reference data, loaded per region by the importer as boundaries are, never repo records.
- A region's import replaces its amenities, so one OpenStreetMap removes leaves at the next import. Rows credit "© OpenStreetMap contributors" through the page's data credit.
- Athletes can't report a dry source in this change; a later trail-reports tag may.

### Finish review (2026-12-14)

Verdict: ship with fixes, all applied. Reviewed on the Compose screenshot references and the iOS snapshots, light and dark, against the sketch and picks 1-7. Picks 1-7 are built on both platforms.
- Kept as built: amenities stay quiet reference data beside the sign: neutral ink tiles, the trailing value over its unit with Start and End, the row opening in place with Directions, no page and no Open. iOS SF Symbols (the eye for Viewpoint), disclosure chevrons, Google Maps for Directions and the "From OpenStreetMap, updated Dec 2026" source line are accepted adaptations.
- Fixed: iOS drew no amenity discs on the trail page's and browse's sketch maps; `SegmentsSketch` now draws the selected disc and, below the street-zoom span, the others (snapshots re-recorded).
- Fixed: OpenStreetMap was credited twice on the trail and segment pages; the card's own credit now shows only where the page credits another source (site pages), and the Compose enlarged segment map's credit sits under the pinned amenity card, not inside it.
- Fixed: on a phone the selected disc fell under the half sheet in the Compose preview; the stand-in now fits above the covered bottom, as the live map already did.
- Fixed: wide SF Symbols (the hut's lodge) filled the iOS tile edge to edge; glyphs now sit in a 16pt box on the 26pt tile and about 60% of the disc.
- Fixed: Compose "Show all 8" reads as the app's text action (primary, label weight), as on iOS.
- Fixed: unselected discs vanished on the dark map; they carry a hairline `outlineVariant` ring.
- Fixed: the trail and dive site cards drew two divider treatments; both use full-bleed dividers and one selection band.
- Fixed: a hut's muted line repeated its kind ("Hut · Wilderness hut"); it reads "Wilderness hut".
- Open from before this round: the locked direction contract's FORM has no `seed:` reference.

## Whitewater round (whitewater-sections, 2026-12-14)

Mode: Operate, inside the locked Trailhead Board. The round brings whitewater river sections (a named stretch of river from put-in to take-out, run downstream only, with a class from I to VI, named rapids and a gauge flow) onto the Trail page, its map and map browse. A section is a path of kind `river` (shown as "Section"; `feed.path`'s `sections` already names a trail family's folds), so it opens as any trail does; nothing about other trails changes. Related targets unchanged; the browse row's wording is recorded in the map browse brief's Whitewater round.

Picks from `.impeccable/mocks/decision/whitewater-sections-details.html` (chosen 2026-12-14):
1. **A · The water sign, with current lines.** A section takes the water sign's sea-glass board (`#0B5563`, foam ink `#EAF6F4`, muted `#A9D2CD`), its swell arcs swapped for long current lines running across the board (white at about 10%), so water places share one board and a section still reads apart from a surf spot. The mark is the class tile, the crag's grade tile in foam: the section's class over the hardest rapid's in parentheses ("III" over "(IV)"), the class alone when the hardest is the same or unknown, the river glyph alone when no class is known; read as one phrase ("Class III, hardest rapid IV"). Kicker "Whitewater · Paddle". Figures: Length, Gradient (ft/mi, or m/km in metric; left out without a terrain profile) and Rapids (left out at zero). In rows the section's swatch is sea glass holding the river glyph (a spot's holds the wave). Light and dark alike. The class is Roman numerals in the sign's ink; it never takes the trail-sign green, blue or black.
2. **A · The flow leads the one Conditions card.** Under an official status band when there is one, above paddlers' reports: the verdict word (Low, Runnable or High, ink, semibold), the figure (cfs, or m³/s in metric, bold) and the trend muted at the trailing end (Rising, Falling or Steady over the last six hours); then the range bar (a neutral track, the runnable range a deeper neutral, the reading an ink marker ringed in the card's surface) with "Low", the range and "High" under it; then the muted gauge line "USGS gauge · <gauge name> · 25 min ago", which opens the gauge's USGS page. States: stale (no reading in 3 hours): the figure muted, "Last reading 7 hours ago · USGS gauge · <name>", no word, trend or bar; no runnable range: figure and trend, no word or bar; a section with no gauge: the muted line "No flow gauge for this section.". Low, runnable and high are words, never red, amber, green or violet.
3. **B · A Rapids card, then Along the way.** On a section, a "Rapids" card (heading with the count) after Conditions and the official photo and description, before Along the way: place rows down the river, each leading with the rapid's class numeral (bold, ink) on the 26px neutral tile where an amenity has its glyph (an unknown class shows the rapid glyph), the name or "Rapid", a muted line ("Rapid" when named), and "8.6" over "mi in" trailing. Five rows, then "Show all 11". Selecting one frames its disc and opens the row in place (class, OSM's description) with no Directions. The Along the way card follows unchanged and lists the put-ins ("Put-in"), take-outs ("Take-out"), shared ones ("Put-in and take-out") and portages as amenity rows, Start and End at the ends.
4. **B · Class and today's flow on browse rows** (recorded in the map browse brief).
5. **A · Class discs for rapids, downstream chevrons.** On the page's map (and the enlarged map and map browse at street zoom), a rapid's disc holds its class numeral in ink (the rapid glyph when unknown); put-ins, take-outs and portages hold their glyphs, as amenities do; the selected disc takes the violet selection ring. Small chevrons in the surface colour along the section's line point downstream, spaced along it and drawn from about zoom 12. The line itself is drawn as any trail's.

Product picks in the same round (not in the sketch):
- Flow comes from the AppView, never from clients straight to USGS: the AppView polls USGS's Water Data API, keeps the readings and serves them in the path view.
- Runnable ranges come from the operator's gauge mapping file only; stewards and paddlers' reports may set them in a later change. American Whitewater's data isn't used.

Finish review, 2026-12-15 (`impeccable-finish-reviewer`, Compose captures and iOS 26.0 snapshots, light and dark): faithful to 1A, 2A, 3B, 4B and 5A on Compose; the sign, the flow block in all six states, the Rapids card and its in-place selection, Along the way's river amenities, browse's Section line and pinned rapid card, and the map's class discs and downstream chevrons match the decision comp without colouring class or flow. iOS matched the sign, flow, Rapids card and browse one for one but fell short on the map's marks. Disposition: fix, with five material fixes, all applied the same day: iOS draws the shared put-in, take-out, shared and portage drawables (not generic arrow and walking symbols) in rows and discs; the iOS page stand-ins draw every disc with its numeral and the selected ring; the gauge line's age never breaks (no-break spaces in the shared strings); the river amenity rows have their own place-row capture; and crowded discs give way by priority (selected, then higher class) instead of overlapping. Parity left for later: iOS's grey selected-row shading against Compose's violet tint (the existing amenity section's behaviour). Out of scope: the sign's kicker (every sign in the locked direction has one) and a closed section still reading Runnable (the contract keeps the flow verdict apart from an official closure).
