---
version: 1
slug: "itytracker-app-segment-segmentbrowseui-kt-716b9a6c"
primary_target: "feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentBrowseUi.kt"
related_targets: ["feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentMapUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/StarredSegmentsUi.kt","feature/divesite/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/divesite/DiveSiteBrowseUi.kt","feature/map/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/map/RouteMapUi.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/MapBrowseLayout.kt","iosApp/iosApp/Screens/SegmentBrowseView.swift","iosApp/iosApp/Screens/MapBrowse.swift","iosApp/iosApp/Screens/DiveSiteBrowseView.swift","iosApp/iosApp/Screens/StarredSegmentsView.swift","iosApp/iosApp/Screens/SegmentMapView.swift","iosApp/iosApp/Screens/ActivityRouteMapView.swift","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/PathUi.kt","iosApp/iosApp/Screens/PathPage.swift"]
---

# Map browse: segment and dive site browse, the enlarged maps, Starred segments

Mode: Operate. Audience: an athlete choosing where to go (a trail, a road, a ski run, a dive site), on a phone near the place or on a wide screen while planning; and any viewer who opens a segment's or an activity's map full screen. Job: see what's around a place on the map and in a list, narrow it by sport and surface, pick one and open its page; read a line full screen with its figures and credit; get back to starred segments. Constraints: Compose (Android, desktop, web, where web has no map) and SwiftUI each in their idiom; every behaviour in `segments/segment-browse`, `segments/segment-favorites`, `segments/segment-map-viewer`, `dive-sites/site-browse` and `feed/route-map-viewer` stays (tap a row to select, tap it again or click it to open, hover, name scope, the location start); the Trail page's menu chips (`segments/path-filters`) are the filter vocabulary; OpenSpec change `map-browse-redesign`.

**Browse is superseded.** The Explore round at the end replaces this brief's browse page (its thesis, first viewport and signature interaction). What it says of the enlarged maps, Starred segments, winter lines and whitewater sections still stands.

## Direction contract

THESIS: Selecting is a visible step: the map stays over the list, and a chosen line pins a card of what it is, its figures and one Open action above the rows; it refuses the category's bottom sheet and swipe carousel, where the selection hides under a gesture.

OWN-WORLD: The Trailhead Board: plain grey ground, the map edge to edge on top, white hairline cards at 16px, a muted heading with the count, Sport and Surface as menu chips that say their value, rows with the trail-sign swatch (a violet ring for a dive site), name, a muted line and the distance trailing as value over unit, Stat Blocks in thirds on the pinned card, violet only on Open, chips' selection, the selected line's halo and the star; amber nowhere.

STORY: The athlete opens Trails & roads, sees the trails around them on the map and in the list, nearest first, narrows to Ride, taps Ridge Trail's line, reads "1.00 km · 1 segment · 0.12 km away" on the card that appears, and taps Open trail; back returns to the map and list as they left them. On a segment or activity page they open the map and read its length, climb and credit under it.

FIRST VIEWPORT: Phone browse: the Search tab's mode control and search field; the map, edge to edge, about 40% of the height, with Recenter on its trailing edge; under it "In this area · 12" with Sport and Surface menu chips trailing on the same line; with a selection, the pinned card (swatch, name with a close, the muted line, three Stat Blocks, the filled Open trail) over a card of rows; without one, the rows alone. Dive sites the same with rings and Open dive site. Enlarged map: bar with back and the name; the map; a card under it with three figures and the credit. Starred: a card of rows, length trailing, filled star. Wide: a 400dp pane (heading, chips, pinned card, rows) beside the map.

