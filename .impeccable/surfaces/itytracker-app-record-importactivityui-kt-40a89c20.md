---
version: 1
slug: "itytracker-app-record-importactivityui-kt-40a89c20"
primary_target: "feature/record/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/record/ImportActivityUi.kt"
related_targets: ["iosApp/iosApp/Screens/ImportActivityView.swift","iosApp/iosApp/Screens/ImportBatchView.swift","iosApp/iosApp/Screens/UploadsView.swift"]
---

# Import, import batch and uploads

Mode: Operate. Audience: an athlete bringing in files from a watch, bike or dive computer, often a whole export of months or years, more often on a wide screen than a phone. Job: see what a file or batch holds, settle what needs settling (time zone, duplicates, new devices, who sees them), save, and follow the uploads until they're done. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every import behaviour in `feed/batch-import`, `feed/import-duplicates`, `gear/gear-sensors` and `data/upload-queue` stays; OpenSpec change `record-import-redesign`.

## Direction contract

THESIS: A batch reads as the training it holds: every activity listed by month, over a month grid with a dot on each day that has one, which filters the list to a range when the athlete taps two days; duplicates are the part that needs the athlete, so they lead: a banner, their own marks on the grid, and a Duplicates chip whose rows are decision cards; it refuses the category's undifferentiated file list and its wall of notice paragraphs.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, semibold counts leading muted labels, Ridgeline Violet on Save, the selected range's ends and the dots of activities to save, Dusk Slate Container on the range between and on Ready marks, hollow ink-muted dots for duplicates, notices folded into one Before you save strip, error red only on Cancel the rest and a refusal.

STORY: The athlete picks a file or export; one file opens the shared activity form (map, figures, Photos, the Sport, Title, Gear and Who sees it strips) under a From card; a batch shows its counts (to save, in your log, combined), Before you save, the month grid and all activities by month; they tap two days to see a stretch, clear it with the chip's x or Show all, open Before you save to settle duplicates and devices, and save; Uploads then shows the count and bar, anything that needs them, and progress by month.

FIRST VIEWPORT: Phone, batch: bar with back, Import, Add files; a count card (11 to save, 2 in your log, 1 combined); a lilac banner "3 duplicates need a look" with Review; a Before you save strip (time zone, new device, who sees them); the month grid with prev and next, violet dots for new and ink diamonds for duplicates; All / Duplicates / New chips; under Duplicates, decision cards (this import beside what it repeats, the reason, Ignore / Import anyway / Combine with the default ticked); "All 14 activities" by month, each row a sport icon, date, two figures and a mark (Ready, In your log, Combined); a bottom bar with "11 to save", its date span, and a Save 11 pill. Filtered: the range's ends filled violet, between in Dusk Slate Container, a chip "Sep 17 - 21 x" with "4 of 14 shown" and Show all. Wide: the grid in a 400dp side pane beside the list (DESIGN.md Wide windows).

FORM: On the calendar, the roll's lead (card 1 of 3; Check then save and Map with a list sheet were the others), steered 2026-12-01: all activities listed by default, a range tapped on the grid filters the list, a chip and Show all clear it; duplicates given prominence by banner, grid marks and a Duplicates chip (option C of three). seed:7dbf37d97ae810c0

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: tapping two days on the grid narrows the list to that range in place, and the chip's x restores every row. Motion grammar: the platform's own list changes (animateItem / SwiftUI list animation); nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/imp-calendar-v2.html`, `imp-dupes.html` (phone 4).

## Finish review (2026-12-01)

Verdict: ship with fixes, judged by eye against `imp-calendar-v2.html` and `imp-dupes.html` on Android layoutlib screenshots and iOS 26.0 snapshots (Android's batch states are 400x500 crops, so its Duplicates filter and range chip were judged from the wide capture and iOS).

Kept: the month grid's dots, diamonds and legend; the in-place range filter with its chip and Show all; iOS's paired decision cards under Duplicates; the single-file form with the From card above it; the grid in the side pane on wide windows.

Fixed after the review:
1. Why an activity looks like a duplicate is a status, not a failure: ink muted after an info icon on both platforms (`DuplicateWarning`, `ImportActivityView`), no longer red.
2. The batch's Save pill says "Save 3" and keeps to one line on iOS phones.
3. iOS: the decisions banner and the days between a range's ends are Dusk Slate Container (`Color.secondaryContainer`, `SecondaryContainerColor`), as on Android.
4. Uploads: an import's months read newest first, and its activities get their own heading under them. Within the group the count and bar already lead, then Needs you, then the months, as `data/upload-queue` asks; the plain queue's sections sit above import groups on purpose.

Not taken:
- A count card in place of the heading: the save bar already says the counts ("13 to save · 11 new · 2 combined · 1 ignored", DESIGN.md "Decisions lead"), so a second copy at the top would repeat it.
- The comp's row anatomy (sport icon, date, two figures, a Ready / In your log / Combined mark, the file in the opened row): the batch rows keep their selection checkbox from `feed/batch-import`, and reworking every row on both platforms is a follow-up of its own.
- Android's tonal card fill and the batch screenshots' short preview: a design-system question and a test-harness one, outside this change.
