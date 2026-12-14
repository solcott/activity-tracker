---
version: 1
slug: "olcott-activitytracker-app-site-siteui-kt-d7aca435"
primary_target: "feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/SiteUi.kt"
related_targets: ["iosApp/iosApp/Screens/SitePage.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/PlaceSignView.kt","iosApp/iosApp/Design/PlaceSignView.swift","iosApp/iosApp/Design/PlaceSignStyle.swift","ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/theme/PlaceSignColors.kt","feature/detail/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/detail/ActivityDetailUi.kt","iosApp/iosApp/Screens/ActivityPage.swift","iosApp/iosApp/Screens/ActivityPageCards.swift","feature/edit/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/edit/EditActivityUi.kt","iosApp/iosApp/Screens/EditActivityView.swift","feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/CreateSiteUi.kt","iosApp/iosApp/Screens/CreateSiteView.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityCard.kt","iosApp/iosApp/Screens/ActivityCardView.swift"]
---

# Places: the summit and pass page, and an activity's Summits and passes card

Mode: Operate. Audience: a hiker, mountain runner, ski tourer, mountaineer or road cyclist looking at a summit or col they just reached or are planning, on a phone right after the activity or on a wide screen while planning. Job: see how high it is, how often they've been up and when, who goes up most, and the visits they may see; on an activity, see which summits and passes it reached and open one. Constraints: Compose (Android, desktop, web) and SwiftUI, each in its idiom; the page is the shared site page (`SiteUi.kt`, iOS `SitePage`) with the place page anatomy (map, sheet headed by the sign, `mapSheetLead()`), and its cards and rows come from the place pages (Stat Blocks, `PlaceRow`, the leader cards, strips); every behaviour in `sites/summits`, `sites/site-kinds`, `sites/site-regulars`, `sites/site-visits` stays; OpenSpec change `peaks-and-passes`.

## Direction contract

THESIS: A summit's height is its identity, so the sign leads with it: a granite board whose mark is a white elevation tile, where a trail sign holds its rating tile, and the first card under it is the viewer's own summit log. It refuses a dive-site page with the word "Summit" swapped in, and it refuses a new saturated sign colour.

OWN-WORLD: The Trailhead Board's place sign extended by one look: granite `#3D4148` with white `#F4F4F2` lettering, muted `#C4C8CE`, faint engraved contour rings in the board (as the trail sign's routed groove), and a white tile with the granite peak glyph over the elevation figure and its unit. A pass uses the same board and tile with a saddle glyph. Everything below the sign is the app's neutrals: white hairline cards, Stat Blocks in thirds, violet only on what acts.

STORY: The hiker opens Mount Timpanogos from their hike, reads 3,582 m in the tile, 412 visits, 96 this year and 38 athletes on the sign, then Your summits: 7 times, first July 2019, latest Aug 14, and "Your first this year: Jun 22". They tap the top regular to open the board, scroll to the visits, and go back to the hike, whose Summits and passes card lists the saddle and the summit in the order reached.

FIRST VIEWPORT: Summit, phone: bar with back and no visible title; the map with the summit's pin, about a quarter of the page; the granite sign (elevation tile, "Summit" kicker over the name, status badge only when not active, Visits, This year and Athletes figures); the Your summits card (count, first, latest as Stat Blocks in thirds, the first-this-year line under them) as `mapSheetLead()`; the top of the leader cards under it. Activity page: a Summits and passes card of `PlaceRow`s, each with the granite swatch holding the peak or saddle glyph, the name, "Summit · 1h 52m in", and the elevation trailing as value over unit. Wide: the place page's centred column.

FORM: Granite with an elevation tile, the third of three sketched sign directions (A granite with a drawn peak mark, B alpenglow rose, C this one), locked 2026-12-11. seed: none (pinned) "C · Granite with an elevation tile"

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: none new. Opening a row in Summits and passes pushes the site page, whose sheet opens with the sign and Your summits; the place page's own sheet and strip motion carry the rest.

