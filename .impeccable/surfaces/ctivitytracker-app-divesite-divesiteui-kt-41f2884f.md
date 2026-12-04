---
version: 1
slug: "ctivitytracker-app-divesite-divesiteui-kt-41f2884f"
primary_target: "feature/divesite/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/divesite/DiveSiteUi.kt"
related_targets: ["feature/divesite/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/divesite/CreateDiveSiteUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/CreateSegmentUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/TrailReportsUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/TrailPhotosUi.kt","iosApp/iosApp/Screens/DiveSitePage.swift","iosApp/iosApp/Screens/CreateDiveSiteView.swift","iosApp/iosApp/Screens/CreateSegmentView.swift","iosApp/iosApp/Screens/TrailReportsView.swift","iosApp/iosApp/Screens/TrailReportsSection.swift","iosApp/iosApp/Screens/PathMediaViews.swift","iosApp/iosApp/Screens/PlaceNamesSection.swift"]
---

# Places: the dive site page, creating a dive site or segment, trail reports and trail photos

Mode: Operate. Audience: a diver or rider looking at one place (a dive site they're planning or just dived, a trail they ride), on a phone at the place or on a wide screen while planning; and an athlete turning their own dive or activity into a public place. Job: read what a dive site is and what it's like, who dives it and what it's called, and open its dives; publish a dive site's ring and name, or a segment's stretch and name, knowing what goes public; read a trail's recent reports and step through its photos. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every behaviour in `dive-sites/site-records`, `site-conditions`, `site-names`, `site-creation`, `segments/segment-creation` and `segments/trail-reports` stays; the dive site page keeps the trail page's anatomy (`SegmentPage`, `PathPage`), and rings, figures and rows come from Map browse (`PlaceRow`, Stat Blocks); OpenSpec change `places-redesign`.

## Direction contract

THESIS: A place page is a summary first: the figures and the two leader cards it shares with the trail page, then one card of summary strips (Conditions, Names, About) that open in place, so every detail is a tap away and nothing scrolls past unasked; the create forms are the same strips with a bar that says what goes public. It refuses the long column of always-open sections the dive site page is today.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, the map on top with the site's violet ring, "Dive site · Active" in muted medium over the name, a figures card of Stat Blocks in thirds, two leader cards side by side, a card of strips (bodyLarge title, a muted summary of up to two lines, one chevron trailing in ink muted), the dives as feed cards; on the forms, the map in a card, strips, and a white bar at the thumb with one filled Publish; violet only on Publish, the ring and the slider; amber only on a segment's chosen stretch.

STORY: The diver opens Blue Hole and reads 100 m, 42 dives, 31 m deepest; sees Bob leads with 31 dives and they have 6; reads "26.5 °C water · 25 m visibility · 18 m typical depth" on the Conditions strip and opens it for the months; opens Names to vote; scrolls to the dives. From a dive they open New dive site, set the radius strip, check the name strip, read "Publishes the site · Ring, centre, name" and tap Publish. On a trail they open Reports, scan one strip per report, and open the one with photos.

FIRST VIEWPORT: Dive site, phone: bar with back and the name; the map with the ring, about 170pt; "Dive site · Active" over the name; the figures card (Radius, Dives, Deepest); Top regular and Your dives side by side; the strip card (Conditions, Names, About), closed; "Dives here" heading starting under it. Create dive site: the map card; a strip card with Radius open (the slider inside), Name, Who sees it; the publish bar at the bottom (what it publishes over its parts, filled Publish). Create segment: the map card with the chosen stretch and its figures under the map; Stretch open with the two-thumb slider, Name; the publish bar. Trail reports: "Last 14 days · 5 reports", one card of report strips (avatar, name and age, tags and photo count), the newest open. Wide: the same single column, centred at the trail page's width; the forms put the bar atop a 400dp pane beside the map card, as Edit activity.

FORM: One summary, every part a strip, the second dealt structure (card 7 of 7 on the ordered list; What it's like leads and The place on its map were the others), locked 2026-12-03. seed:ea98dbf4716c7c0a

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: a strip opens in place to its detail (Conditions to its months, Names to the proposals and votes, a report to its note and photos, Radius and Stretch to their sliders) with the shared strip spring, one open per card; on the forms, moving a slider changes the strip's trailing value, the map's ring or stretch and the figures under the map in the same frame. Motion grammar: `StripMotion` (iOS `stripMotion`) for every strip; the map's camera moves are the platform's; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/strips.html` (phone: Dive site, New dive site, Trail reports) and `strips-wide.html` (wide Dive site with Conditions open, New segment); the other two directions in `now*.html` and `sheet*.html`.

Decisions taken while recording (not in the sketch):
- Create segment has no elevation for the stretch, so the card under its map shows Length and where the stretch starts along the route, not Gain or Grade (the wide sketch's Gain and Avg grade are dropped); the sport stays in the Name strip's label, as it isn't a choice.
- A failed check, a duplicate, the allowance reached or a selection that can't be a segment sits above the strips as a notice, and the strip it concerns opens itself (an error opens its strip).
- Trail photos keeps its pager; it takes the media gallery's black ground, and its caption becomes the person row, the tags and alt text, and See report and See segment as text buttons.
- Reports older than 14 days keep their own "Older" card of strips, muted.

## Finish review (Dec 4, 2026)

Verdict: ship with fixes (impeccable-finish-reviewer, against this contract, DESIGN.md and the strips sketches; Compose captures from the screenshot suite, iOS from the 26.0 snapshots). The material fixes, applied once and recaptured:
1. iPad dive site page: one centred column (720pt), the figures and the two leader cards on one row.
2. Conditions months carry a muted header row (Month · Water · Visibility · Dives), so "20 m" reads as visibility.
3. Report strips keep only their chevron; the menu ends the opened report's body.
4. The Stretch strip's trailing value is the chosen range ("0.40 km – 1.36 km"); the length under the slider is gone (it is under the map).
5. iOS leader cards are two cards of their own, side by side (one under the other when too narrow).
6. iOS publish bar: the progress sits inside the Publish pill, which keeps its width, so the line saying what goes public stays readable.
7. iOS opened report: one body (tags, note, photos, menu) at the name's inset, no hairlines inside.
8. Compose trail photo caption: the scrim reaches the screen's sides, its text kept 16dp in.

Not taken: the segment page's iOS leader cards share one card the same way (the segment page is out of this change's scope); the disabled Publish pill's contrast is the shared button's disabled style, used by every save bar.