FORM: The selected trail leads, the third dealt structure (card 6 of 7 on the ordered list; Trail cards on the map and The Trail page's sheet were the others), locked 2026-12-03. seed:c0062850acf855e2

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: the map and the pinned card are one selection: tapping a line pins its card and marks its row, tapping a row does the same and moves the map only when the line is out of view, the card's close (or a tap away from every line) clears both, and Open on the card or a second tap on the marked row opens the page. Motion grammar: the card enters and leaves with the shared strip spring (`StripMotion`, iOS `stripMotion`); the map's own camera moves are the platform's; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/leads.html` (phone: Trails & roads, Dive sites, Segment map) and `leads-wide.html` (wide browse, Starred segments); the other two directions in `cards*.html` and `sheet*.html`.

Decisions taken while recording (not in the sketch):
- The selected row stays in the list, marked, under its pinned card, so list positions and "scroll to the selection" don't shift.
- The pinned card sits outside the scrolling rows (it stays while the rows scroll).
- A name result has no distance away, so its card shows two figures.

## Finish review (2026-12-03)

Verdict: **pass with fixes.** The structure keeps the contract: map over list, the heading with its count and menu chips, the pinned card (mark, name with a close, muted line, Stat Blocks in thirds, one filled Open) outside the scroll, place rows trailing value over unit, and the 400 pane.

Fixed after the review:
- iOS browse: the grey grouped ground under the map, with the rows in one inset card, so the pinned card and the rows read as cards.
- iOS enlarged maps: the figures and credit sit in a card on the grouped ground.
- Android Starred: the filled star in violet.
- The heading stays on one line; the chips wrap under it at large text.
- From the build's own look before the review: a pinned card on a short phone takes its room from the map, and every mark is a swatch wide, so a dive site's name lines up with a trail's.

Added to the change afterwards (tasks 6.1 and 6.2), on both platforms:
- The selected or hovered line keeps its own colour on its casing over a violet halo; amber stays only on a Trail page's map.
- Recenter on the map's trailing edge, offered while location is granted.

Left as it is: selecting a row on Android scrolls it into view, as before the redesign (the scroll to a selection was kept).

## Winter round (winter-trails, 2026-12-12)

Mode: Operate, inside the locked Trailhead Board; no new component. The round extends browse's chips and rows and the Trail page's sign to snowmobile trails, sled runs and snowshoe routes; the direction contract above stands unchanged.

Picks from `.impeccable/mocks/decision/winter-trails-details.html` (all the recommended A options, chosen 2026-12-12):
1. **A · A snowmobile trail on a summer path is its own `snowmobile` segment** along the shared line, carrying Winter only on its own attributes. It joins the trail's segment-group row like any other sport group ("Ride · Hike · Snowmobile · 4 segments"); the summer segments keep their own attributes.
2. **A · Snowshoe routes stay `hike` segments with a snowshoe mark.** A snowshoe route on a summer hiking trail marks that trail's hike segment and stays all-season.
3. **A · Snowmobile rides are efforts that are never ranked**, as lift rides are: no rank, fastest mark, leaderboard or Mayor; the segment page lists the viewer's own rides with "Snowmobile rides aren't ranked." Sled runs are segments with no efforts until a sledding activity type exists (a later change).
4. **A · "Ski & snowboard" becomes "Snow"**, and its Snow chip gains Sled after Resort, Backcountry and Nordic. **Snowmobile is a sport of its own** in the Sport chip, between Snow and Paddle.
5. **A · Winter-only lines follow the sport, never the calendar.** They show under All, Snow, Snowmobile and Hike, and never under Ride or Run. A row whose lines are all winter-only ends its muted line with "Winter only" behind a snowflake glyph. No season control in browse or on the Trail page (its sport chips already split the groups).
6. **A · A snowshoe route says so in the sign's kicker** ("Trail · Hike · Snowshoe route"), and the folded Trail details line carries "Winter only" from Season, as it already can.

Decisions taken while recording (not in the sketch):
- The snowflake and "Winter only" are in the row's muted ink, like the rest of its line: no blue, and violet and amber stay off static text. The sketch's blue was only to point at it.
- Snowmobile, Sled and snowshoe take the platforms' existing glyphs (Material `snowmobile`, `sledding`, `snowshoeing`; the SF Symbols `AppIcon` maps them to), through `AppIcon`; no drawn icon.
- A row is marked Winter only only when every line it lists is winter-only; a summer trail with a snowmobile segment isn't marked, and its Snowmobile names it.
- Sled runs are downhill only and, as alpine runs, say no one-way wording: every sled run goes down.
- With Snow chosen, the second chip's filter is named "Snow type" (it read "Snow", which the Sport chip now says): it reads "Snow type" at All snow, read aloud "Snow type: All snow", and the kind once one is chosen.
- iOS draws all of it natively in `SegmentBrowseView` and `PathPage`, the chips as `AppMenuChip`s, as now.

### Finish review (Winter round, 2026-12-12)

Verdict: fix, then pass. Both platforms, light and dark, match the round: the muted Winter only suffix with the snowflake, Snow and "Snow type", Snowmobile as its own sport with no second chip, the club chips' Sled and Snowmobile, the "Trail · Hike · Snowshoe route" kicker and the folded "Winter only", "Your rides" with "Snowmobile rides aren't ranked." alone when there are none, and no efforts part on a sled run. Captures: the Android screenshot references (`SegmentBrowseStates_*_{winterValley,snowmobile,skiAndSnowboard}`, `SegmentWinter_*`, `PathStates_*_snowshoe*`) and the iOS snapshots (`segmentBrowse-sample.*`, `path-sample.snowshoe*`, `segmentVariant-sample.{snowmobile,snowmobileNoRides,sled}`).

Fixes applied:
- The line's end could be cut off by the row line's two-line cap on Android: a line with an end now takes up to three lines.
- The snowflake and its words could part at a wrap: a no-break space joins the dot to the line and the glyph to "Winter only" on both platforms, so a wrap breaks only after the dot.

Decided, not changed: the sketch's row "Hike · ❄ Snowshoe · Winter only" is not built. Pick 6 puts the snowshoe mark in the Trail page's sign kicker, and the browse spec's Moose Meadow row ends "❄ Winter only": a hiker sees the snowshoe route on its page, and browse stays a sport and season line.

## Whitewater round (whitewater-sections, 2026-12-14)

Mode: Operate, inside the locked Trailhead Board; no new component. The round brings whitewater river sections (paths of kind `river`) into browse's rows, pinned card and map; the direction contract above stands unchanged, and the section's own page is the place-pages brief's Whitewater round. Sketch: `.impeccable/mocks/decision/whitewater-sections-details.html`, choices 4 and 5.

- **4B · Class and today's flow in the row's line.** A section's row reads "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments": "Section" in place of "Trail", the class as written (the hardest rapid's in parentheses when harder), then "Low now", "Runnable now" or "High now" only while its gauge reading is fresh (within 3 hours) and the section has a runnable range, then the segment count. No sport and no one-way wording: a section is a paddle line run downstream, so the row says neither. The pinned card's line reads the same. The flow word is plain muted text like the rest of the line, never coloured.
- **5A on browse:** at street zoom browse draws a section's rapids as discs holding their class numeral and its put-ins, take-outs and portages as amenity discs, under Trails & roads with Paddle or All; a selected section's line carries the downstream chevrons. Tapping a disc pins the amenity card as nearby-amenities does (a rapid's card shows its class and name, no Directions, no Open).
- **Sport chip:** sections browse under Paddle and All, as paddle trails do; no class filter in this change.

## Explore round (explore-map, 2026-12-23)

Mode: Operate, inside the locked Trailhead Board. Trails & roads and Dive sites become one place search, Explore, with the other kinds of site; people move to Find athletes. Primary targets: `feature/explore/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/explore/ExploreUi.kt` and `iosApp/iosApp/Screens/ExploreView.swift`. Chosen by the user from four sketches: **A, the sheet** (`.impeccable/mocks/decision/explore-options.html`).

THESIS: The map is the page. Where a place is comes first and everything else floats over it, so one search answers "what's around here?" for every kind of place at once. The earlier round refused the bottom sheet because a selection hid under a gesture; here choosing a place swaps the sheet for that place's card, so the selection is the one thing on the bottom edge.

FIRST VIEWPORT: Phone: the map edge to edge under the status bar; a pill search field and one row of kinds floating on top; a sheet at its middle rest with "In this area · 8" over a card of rows, each with its sign's mark, name, muted line and distance. Wide: the same content in a 400dp rounded panel over the map's leading side.

SIGNATURE INTERACTION: tapping a line, a mark or a row puts the place's card where the sheet was, with one Open; closing it brings the sheet back as it was left. The area listed is always the part of the map that can be seen.

REFUSED: segmented controls on Android, desktop and web; a mode switch between kinds; a map in a box; a swipe carousel of cards.

FORM: the sheet, picked by the user. FINISH: the finish review, DESIGN.md and the captures on each platform.

### Finish review (2026-12-23)

Verdict: **fix, then pass.** The map as the page, the card swapping with the sheet and the open part as the area listed keep the contract.

Fixed after the review, on both platforms:
- Every site's outline was drawn in violet, so sites no one chose looked chosen. Outlines are thin and grey until chosen or pointed at.
- A phone on its side kept the sheet and left the map a strip. Its list, and a chosen place's card, stand down the leading side instead.
- The card on a phone shows the sheet's grabber, and Android's closes on a pull down as the iPhone's did.
- The heading said "In this area · 0" before anything had loaded. It gives no number until it knows one.
- The guide said the web shows no map. It does, and lays Explore out as every other platform.

From the build's own look at the live maps:
- OpenStreetMap's attribution was hidden under Recenter on Android, desktop and web; Recenter now stands on it.
- Apple's Maps and Legal labels stay in the open part of the iPhone's map, clear of the sheet, the panel and the card.