Mockups (working material, not committed): `.impeccable/mocks/decision/peaks-and-passes-signs.html` (all three directions, each with the page's first viewport and the activity card).

Decisions taken while recording (not in the sketch):
- An active summit shows no status badge (the sketch's "Active" badge is dropped), as on every place sign.
- A viewer with no visits sees no Your summits card; the leader cards lead instead. Signed out, the same.
- A summit without a known elevation shows the tile with the glyph alone, and the kicker carries no height.
- The sign's figures leave out any that are zero or unknown, as the dive sign does; on a site that isn't active they are absent (counts follow Regulars).
- The swatch in a `PlaceRow` uses the granite fill with the white glyph: the one place the sign's colour leaves the sign, as the dive site's ring does in browse.

## Finish review

Verdict: ship with fixes, fixed. The review passed persistence (the chosen direction held through the build, in Compose and SwiftUI) and the ceiling (direction C's quality bar). Three material fixes were applied:
- This year's dates drop the year: Latest reads "Aug 14" when the viewer has a first this year, and the Your summits figures are back at the page's Stat Block size.
- Android renders the Summits and passes card (`ActivityDetailSummits_*`), and the site page gains a crossed-pass sample (`passCrossed`) beside the summit and pass ones.
- The row glyph is raised to 10pt tall in its 22pt granite swatch, so the peak and the saddle read apart.

Also: the Android card's rows were padded to the card's 16dp side padding, so each row's Fill highlight reaches the card's edges.

Recorded in DESIGN.md: "Place sign" (the summit and pass sign), "Place page" (Your summits, the activity's Summits and passes card), "Place row" (the granite swatch) and the Sign Colours Stay On Signs rule (the swatch as its allowed exception); `.impeccable/design.json` gains the Summit Sign and Swatch component.

## Cave round (cave-dive-sites, 2026-12-11)

Mode: Operate, and a safety surface. A cave is an overhead environment where untrained divers die, so a cave or cavern site must never read as a reef. The warning stays inside the dive sign's identity as a safety notice, not decoration.

Picks from `.impeccable/mocks/decision/cave-dive-sites-details.html` and `cave-dive-sites-mark.html`:
1. **A · The band in the sign.** The dive sign ends in a full-width band on a darker navy (`#10275F`), parted by a white hairline at 14%:
   - the warning triangle in the sign's ink;
   - "Overhead environment" semibold, over the type's line in `#E3E9F8`;
   - the sign heads the sheet at every height, so the band never scrolls or collapses away;
   - screen readers read it as one phrase.
2. **A · Two types.**
   - Cave: "Cave training required. Without it, stay at the entrance."
   - Cavern: "Cavern training required. Stay within sight of daylight."
3. **A · Kicker.** "Cave · Dive site" or "Cavern · Dive site", in the pattern of a trail sign's "Ride · Intermediate".
4. **B · The line arrow in the ring.** Cave diving's directional marker, in the ring's violet, at 60% of the ring's inner size. It's a straight-backed triangle pointing right, with two slots that each end in a round hole, one cut in from the top edge and one from the bottom. It went through two redraws traced from photos of real arrows; the cookie and the reaper were rejected (the cookie closes to a dot at 22px; the reaper is unreadable small and grim). It shows in place rows, on the selection card and at the centre of the site's circle on maps. The row's line says the type, so the mark is decorative to screen readers.
5. **B · Access line.** An imported site's About gains "Access: Entry fee · Permit required · <operator>", each piece only when known; athletes' sites show none.

Refuses: a red or amber alert card (colour stays on signs; DESIGN.md's Amber Is Kudos rule), a dismissible warning, and any directions past the entry.

### Finish review (Dec 12, 2026)

Verdict: fix. The band, both types' lines, the kickers and the line arrow in the ring match the sketches in light and dark on both platforms, and the band holds at the sheet's lowest height. Fixed:
1. The map's line arrow had no capture: the Compose previews now place it at the site's centre by the preview's own fit (`PlacedMarks`), on the site page and browse.
2. The large-text rows cut off before the caves: the cave and cavern rows are their own component preview (`CavePlaceRows`).
3. The Access line had no capture: `cavernAbout` with the sheet up in Compose (`CavernAccess`) and in the iPad's column on iOS (`cavernAbout-iPad`).
4. iOS's map mark ring was 2pt: now 2.5, as the Compose mark and both rows' rings.

Known limit: MapKit annotations don't draw in iOS snapshots, so the iOS map mark is checked in the app only.

## Crag round (climbing-crags, 2026-12-12)

Mode: Operate. Audience: a climber after a day out or choosing where to go: sport or trad, how hard, whether the rock is dry, whether it's closed for nesting. Constraints as above, plus Edit activity's About card (`EditActivityUi.kt`, iOS `EditActivityView`) for the Crag picker; OpenSpec change `climbing-crags`.

Picks from `.impeccable/mocks/decision/climbing-crags-details.html` (all A, the recommended options):
1. **A · Sandstone board with a grade tile.** The fourth sign look, `PlaceSignLook.Crag`:
   - rust sandstone `#7A3B1E`, cream ink `#F7EADB`, muted `#E2C6AA`, with faint cross-bedding lines drawn behind (as granite has contour rings and the trail its groove);
   - the cream tile in the mark's slot holds the carabiner over the grade range, in the system OSM gives it (YDS, V-grades, French, UIAA), as written; with no grades it holds the carabiner alone;
   - a boulder field's tile holds the boulder glyph instead;
   - figures Routes (Problems for a boulder field), Visits and Climbers, each left out when zero or unknown.
2. **A · Styles in the kicker, area under the name.** "Sport · Trad · Crag" (at most two styles, then the kind), "Bouldering" for a boulder field; the area's name ("Red River Gorge") as one muted line under the name, absent when there is none.
3. **A · The trail's Conditions card, with crag tags.** Climbers' reports (Dry, Damp, Wet, Seeping; a note; photos) in the trail page's Conditions card (DESIGN.md "Trail conditions"): the lead tag large, who and when, the other tags, the latest note, Report on the title row. It is the sheet's lead card (`mapSheetLead()`). With no report in 14 days: "No recent reports".
4. **A · The official band leads Conditions.** A seasonal closure (an agency dataset's, or an approved steward's) is the trail page's status band at the head of the one Conditions card, in the error container with who set it and until when; the sign's status slot reads Closed. The One Authority Rule holds; sign colours stay on signs.
5. **A · One site per boulder field.** An area whose children are all boulders is one site with a problem count and grade range. Place rows take the sandstone swatch (the summit swatch's rule) with the carabiner or the boulder glyph, the kicker's words and area as the line, and the grade range trailing as value over the route or problem count.
6. **A · A Crag strip in Edit activity's About card.** Beside Sport and Title, as Dive site is for a dive: closed, it names the crag and where it came from ("Left Flank · from your track"); open, it lists the crags the track passed, nearest first with the track's pick marked, then None and Search crags. On iOS a DisclosureGroup row with an inline picker. Save names the change ("Save · Crag").

Refuses: a light sign (glare in dark mode, no edge on the sheet), conditions or closures on the sign, a sign colour on the closure, a card on the activity page nagging for a crag, and every boulder as a site.

Decisions taken while recording (not in the sketch):
- Areas holding crags aren't sites; OpenBeta stays out of this change.
- The pick follows the Map category: shown only to those who may see the activity's map.
- A climbing activity with a crag visit the viewer may see shows a Crag card holding its place row, above Summits and passes, as the summit card does.

### Finish review (Dec 12, 2026)

Verdict: fix. The sandstone board with its cross-bedding and the cream carabiner-over-grades tile match the comp on both platforms in both themes; so do the boulder field's tile, the kicker, the figures, the Conditions card, the official band, the place rows and the closed strip. Fixed:
1. Under a closed official band the climbers' lead steps down to a title, as under a steward's word, so the band stays the Conditions card's headline (`ConditionsCard.quietLead`, the crag's card setting `bandLeads`); the trail page is unchanged.
2. iOS's Closed badge on a sign is the sign's ink over its faint fill, as Compose draws it; the closure's red stays in the band.
3. The open Crag strip has captures: in the About card's strip card in Compose (`ActivityFormCragStripOpen`) and inside Edit activity on iOS (`cragStripOpen`).
4. The activity page's Crag row trails the grade range over the routes ("5.10a–5.13d" over "142 routes"), as the summit rows trail their elevation (`CragTexts.value`).
5. The area line sits in the name's column under the name, not under the tile.

Kept as adaptations: Report as the shipped card's button at its foot; the strip's lines in the app's distance units ("Your track · 0.04 km"); "Left Flank · chosen" for a pick. The kicker above the name is the place sign's since its first round; removing kickers is a system-wide call, not this round's.

## Water round (water-spots, 2026-12-12)

Mode: Operate. Audience: a surfer, kiter, windsurfer, SUP paddler or open-water swimmer, on a phone on the beach or the evening before: what's it like now (size, surface, wind, water temperature), is anything wrong (current, algae, an official advisory), who goes there. Constraints as above, plus Create site (`CreateSiteUi.kt`, iOS `CreateSiteView`) for adding a spot; OpenSpec change `water-spots`. It builds on the Crag round's shared Conditions card, report sheet and closure band.

Picks from `.impeccable/mocks/decision/water-spots-details.html` (all A, the recommended options):
1. **A · Sea-glass board with a glyph tile.** The fifth sign look, `PlaceSignLook.Water`, one board for surf and swim spots:
   - sea-glass teal `#0B5563`, ink `#EAF6F4` (about 7.6:1), muted `#A9D2CD` (above 4.5:1), with faint swell arcs drawn behind (as granite has contour rings);
   - the light tile in the mark's slot holds the spot's glyph (a wave for a surf spot, a kite when its sports are only kite and windsurf, a swimmer for a swim spot) over one word of what it is: the break (Reef, Point, Beach, Rivermouth) or the water (Sea, Lake, River); with neither known, the glyph alone;
   - figures Visits, This year and Surfers (Riders on a kite- or windsurf-only spot, Swimmers on a swim spot), each left out when zero or unknown.
2. **A · Two kinds, `surf` with a sports list, and `swim`.** The kicker names up to two of the spot's sports, then "Spot" ("Surf · Kite · Spot"), or "Swim spot". A beach that is both a break and a swim area is two sites.
3. **A · A strip of cells.** The Conditions card (the sheet's lead) opens with one cell per group, each the group's lead answer over how many named it: Size, Surface, Wind and Water on a surf spot; Water, Surface and Hazards on a swim spot. Any hazard anyone named shows as a chip under the cells. A group nobody answered shows a dash. Under them, "From 3 surfers · latest 40 min ago". Size is body-relative (Flat, Ankle–knee, Waist–chest, Head high, Overhead); water is in the viewer's units.
4. **A · Every group on one sheet.** Report opens the crag's report sheet with a row of single-choice chips per group (Hazards takes several), water as a stepper in the viewer's units, then note and photos; it says the report is public and shows the author was there. Post in the sheet's header.
5. **A · The advisory band heads Conditions.** An agency's swimming advisory or closure is the crag's status band at the head of the Conditions card, with what, since when and who set it; the sign's status slot reads Advisory or Closed. Swimmers' "Closure posted" stays their word, under it.
6. **A · The sea-glass swatch in rows, and a Spot card.** Place rows take the 22px sea-glass swatch with the glyph (the summit swatch's rule), the kicker's words and the break or water as the line. A board session or swim with a visible spot visit shows a Spot card of that one row, the time inside trailing ("1h 48m in"; a swim's row trails nothing), above Summits and passes.
7. **A · Add spot on the activity page.** The owner of a Surf, Kiteboard, Windsurf, SUP or open-water Swim with a track and no spot visit sees the dive page's prompt card, worded for water; it opens Create site with the kind's bounds and the activity's sport prefilled.

Refuses: lifeguard flags on the sign (they claim a patrol we can't know of), a sixth sign colour for swim, live conditions or forecasts on the sign, a sign colour on the advisory, and one lead tag mixing size and wind.

Decisions taken while recording (not in the sketch):
- A board spot's centre, when created, is the middle of where the track spent its time (the median of its positions' latitudes and longitudes); a swim's is its start. Either stays outside the athlete's privacy zones, as a dive's entry does.
- Forecasts and buoy or tide data stay out; the strip shows only people's reports and official advisories.


### Finish review (Dec 13, 2026)

Verdict: fix. The sea-glass board with its faint swell arcs and the cream glyph-and-word tile match the sketch on both platforms in both themes, as one board for surf and swim; so do the kicker, the figures, the Conditions cell strip, the band's place, the rows, the Spot card and the Add spot prompt. Fixed:
1. An advisory's band keeps its start beside the reason ("Algae bloom · Since May 23, 2026 · Checked 11:40 AM", `OfficialStatusTexts.detail`); a closure's band is unchanged.
2. The sign's Advisory badge has its own status kind with a warning triangle (`StatusKind.Advisory`), in the badge's neutral fill, never the sign's colour.
3. Compose's Size cell breaks a range only after its dash ("Waist– / chest"), never inside a word, as iOS already did.
4. Water temperatures read in whole degrees, in the cells and the report's stepper (`StatText.wholeTemperature`: "16 °C", "61 °F"); the dive and activity figures keep their tenth.
5. The kite glyph is the sketch's arched canopy with two lines down to the bar (`ic_spot_kite`).
6. The iOS cell strip lost its own top hairline, which doubled the list's separator.

Kept: Algae as both the Hazards cell and a chip, as the sketch shows, so one swimmer's warning is never hidden behind the majority; "1 h 48 min in" from the shared duration format.

## Venue round (indoor-venues, 2026-12-13)

Mode: Operate. Audience: a lap swimmer, gym climber, skater, curler or indoor-track runner logging a session that has no GPS track, often at home that evening, and anyone looking at who comes to a pool, gym or rink. Job: say where the session was in one or two taps, and on the venue's page see what it holds, how often they've been, who comes most for their sport, and the sessions they may see. Constraints as above, plus Edit activity's About card (`EditActivityUi.kt`, iOS `EditActivityView`) for the Venue strip, and the activity card (`ActivityCard.kt`, iOS `ActivityCardView`) and the activity page's story for the venue line; OpenSpec change `indoor-venues`.

Picks from `.impeccable/mocks/decision/indoor-venues-details.html`:
1. **B · Steel board with a row of facility chips.** The sixth sign look, `PlaceSignLook.Venue`, one board for every venue:
   - steel blue-grey `#2C4757`, ink `#EAF1F5` (about 9:1), muted `#B4C8D3` (above 4.5:1), with faint horizontal lines drawn behind (as granite has contour rings);
   - the light tile in the mark's slot holds the roof glyph over "Venue", the same on every venue;
   - under the name, one light chip per facility, in the tile's colours, each its glyph and word: "Climbing walls", "Bouldering", "Pool" (or "Pool 50 m", "Pool 25 yd" when OSM gives its length), "Ice rink", "Indoor track"; the chips wrap;
   - the kicker reads "Indoor venue";
   - figures Visits, This year and Athletes, each left out when zero or unknown.
2. **B · A Sports card that narrows the page, under A's Your sessions here.** The sheet's lead (`mapSheetLead()`) is Your sessions here (sessions, first, latest as Stat Blocks in thirds, the first-this-year line under them), absent when the viewer has none. Then Sports here: one row per sport the venue's visible visits come in, with its icon, its facility as the line and its visit count trailing, most visits first. Under it a sport choice (All plus each sport) narrows Regulars and Activities to that sport. Then Regulars and Activities.
3. **A · Your venues first, Nearby on request, then search.** A Venue strip in Edit activity's About card after Title, for sports that admit venues. Open, its choices are inline as the Crag strip's: Your venues (venues the athlete picked before that fit the sport, most sessions first, each with "Pool · 14 sessions"), then the Nearby row, then None, then Search venues. Closed: "Northwest Aquatics · your pick" or "None". On iOS a DisclosureGroup row with an inline picker. Save names the change ("Save · Venue").
4. **A · Our row first, then the system prompt; denial is one quiet line.** The Nearby row reads "Find pools near you" (the sport's noun: pools, climbing gyms, rinks, tracks) over "Uses your location once to list venues. It isn't saved or shared." with a tonal "Use my location" button. Tapping it shows the system prompt; while finding, "Finding pools near you…"; the results replace the row in place under "Near you", nearest first with the distance in the viewer's units. Denied or unavailable: "Location is off. Search by name below." with "Turn it on in Settings to see nearby venues." as its line, never a second ask that session. None within 25 km: "No pools mapped near you. Search by name below." Web has no location and shows no row.
5. **B · A Venue card, and the venue's name on the story and the feed card.** A session with a visible venue visit shows a Venue card of one place row above Summits and passes, the row trailing the owner's session count there ("14th" over "your session"), others nothing. The feed card and the activity page's story show the venue's name in the place a dive's site already shows (feed card item 4, under the title), with the steel swatch at 16px, only where the viewer may see the visit.

Settled with the user: a track that starts inside a venue's radius only suggests it ("Your track starts here", first in the open strip), never visits it until picked; no gym routes in this change or in `climbing-route-ticks`.

Refuses: a colour per facility (C: it spends four colours and collides with the dive navy and the sea-glass), a picker page of its own, asking for the location when the strip opens, a nag after a refusal, leaderboards, and any line or card that shows a venue where the viewer couldn't see the activity's map.

Decisions taken while recording (not in the sketch):
- The row swatch is steel with the lead facility's glyph (hold, waves, skate, oval), not the roof: rows of venues must tell a gym from a pool at a glance, and the line under the name names the facilities.
- The sport choice is a segmented control for two to four sports and a menu button ("Sport: All") for more (DESIGN.md: don't squeeze many choices into a segmented control); with one sport there is no choice and Sports here is one row.
- Steel sits nearer the summit granite and the dive navy than the other signs do; the finish review checks the swatches apart in a mixed browse list in both themes.
- Venues come only from OpenStreetMap in this change; athletes can't create one.
- "Use my location" is the design system's secondary button (outlined in Compose, the grey fill on iOS), not tonal: it is still the strip's one acting element, and the forms have no tonal button.

### Finish review (Dec 13, 2026)

Verdict: ship with fixes, fixed. The steel board with its faint ribbing, the roof tile, the "Indoor venue" kicker, the facility chips and the lead facility's glyph in the steel swatch match the sketch on both platforms; so do Your sessions here, the Sports here card, the strip's order and the Venue card. Fixed:
1. A summit or pass in the mixed browse list drew the dive ring: it now reads its kind ("Summit", "Pass") under the granite mark (`SiteBrowseTexts.mark`, `line`). In the dark browse list the grey summit tile reads clearly apart from the steel venue tiles, so steel and granite hold apart in both themes.
2. Near you repeated a venue already under Your venues or as the track-start suggestion: it now leaves those out (`VenueOptions.of`).
3. The venue page samples counted sessions under Your sessions here but listed none under Sessions here: they list them now (`SiteSamples.venueGym`, `venueRecCentre`).
4. Captures: the open strip is captured whole at a taller frame, the venue card and picker have dark captures, and iOS has a tall venue page snapshot that reaches Sports here, the sport choice, Regulars and Sessions here.
5. The viewer's line under the Regulars leader read as the leader's rank: it now reads "You: #4 on the board", as the Mayor and Leaderboard cards' "You: …" lines do (shared with Your dives).

Kept: Regulars as one leader card; "Use my location" as the secondary button; no swatches in the strip's rows; the Venue card's place; iOS's Sports here title as a section header; the strip on every Run and Climb, as the spec asks ("an activity of a sport some facility admits"), though the review would narrow it. Outside this round: the "Indoor venue" kicker repeats what the roof tile says, as every sign's kicker repeats its tile.
