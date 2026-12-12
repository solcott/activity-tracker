---
version: 1
slug: "olcott-activitytracker-app-site-siteui-kt-d7aca435"
primary_target: "feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/SiteUi.kt"
related_targets: ["iosApp/iosApp/Screens/SitePage.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/PlaceSignView.kt","iosApp/iosApp/Design/PlaceSignView.swift","iosApp/iosApp/Design/PlaceSignStyle.swift","ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/theme/PlaceSignColors.kt","feature/detail/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/detail/ActivityDetailUi.kt","iosApp/iosApp/Screens/ActivityPage.swift","iosApp/iosApp/Screens/ActivityPageCards.swift"]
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
