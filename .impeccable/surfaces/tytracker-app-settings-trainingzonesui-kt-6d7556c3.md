---
version: 1
slug: "tytracker-app-settings-trainingzonesui-kt-6d7556c3"
primary_target: "feature/settings/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/settings/TrainingZonesUi.kt"
related_targets: ["iosApp/iosApp/Screens/TrainingZonesView.swift"]
---

# Training zones: colour blocks

Mode: Operate. Audience: an athlete checking a zone's limits before or after training, or setting up a sport. Constraints: Compose and SwiftUI over the same `ZoneSummary`; the open set, the forms and the zone maths unchanged; OpenSpec change `zone-bars-in-training-zones`.

## Direction contract

THESIS: The page about zones shows them: every closed set is a band of its zones with their whole ranges; it refuses a settings list that hides the answer behind a tap.

OWN-WORLD: The Trailhead Board's plain page, the training-zone palette in full blocks edge to edge, ink numbers on colour, nothing else coloured.

STORY: The athlete finds the sport, reads zone 4's range, and opens the set only to see the other kinds or to edit.

FIRST VIEWPORT: Phone: bar, who can see your zones, the Zones heading, then per set its name over its thresholds and a full-width band: 68dp blocks, the zone's number over "161–179"; seven zones as four over three; Add a sport last.

FORM: B, the colour blocks, over A (slim bars) and C (steps). Locked 2026-12-30: "The whole range needs to be shown", then "Use color blocks". seed: none (pinned)

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: the band folds into the open set's full lists with the strip's own motion.

Sketches: `.impeccable/mocks/decision/zones-options.html`, `zones-ranges.html`.
