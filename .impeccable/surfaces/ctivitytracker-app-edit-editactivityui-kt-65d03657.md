---
version: 1
slug: "ctivitytracker-app-edit-editactivityui-kt-65d03657"
primary_target: "feature/edit/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/edit/EditActivityUi.kt"
related_targets: ["feature/trim/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/trim/TrimUi.kt","feature/detail/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/detail/CombinePickerUi.kt","feature/invites/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/invites/AddPeopleUi.kt","iosApp/iosApp/Screens/EditActivityView.swift","iosApp/iosApp/Screens/TrimActivityView.swift","iosApp/iosApp/Screens/CombinePickerView.swift","iosApp/iosApp/Screens/AddPeopleView.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityFormSets.kt","feature/record/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/record/ManualActivityUi.kt"]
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

## Finish review (2026-12-03)

Verdict: ship after fixes. Structure matches the contract on both platforms: three headed cards, folded strips, audience marks, the recording rows under "Save your changes first", the save bar naming what changed, the wide pane with "As followers see it", Trim's map, profile, tiles, banner and bar, Combine's lanes.

Applied:
- Sport strip carries the sport's icon (trailing, ink muted) on both platforms and in every activity form (`ActivityFormSport.type`).
- Add is outlined like Remove: Compose drops Add's violet label, iOS uses `AppSecondaryButton` instead of the filled `AppButton`.
- Add people opens with one line and More (`add_people_notice` + `add_people_notice_more`), aligned with the headings.
- Combine's candidate card keeps the page's 16dp margin (it was inset twice, 32dp).

Kept, with reason:
- iOS section headings in the system grouped-list header colour: DESIGN.md "Section headings" chooses that for iOS.
- iOS `AppSecondaryButton` tinted, and the system's dimmed disabled `borderedProminent` for Save and Trim: the iOS design system's button rules (`AppButton.swift`), shared by every screen.
- iOS fold chevrons (`DisclosureGroup`) versus the muted link chevron (`DisclosureMark`) on Gear and the recording rows: the system's distinction between opening in place and opening a sheet or page.
- Trim's totals card: both platforms list Distance, Moving time and Elapsed time (`TrimUi.kt`, `TrimActivityView.swift`); not iOS-only.

Resolved (2026-12-03): `AudienceMark` now has an icon per tier (globe, two people, two people trading arrows or linked on iOS, lock), so Followers and Mutuals no longer read as locked down.

## Sets (2026-12-27, `edit-strength-sets`)

Shared with Add activity. Strength, HIIT and cardio, and any activity that holds sets, get a Sets strip in About it after the title and place strips: closed, "8 sets · 4,900 kg" or "None"; open, a row per exercise ("Back squat", "3 × 10 · 90 kg"), then Add exercise.

