---
version: 1
slug: "lcott-activitytracker-app-site-routeui-kt-198c0a2c"
primary_target: "feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/RouteUi.kt"
related_targets: ["iosApp/iosApp/Screens/RoutePage.swift","feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/CragRoutesUi.kt","iosApp/iosApp/Screens/CragRoutesView.swift","feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/SiteUi.kt","iosApp/iosApp/Screens/SitePage.swift","feature/edit/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/edit/EditActivityUi.kt","iosApp/iosApp/Screens/EditActivityView.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityFormTicks.kt","iosApp/iosApp/Screens/ActivityForm.swift","feature/detail/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/detail/ActivityDetailUi.kt","iosApp/iosApp/Screens/ActivityPageCards.swift","feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ClimbingPyramidUi.kt","iosApp/iosApp/Screens/ClimbingPyramidView.swift","feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ProfileUi.kt","iosApp/iosApp/Screens/ProfilePage.swift"]
---

# Climbing routes and ticks: the route page, a crag's routes, the tick editor, the pyramid, and ticks on the activity page

Mode: Operate. Audience: a climber right after a day at the crag logging what they climbed, or the evening before choosing what to try: how hard a route really is, who has sent it, and their own progress by grade. Constraints: Compose (Android, desktop, web) and SwiftUI, each in its idiom; the route page is a place page (map, sheet headed by the sign, `mapSheetLead()`) built from the crag's pieces (`PlaceSignView` with `PlaceSignLook.Crag`, the boards' rank rows, Stat Blocks, strips); Edit activity keeps its three cards and save bar (`EditActivityUi.kt`, iOS `EditActivityView`); every behaviour in `sites/crags` stays; OpenSpec change `climbing-route-ticks`.

## Direction contract

THESIS: A route is a place on its crag, so it wears the crag's sandstone sign with its one grade in the tile, and what climbers did there (the grade they felt, who sent it) sits under it as plain cards. Ticks are the story of a climbing day, logged where the activity is edited and shown under its crag. It refuses a new sign colour, coloured results, and a logbook app bolted beside the activity.

