---
version: 1
slug: "ytracker-app-record-duplicatecompareui-kt-62ade38b"
primary_target: "feature/record/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/record/DuplicateCompareUi.kt"
related_targets: ["iosApp/iosApp/Screens/DuplicateCompareView.swift"]
---

# Compare a duplicate

Mode: Operate. Audience: an athlete importing files who has been told an import repeats something (in their log, or earlier in the batch), deciding between Ignore, Import anyway and Combine. Job: see whether the two cover the same ground, which is longer, and what each recording adds, then choose. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; `feed/import-duplicates`' choices and defaults stay; `feed/combined-activities` decides what Combine takes; OpenSpec change `import-duplicate-compare`.

## Direction contract

THESIS: The page answers the three questions the choice turns on, one card each (Same ground?, Which is longer?, What does each add?), each card's answer in its heading's trailing line, so the athlete can choose from the headings alone; it refuses a dump of two activity pages side by side.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, semibold values leading muted labels; the logged activity's route in Ridgeline Violet (the athlete's own line), the file's dashed in ink over it; start and end markers in route-start and route-end; streams as filled ink checks against hollow grey rings; the reason as a muted status line after an info icon; the choice bar on Surface Variant with the chosen option in the lilac container and a tick.

STORY: From a duplicate card's Compare link (batch), the duplicate notice (single file) or the Add a recording preview, the page opens on the reason, then Same ground? (both routes on one map, the share that overlaps), Which is longer? (the two recordings as columns, differences under the file's value), What does each add? (streams by recording, the count the file adds) and, with Combine chosen, one muted line on what Combine keeps. Choosing in the bar sets the duplicate's choice and goes back.

FIRST VIEWPORT: Phone: bar with back and Compare; "Same ride on another device · Sep 8, 7:02 AM"; Same ground? card, "96% of the route overlaps", the map with both lines and a legend naming each by where it is and its device; Which is longer? with Apple Watch and Edge 840 columns (distance, moving time, climb, avg speed; "+0.8 km" under 43.1 km); the choice bar pinned at the bottom, "Sep 8 · what should the import do?" over Ignore / Import anyway / ✓ Combine. Exact copy: "The same route", "Identical", "Nothing new", Ignore ticked. Wide: the page in the import's side pane.

FORM: Three questions, then choose, the roll's lead (card 1 of 3; The combined activity first and Only what's different were the others), picked unsteered 2026-12-05. seed:235fc5639df69aaddfc68ee78552801f

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: choosing in the bar is the decision; the page closes and the duplicate's card shows the new choice. Motion grammar: the platform's own push and pop; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/dup-questions.html` (chosen), `dup-combined.html`, `dup-diff.html`.

## Finish review (2026-12-05)

Reviewed against this contract, DESIGN.md and the change's spec; `dup-questions.html` wasn't on disk, so the build was judged against the contract's text. Evidence: the Compose screenshots (`DuplicateCompareScreenshots`) and the iOS snapshots (`DuplicateCompareSnapshotTests`, `ImportSnapshotTests`), phone, wide and large text.

Verdict: ship. Fixed from the review:
- At large text, Compose's choice bar becomes a menu chip; at accessibility sizes, iOS's becomes a menu, and its figures and streams stack, each recording's value under its name.
- With no route, both legends name the lanes.
- On iOS, the reason and the Combine line are muted lines, not cards, and the grids' value columns share the card's width.
- iOS has an iPad side-pane snapshot. A wide batch no longer pushes Compare before the width is known.

Kept: the Compose page as drawn. iOS adapts it in its own idiom: section headers outside the cards, and a segmented picker with no tick.

Open:
- iOS question headings take the system header grey that every `SectionHeader` in the app uses. DESIGN.md "Section headings" asks for the plain text colour, which is an app-wide `SectionHeader` change, not this page's.
- FORM's `seed:` holds the roll's raw key, not its 16-hex reference. Replace it with the reference the roll printed.
