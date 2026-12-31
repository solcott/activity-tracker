---
version: 1
slug: "ytracker-app-segment-starredsegmentsui-kt-c1bd000e"
primary_target: "feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/StarredSegmentsUi.kt"
related_targets: ["iosApp/iosApp/Screens/StarredSegmentsView.swift"]
---

# Starred segments: rows with the line

Mode: Operate. Audience: an athlete looking over the segments they care about, picking one to ride or checking their time. Constraints: Compose and SwiftUI over the same state; the line drawn on the device; other place rows unchanged; OpenSpec change `richer-starred-segments`.

## Direction contract

THESIS: Each star is known by its shape and by the athlete's own time; it refuses a list of names that all look alike.

OWN-WORLD: The Trailhead Board's open list, a neutral tile holding the segment's line in its trail-sign colour, ink times, one violet star.

STORY: The athlete spots a climb by its shape, reads their best, and opens it, or sees "No time yet" and goes to ride it.

FIRST VIEWPORT: Phone: bar, then six rows: an 88dp tile with the line, the name over its type and length, "24:18" over "Your best", the star; hairlines between.

FORM: A, rows with the line, over B (big lines) and C (a grid). Locked 2026-12-30: "Rows with the line". seed: none (pinned)

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: none added; unstarring keeps its row's own motion.

Sketch: `.impeccable/mocks/decision/starred-options.html`.
