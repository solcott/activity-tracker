---
version: 1
slug: "cott-activitytracker-app-ui-rankboards-kt-2cc697db"
primary_target: "app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/RankBoards.kt"
related_targets: ["iosApp/iosApp/Screens/RankBoards.swift","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentLeaderboardUi.kt","feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/SegmentMayorsUi.kt","feature/site/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/site/SiteRegularsUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/RaceBoardUi.kt"]
---

# Rank boards: the winner's band

Mode: Operate. Audience: an athlete opening a segment's leaderboard, its Mayors, a dive site's Regulars or a race's results to see who leads and how far off they are. Constraints: Compose (Android, desktop, web) and SwiftUI over the same states; ranking, filters and the pinned place unchanged; OpenSpec change `bolder-leaderboards`.

## Direction contract

THESIS: A board opens on its winner, and every other row is measured from them; it refuses the even table where first looks like sixth.

OWN-WORLD: The Trailhead Board's plain page under one dusk field, white words, the winning figure in bright gold, gold medallions for second and third, ink numbers below.

STORY: The athlete sees who leads and with what, reads how far behind the others are, and finds their own place in a row, in the pinned bar, or in the band itself with a You tag.

FIRST VIEWPORT: Phone: bar, one row of filter chips, then the full-width dusk band: a 72dp picture beside the name and day, the time at 56sp in gold under them; rows from 2 with medallion, avatar, name, time over "+4:24"; Your place pinned at the foot. From 600dp the time stands at the band's trailing edge.

FORM: A, the winner's band, over B (a stepped podium) and C (a finish line), with colours A2, dusk and gold, over real gold, violet, the place's own colour and a black scoreboard. Locked 2026-12-30. seed: none (pinned) "I like A, but not the chose colors", then "Dusk and gold".

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: the band is the first entry, not a header: it scrolls with the rows and opens what its row opened. Motion: none of its own.

Turned down: pale amber with brown (the first colours of A). Don't bring it back.

Sketches: `.impeccable/mocks/decision/boards-options.html`, `boards-colours.html`.
