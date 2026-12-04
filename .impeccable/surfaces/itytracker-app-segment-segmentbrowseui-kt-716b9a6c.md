---
version: 1
slug: "itytracker-app-segment-segmentbrowseui-kt-716b9a6c"
primary_target: "feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentBrowseUi.kt"
related_targets: ["feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentMapUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/StarredSegmentsUi.kt","feature/divesite/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/divesite/DiveSiteBrowseUi.kt","feature/map/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/map/RouteMapUi.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/MapBrowseLayout.kt","iosApp/iosApp/Screens/SegmentBrowseView.swift","iosApp/iosApp/Screens/MapBrowse.swift","iosApp/iosApp/Screens/DiveSiteBrowseView.swift","iosApp/iosApp/Screens/StarredSegmentsView.swift","iosApp/iosApp/Screens/SegmentMapView.swift","iosApp/iosApp/Screens/ActivityRouteMapView.swift"]
---

# Map browse: segment and dive site browse, the enlarged maps, Starred segments

Mode: Operate. Audience: an athlete choosing where to go (a trail, a road, a ski run, a dive site), on a phone near the place or on a wide screen while planning; and any viewer who opens a segment's or an activity's map full screen. Job: see what's around a place on the map and in a list, narrow it by sport and surface, pick one and open its page; read a line full screen with its figures and credit; get back to starred segments. Constraints: Compose (Android, desktop, web, where web has no map) and SwiftUI each in their idiom; every behaviour in `segments/segment-browse`, `segments/segment-favorites`, `segments/segment-map-viewer`, `dive-sites/site-browse` and `feed/route-map-viewer` stays (tap a row to select, tap it again or click it to open, hover, name scope, the location start); the Trail page's menu chips (`segments/path-filters`) are the filter vocabulary; OpenSpec change `map-browse-redesign`.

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