Direction, chosen from three: one sheet per exercise. Editing inside the strip folded forms within a fold, and typed shorthand ("10 @ 80, 90") had to be learned. The sheet: title with Cancel and Done (Add for a new exercise), Reps or Time, one row of fields per set under column names, Add set beside what it copies, Change exercise, Remove exercise in the destructive pill. The exercise list (Recent, then All exercises, or a search's results) is in the same modal, so a pick turns the list into its sheet.

Wide windows show it as a dialog that a stray click outside doesn't close (`AppFormSheet`). Tab goes along the fields, reps then weight then the next set, and reaches the remove buttons after the last field. Recorded times are shown, never edited: quiet text under the set on a phone, a column on a wide sheet. iOS uses its own sheet with grouped rows and swipe to delete.

## Manual entry figures (planned 2026-12-27, `edit-manual-entries`)

Shared with Add activity, for activities with nothing recorded.

Direction, chosen from three: the open card. Folding the date in Add is how yesterday's run lands on today, and a sheet per figure costs two taps each. Add shows the figures card open at the top: units, Date and Started, Hours, Minutes and Seconds, Distance and Elev. gain, Temperature, then one quiet line, "Ends 8:02 AM · 5:09 /km" ("Ends now" until a date or start is picked). More figures opens average and max heart rate, average power and calories in place.

Edit folds the same fields into two strips in About it, after Sport: When ("Yesterday · 7:10 – 8:02 AM") and Figures ("10.2 km · 52:30 · 5:09 /km"). Figures open shows every field, with no More. The save bar names "When" and "Figures".

Errors sit under their field in the Error color with the error stroke, and the bar says why Save waits: "Can't save yet · Check the start time and heart rate". Pace is never a field.

Large text stacks paired fields in one column. Wide windows put four across, with Edit's preview beside. iOS uses grouped rows with controls trailing, the system's pickers, "Optional" as the placeholder, and the ends and pace line as the section's footer.

Mockups (working material, not committed): `.impeccable/mocks/decision/manual-entry-options.html`, `manual-entry-details.html`.

## Places in Add activity (planned 2026-12-28, `manual-entry-sport-details`)

Add activity gets Edit's Crag, Routes, Venue and Dive site strips, for activities typed by hand.

Direction, chosen from three: what and where. Sport moves up into a card of its own under the figures, and the strips it brings appear right beneath it: Crag, Routes, Venue, Dive site, then Sets. As in Edit, below Photos, they would land away from the sport that brought them. Above the figures, they would push the date off the first screen.

The order is the shared form's, so the Save step and import follow it: figures, sport and what it brings, Photos, then Title and description, Gear, Who sees it. For a run the sport's card holds one strip. One strip is open at a time across both cards. Edit keeps its own order.

Lists lead with the athlete's own places. Crag open: "Your crags" ("Left Flank", "12 visits"), None, Search crags. Venue open: "Your venues" ("Pool · 14 sessions"), the Nearby row asking on a tap only, None, Search venues. Closed, both read "Left Flank · your pick" or "None". Tapping a route opens the tick sheet Edit has.

Coming back from Add a missing route, the form is as it was left, with Routes open and the new route's tick sheet over it.

Large text wraps names and their lines in full. Wide windows keep one column, as the form does today. iOS uses disclosure rows with inline pickers, and a native sheet for the tick.

A plain Climb also shows Venue, which the mockups leave out.

Mockup (working material, not committed): `.impeccable/mocks/decision/manual-sport-options.html`.

## Dive figures (planned 2026-12-29, `manual-dive-details`)

Shared with Add activity, for dives typed by hand. A Dive strip follows Dive site.

Direction, chosen from three: the strip with tanks in a sheet. Everything in the strip grew by four fields per tank, and depth in the top card parted a dive's main figures from the rest of it.

Closed: "30.2 m · 26° · 2 tanks" or "None". Open: Max depth, Avg depth, Water temp and Visibility; More dive figures (bottom time, water, dive number); Tanks, a line each ("AL80 · Air" over "200 → 60 bar") and Add tank; then one quiet line, "Air use about 16.6 L/min, worked out from your tanks, average depth and time".

The tank sheet is the set editor's: Cancel and Done, then Gas (Air, EAN32, EAN36, Other mix), Size (common tanks with their water volume, Other), Start and End pressure, and Remove tank in the destructive pill. The mockup draws gas and size as chips; the build follows "Choices in a strip", so they are rows with radios (iOS: inline pickers).

For a dive the top card drops the temperature, which moves into the strip, and distance and elevation gain while they are empty. Errors sit under their field, and Done or Save waits. Large text stacks fields in one column. The form never says whether a dive was safe.

Mockup (working material, not committed): `.impeccable/mocks/decision/manual-dive-options.html`.

## Pool swims (built 2026-12-29, `manual-pool-swims`)

Shared with Add activity, for swims typed by hand. A Pool strip follows Venue.

Direction, chosen from three: the strip, like Dive. Lengths in Distance's place changed the top card when a sport was picked below it, and a pool with a typed distance left the swimmer to multiply.

Closed: "64 × 25 yd", "25 yd pool" or "None". Open: the pool as radios (25 m, 50 m, 25 yd, Other with its length and unit), Lengths, then "64 × 25 yd = 1,600 yd (1.46 km)". A pool nobody picked yet says where it came from: "From your last swim at Kearns Aquatic Center".

With lengths, Distance is filled and locked, and the line under the figures adds "Distance is from your lengths." Clearing them gives back the distance typed before. iOS uses the inline picker, and a locked row with its value trailing.

Finish review (2026-12-29), against option A on a phone, in a wide window and on iOS: no open finding. Two differences are meant: the four pools share one row where they fit and go two by two in large text, and "Clear pool" shows for a pool with no lengths, since a radio can't be unpicked. The locked distance keeps its text readable and only its outline fades.

Mockup (working material, not committed): `.impeccable/mocks/decision/manual-pool-options.html`.

## Figures of a recording (planned 2026-12-29, `correct-recordings`)

Edit only. A recording gets the Figures strip manual entries have, with only the fields that can change. No When, no duration, and no strip when nothing can change.

Direction, chosen from three: the strip. A row per figure with a sheet each cost two more taps a figure, and a page like Trim's needed its own save for what is usually one number.

Closed: "8.5 km · 45:12 · 5:19 /km". Open: Distance when there is no GPS, with "Recorded 8.2 km" and Restore under it once changed; the figures the device left out, each "Optional"; then one quiet line, "Your device recorded the time and heart rate, so those stay as they are." The line also says others can see what was typed.

On the activity page, one quiet line under the stats: "Distance edited, recorded as 8.2 km. Calories added by hand." No badge on the tiles, and nothing on feed cards.

iOS uses rows with trailing values, and Restore as a button in the distance's section.

Mockup (working material, not committed): `.impeccable/mocks/decision/correct-recordings-options.html`.

## When on a recording (planned 2026-12-29, `shift-recording-time`)

Edit only. A recording gets the When strip manual entries have, and three parts they don't.

Direction, chosen from three: the strip. The amount first was awkward for a clock that reset to 2000, and a page like Trim's needed its own save for one value.

Closed: "Fri, Dec 26 · 7:10 – 8:52 AM". Open: Date and Start; once changed, "Recorded Fri, Dec 26 · 12:10 AM" and Restore; Time zone, a searchable list; "Move by hours instead", which swaps Date and Start for Earlier or Later, hours and minutes; then one quiet line, "Moves the whole ride 7 hours later. Its length, laps and charts stay the same." The line also says that race results leave it out and that others who see the start time see the edit.

A zone that changes the clock asks which was right, as two radios with their results: "Same moment, 1:00 AM" and "Same clock time, 9:00 AM".

On the activity page, the line under the stats that names edited figures starts with "Time edited, recorded as Fri, Dec 26, 12:10 AM." The race board tells only the athlete why their ride isn't there.

iOS uses the system's date and time pickers, and Restore as a button in the same section.

Mockup (working material, not committed): `.impeccable/mocks/decision/shift-time-options.html`.

## Dive on a recording (built 2026-12-30, `complete-recorded-dives`)

Direction, chosen from three: only what can change. The Dive strip leaves out what the computer recorded and says so in one closing line; showing it locked made a long strip of fields nobody can use.

A figure typed over the computer's has "Dive computer said 14" and Restore under it, in one column from the start so typing never moves the field. On a phone visibility and the number stay side by side with Restore under its line; wide they take half the row each. In a tank's sheet a typed mix or size stays under its choices, then what the computer had.

Mockup (working material, not committed): `.impeccable/mocks/decision/complete-dives-options.html`.
