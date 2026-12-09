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
