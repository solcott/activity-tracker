---
version: 1
slug: "itytracker-app-detail-activitydetailui-kt-c2523e45"
primary_target: "feature/detail/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/detail/ActivityDetailUi.kt"
related_targets: ["iosApp/iosApp/Screens/ActivityPage.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/chart/EffortPictureUi.kt","iosApp/iosApp/Screens/EffortPictureView.swift"]
---

# Activity detail

Mode: Operate. Audience: the athlete reviewing their own effort and friends arriving from the feed, equally; phone first, wide windows to review. Job: see where and what it was, then read the numbers that matter for the sport, then reach any figure without wading. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every section the page has today stays reachable; no lexicon change (photos carry no time or place).

## Direction contract

THESIS: The page is a summary that leads with the place and the pictures, opens the one chart that matters for this sport, and folds everything else to one line; it refuses the category's wall of equal open charts.

OWN-WORLD: The Trailhead Board as it stands: plain grey ground, white hairline cards at 16px, Ridgeline Violet on actions, selection, route and the main line, amber only on kudos, trail-sign colours only on ratings, semibold numbers leading muted labels. The signature moves are the mosaic (map as the big tile, photos stacked beside it, "+N" on the last) and, under it, the logbook panel (the user chose it over a plain header, 2026-12-09): the place sign's shape in the page's own neutrals, never the sign's colours. A white card with a heavy ink rule along its top; a small-caps kicker (sport icon, sport and when) with the visibility badge; the title as the page's headline; the author and device; the hero figures in a ruled grid; and the effort's story (PRs, segments, who it was with) along a dashed foot.

STORY: A viewer sees the route and photos at once, reads the logbook panel (what, when, who, six figures, what was special), likes or comments, reads the lead chart (power on a ride, depth on a dive, runs on a ski day, sets in a workout), scans the strips' headlines, opens one in place, and jumps through the section bar's Sections list or goes to All data for every stat and full table.

FIRST VIEWPORT: Phone: bar with back and ⋯, its title empty until the panel's title scrolls away (the Headline Names The Page Rule), then the sport icon and title; mosaic about 300dp (map 2/3, two photos stacked); the logbook panel holding the six hero figures, each value over its label (the user chose value over label, 2026-11-30; DESIGN.md "Stat Block"); the likes and comments block in full (the user chose comments before the charts, 2026-11-24, so the lead card starts below the fold on a phone). Wide: 400dp side pane (mosaic, logbook panel, social) beside the open lead card and two-up strips. With no charts, segments or lifts once they have loaded: one centred 720dp column, mosaic beside the logbook panel (the user chose this over moving the map into the column, 2026-12-02).

FORM: Mosaic with the logbook panel (logbook.html in .impeccable/mocks/activity, locked 2026-12-09), the mosaic itself position 2 on the ordered list of 6 (dealt, locked by the user over the roll's lead), with density rules from mosaic-density.html and the All data page from all-data.html. seed:94e2eee4791e9b19

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: tapping a strip opens its full chart in place. Section jumps never use chips (2026-12-09): once the mosaic and panel scroll away, a section bar pins under the bar naming the section in view and its place ("Section 2 of 9 · Power") with a Sections button that opens the list; choosing one scrolls there and opens it. All data pins the same bar. A story item in the panel's foot is a jump too (PRs and segments to Segments, "with" to Together with). Motion grammar: the platform's own expand (animateContentSize / SwiftUI default), nothing decorative.

## Pictures without a map

Direction chosen by the user on 2026-12-26 (OpenSpec change `no-map-activity-pictures`, sketch `.impeccable/mocks/decision/no-map-pictures.html?v=d`): a page with no visible route opens with the same picture as its feed card, 200dp tall and with up to 8 exercises, drawn at once from the activity's summary rather than after its charts load. Photos still come first, with the picture in the small tile.

- Tapping the picture scrolls to its section and opens it. That section's chart starts as a strip and the next one leads, so the page never opens on one chart twice; a table (sets, lengths) stays open, since its rows say more than the picture.
- "None" is the card's choice alone: the page still opens with the picture.
- A page whose map the viewer sees is unchanged.

## Highlights

OpenSpec change `activity-highlights` (sketch `.impeccable/mocks/decision/highlights-surfaces.html`): the story leads with distance PRs, then a new hardest send, "2 segment PRs", top 3 places and first visits. A hardest send jumps to Routes and a first visit to Summits and passes; a distance PR goes nowhere. The Routes row carries the solid badge, and a first visit's row a muted "First time".

## Open page with a violet header

Direction chosen by the user on 2026-12-28 (OpenSpec change `open-page-redesign`, sketch `.impeccable/mocks/decision/open-page.html`); once built it replaces OWN-WORLD's cards and the logbook panel above.

- One header on the app's dusk violet holds the mosaic or effort picture, title, author, figures and story, in light and dark alike. On a phone a place leads it and an effort picture follows the figures; wide, the picture takes the trailing side.
- Everything after it sits on the page with no containers. Wide, the charts lead and the talk, training load and All data stand in a trailing 400dp column.
- On the web the header is the site's sky, with no ranges.
- No other page takes the violet header.
- seed: none (pinned), "Open page, violet header"
