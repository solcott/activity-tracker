---
version: 1
slug: "activitytracker-app-segment-segmentui-kt-place-pages"
primary_target: "feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentUi.kt"
related_targets: ["feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/PathUi.kt","feature/divesite/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/divesite/DiveSiteUi.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/PlaceSignView.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/MapSheetLayout.kt","iosApp/iosApp/Screens/SegmentPage.swift","iosApp/iosApp/Screens/PathPage.swift","iosApp/iosApp/Screens/DiveSitePage.swift","iosApp/iosApp/Design/PlaceSignView.swift","iosApp/iosApp/Design/MapSheetLayout.swift"]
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
