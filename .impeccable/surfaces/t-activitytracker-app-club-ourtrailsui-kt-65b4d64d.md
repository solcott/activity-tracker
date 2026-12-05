---
version: 1
slug: "t-activitytracker-app-club-ourtrailsui-kt-65b4d64d"
primary_target: "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/OurTrailsUi.kt"
related_targets: ["feature/segment/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/segment/PathUi.kt","iosApp/iosApp/Screens/OurTrailsView.swift","iosApp/iosApp/Screens/PathPage.swift"]
---

# Trail stewards

Mode: Operate. Audience: the admins of a local trail organization keeping their trails' status true, often from the trailhead on a phone; and riders choosing where to go, who need to know who said a trail is closed. Job: a steward sets a trail open or closed with a notice in a few taps; a rider sees the status, its source and the next work day on the Trail page. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; updates are public `club.trailUpdate` records written as the club; a land manager's dataset wins; trail-sign colours stay for ratings; OpenSpec change `add-trail-stewards`.

## Direction contract

THESIS: A steward keeps its trails from one board on its club page, every trail a row grouped by status with the status as a tappable pill; riders get the result where they already look, the Trail page's one Conditions card, led by the status and who set it; it refuses a second conditions card and a mixed timeline that blurs who has authority.

OWN-WORLD: The Trailhead Board: paper-grey ground, white hairline cards at 16px; Our trails as one more pill in the club's view row; rows with a muted line and a status pill trailing (Closed filled in ink, Open outlined); the status sheet with Open / Closed segmented, Reopens, Notice, tags, photos and Post in its header; the steward line with the club's small avatar and a neutral "✓ drapertrails.org" badge; the status band in the existing closed treatment, its source muted under it.

STORY: An admin of Draper Trail Alliance opens the club, taps Our trails, taps Corner Canyon's Open pill, chooses Closed, sets May 3, writes the reroute notice, adds a photo and posts; the row moves under Closed. A rider opens Corner Canyon Trail, reads "Looked after by Draper Trail Alliance ✓ drapertrails.org", then "Closed until May 3 · Per Draper Trail Alliance", the notice, the riders' summary and the next work day with Help out.

FIRST VIEWPORT: Phone, club page: the identity, "✓ drapertrails.org · Steward of 14 trails", the view row with Our trails chosen, Closed (2) and Open (12) cards of trail rows with pills. Sheet: Cancel, Corner Canyon Trail, Post; Open / Closed; Reopens Sat, May 3; Notice; Photos; the posted-as line. Trail page: map, sport and difficulty, the name, the steward line, the Conditions card led by "Closed until May 3", the notice, Reports on 2 of 6 segments, the work day strip, then Segments.

FORM: Our trails board, the roll's lead (card 1 of 3; One timeline of updates and From the trail stewards card were the others), recommended and taken 2026-12-05 as the best fit with the places and club redesigns, keeping the steward card's work day as a strip in Conditions. seed:308ebd6eac2e4698fd108d97e89e682d

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: tapping a trail's status pill opens the sheet already on that trail; posting moves the row to its new group. Motion grammar: the platform's sheet and list animations; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/stw-board.html` (chosen), `stw-timeline.html`, `stw-card.html`.
