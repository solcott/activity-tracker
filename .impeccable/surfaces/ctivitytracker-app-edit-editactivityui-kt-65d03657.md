---
version: 1
slug: "ctivitytracker-app-edit-editactivityui-kt-65d03657"
primary_target: "feature/edit/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/edit/EditActivityUi.kt"
related_targets: ["feature/trim/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/trim/TrimUi.kt","feature/detail/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/detail/CombinePickerUi.kt","feature/invites/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/invites/AddPeopleUi.kt","iosApp/iosApp/Screens/EditActivityView.swift","iosApp/iosApp/Screens/TrimActivityView.swift","iosApp/iosApp/Screens/CombinePickerView.swift","iosApp/iosApp/Screens/AddPeopleView.swift"]
---

# Edit activity, trim, combine and add people

Mode: Operate. Audience: an athlete changing their own saved activity, on a phone right after it or on a wide screen while tidying a week. Job: fix what the activity says (sport, title, photos, gear), who sees it and each detail, and reach what changes the recording itself (trim, combine, people on it), then save. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every behaviour in `feed/activity-text`, `feed/activity-visibility`, `feed/detail-visibility`, `feed/activity-trim`, `feed/combined-activities` and `feed/activity-invites` stays, and Edit gains Sport; OpenSpec change `edit-activity-redesign`.

## Direction contract

THESIS: Everything an owner can change about an activity is on one page, folded into three headed cards by what it changes: About it (what the activity says), Who sees it (the activity and each detail), The recording (trim, combine, people, leaderboards); it refuses the category's long wall of open fields with Save at the bottom of the scroll.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, section headings in ink outside their cards, summary strips with one ink-muted chevron, audience marks (icon and word, ink muted) on every detail row, page-link rows with chevron-right, Ridgeline Violet only on Save, links and selection, Dusk Slate Container on the info banner and selected rows, error red only on a failure.

STORY: The athlete opens Edit from the activity page; they read the activity in summary lines, open one strip (Sport, Title and description, Photos, Gear, the activity's or a detail's audience), change it, and see the save bar count and name the change; they open Trim, Combine or People from The recording, come back, and save once with the filled Save at thumb height.

FIRST VIEWPORT: Phone: bar with Cancel (×) and "Edit activity"; heading About it over a card of four closed strips (Sport "Ride" with its icon, Title and description "Morning Ride · Dusty climbs…", Photos "3 of 10" with three thumbnails, Gear "Tarmac SL7"); heading Who sees it over a card: Activity "Followers", then Map, Start time, Heart rate, Power, each with its audience mark; footer "A detail is never shown to more people than the activity."; The recording begins below; a pinned bottom bar: "2 changes" over "Title, Who sees it", filled Save at the trailing edge. Wide: the cards in the content column, a 400dp pane holding the save bar's content then "As followers see it" (map, title, three figures). Trim: map card (kept part violet, cut ends dashed ink muted) with a before-to-after tile, Time / Distance segmented, profile with two handles, Start and End tiles, a suggestion banner with Apply, a bottom bar saying what the cut removes beside a filled Trim. Combine: one line and More, candidates as rows with a two-lane time bar (this recording, the candidate) showing their overlap, Combine outlined. Add people: one line and More, On this activity (n) person rows with Remove, Your followers with a search field and Add.

FORM: Three cards by what changes, the dealt lead (card 1 of 3; The page in edit mode and The one activity form were the others), locked 2026-12-02 with Sport added to Edit and Save at thumb height. seed:dab8d79d78c7d088

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: the save bar names what changed ("2 changes · Title, Who sees it") and updates as each strip's value changes, and undoing a change takes it back off the count. Motion grammar: the shared strip spring (`StripMotion`, iOS `stripMotion`) for every fold; the save bar's text changes in place with no animation of its own; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/edit-groups.html`, `edit-groups-wide.html`, `edit-groups-trim.html`, `edit-groups-combine.html`, `edit-groups-people.html`; all three directions side by side in `edit-compare.html`.