OWN-WORLD: The crag round's sandstone board (`#7A3B1E`, cream `#F7EADB`, muted `#E2C6AA`, cross-bedding) carries routes too: the tile holds the carabiner over the route's grade (the boulder glyph over a V or Font grade), and a small sandstone grade chip (cream on rust, the tile's look in a row) marks a route's grade wherever a route is listed. Everything else is the app's neutrals: white hairline cards, Stat Blocks, one chart violet, ink-outlined chips; violet only on what acts and in charts.

STORY: Alice saves her Climb at Left Flank, opens Edit activity, and under Crag finds Routes. Add route lists Left Flank's routes by grade; she picks Return of Chris Snyder, chooses Redpoint, steps Felt like down to 5.11b, adds "Clipped the chains at last" and taps Add; then Breakfast Burrito, Flash; Bathtub Mary, Onsight. The strip reads "3 routes · hardest 5.11c", Save reads "Routes". Her activity page shows the Crag card, then Routes: 3, Hardest send 5.11c, 2 New, and the three ticks hardest first. Tapping the 5.11c opens its route: the sandstone sign (5.11c tile, "Sport route · 25 m", "Left Flank · Red River Gorge", 38 Ascents, 31 Climbers), the Grade card (12 say; most say 5.11c), her ascent pinned in the "you" tint at the top of Ascents. From her profile's Climbing card she opens her pyramid: 5.12a at the top, 11 routes at 5.10c at the base.

FIRST VIEWPORT: Route, phone: back (iOS: the crag's name), the map with the crag's ring, about a fifth of the page; the sandstone sign (grade tile, kicker style and length, name, the crag and area as the line under it, Ascents and Climbers figures, each left out when zero); the Grade card as `mapSheetLead()` (a bar per grade climbers said, the given grade bold, the most-said bar violet and the rest grey, "Most say 5.11c, as given" under it; under 3 climbers only "Given 5.11c"); the top of the Ascents card. Activity page: the Crag card, then a Routes card (Stat Blocks Routes, Hardest send, New; then a row per tick, hardest first: grade chip, name, the tick's line, result chip trailing). Edit activity: About it holds Crag then Routes. Pyramid page: Routes and Boulders chips and the period, the figures (Hardest, Sends, Most at), the centred pyramid. Wide: the place page's centred column; Edit activity's side pane as today.

FORM: All A from `.impeccable/mocks/decision/climbing-route-ticks-details.html`, locked 2026-12-13. seed: none (pinned) "A · the crag's sandstone sign, a grade card, then the ascents board"

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md (the grade chip, the Grade card, the pyramid, the result chip), and every shipping raster carrying its provenance

Signature interaction: the tick sheet. Picking a route (or an existing tick) in the open Routes strip raises a sheet that commits from its header (Cancel, the route's name, Add or Done): the route's grade and style under the title, Result as a choice list (Onsight, Flash, Redpoint, then More… opening Pinkpoint, Repeat, Attempt, Top-rope, Follow), Felt like as a stepper starting at the given grade and moving one grade a step in the route's system, and a note. iOS: a sheet with the toolbar's cancellation and confirmation actions, an inline `Picker` for the result and a `Stepper` for Felt like.

Picks from the sketch (all A, the recommended options):
1. **A · The route page.** The crag's sandstone sign with the route's grade in the tile; the Grade card as the sheet's lead; the Ascents card as the boards' rank rows without ranks (newest first, sends before attempts, the viewer's own pinned in the "you" tint, a row opening its activity).
2. **A · A crag's routes by grade.** A Routes card on the crag page after Top regular and Your visits: rows easiest first under a heading per grade band (5.10, 5.11; V3; 6a), each the grade chip, name, style and length (and pitches), the viewer's best result with a check, ascents trailing. The first 8, then "All 64 routes" opening a Crag routes page with search. Style chips only when the crag has two or more styles.
3. **A · A Routes strip under Crag, a tick sheet per route.** In About it, for outdoor Climb and Bouldering. Closed: "3 routes · hardest 5.11c" or "None". Open: the ticks (grade chip, name, result and felt grade), then Add route, which lists the activity's crag's routes by grade with a search field over every crag's routes, and "Add a missing route" at the foot of a search.
4. **A · A Routes card under the Crag card.** Stat Blocks Routes, Hardest send (sends only), New (first sends of a route); then one row per tick, hardest first, its note in the row's line. The owner sees the Ticks audience mark on the card when narrower. A feed card for a climb with ticks shows "Hardest 5.11c" among its figures.
5. **A · A centred pyramid in one violet.** A bar per grade, hardest on top, each the count of distinct routes first sent at that grade; up to 8 grades, the rest folded into "Easier"; tapping a grade lists its routes. Routes and Boulders apart, 12 months or All time. The profile's Climbing card shows the hardest route and boulder over a still mini-pyramid and opens the page.
6. **A · Results as ink-outlined chips.** A send (onsight, flash, redpoint, pinkpoint, repeat) has the dark outline, an attempt, top-rope or follow the light one; no result colour.

Product answers: ticks are a new detail category, Ticks; an athlete-added route is proposed until two distinct climbers tick it; no routes or ticks indoors in this change.

Refuses: a coloured result (the red-point dot), stacked result tints in the pyramid, a separate Log routes page, ticks inside the Crag card (two audiences in one card), routes only in All data, and a route page without the sign.

Mockups (working material, not committed): `.impeccable/mocks/decision/climbing-route-ticks-details.html`.

Decisions taken while recording (not in the sketch):
- A route without a grade shows the carabiner alone in the tile and a dash chip in rows; it never counts in a pyramid.
- A proposed route shows the Proposed badge on its sign, as a proposed site does, and only its creator and its tickers see it.
- The Grade card's bars count only the climbers the viewer may see ticks of; with fewer than 3 it shows only the given grade, so a single tick's felt grade is never singled out.
- The crag page's Routes card is absent on a crag with no routes; the crag sign's Routes figure stays OSM's count until the crag has route records, then counts active routes.

## Finish review

2026-12-13, `impeccable-finish-reviewer` on the Compose screenshot references and iOS snapshots, light and dark. Verdict: **fix**, then fixed. Faithful to all A on both platforms (the route sign, the Grade card as the lead, the crag's Routes card and page, the Routes strip and tick sheet, the activity's Routes card, the feed card's Hardest figure, the pyramid and the Climbing card); the sandstone stays on the sign and the grade chips, results stay ink outlines, the charts one violet. Its four material fixes, all applied:
1. The route's Ascents draw each result as the result chip (both platforms; `RankRow` gained a trailing slot).
2. A route row's best result is led by the check icon, never a typed ✓ (`RouteTexts.rowBest`; Compose inline icon, SF `checkmark`).
3. Android draws the Ascents rows as one card, as iOS does.
4. The crag sample's sign counts its 64 active routes, as its Routes card does.

Adaptations kept: the route page's middle detent shows the sign and the Grade card, with Ascents' heading at the fold, as every place page does; the tick sheet's header follows each platform (Cancel and Done trailing on Android, the toolbar's actions on iOS). On iOS 26 the system back is a chevron without a title, so the crag's name (set as the page below's back title) shows in its long-press menu and to VoiceOver, keeping the edge swipe. The place row's route count stays OSM's: a row has no record count. Left from the sketch: the Ascents line's "2nd go" attempt count, which needs a count the AppView doesn't serve (a follow-up).
