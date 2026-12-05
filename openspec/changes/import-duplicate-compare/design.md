# Design

## Context

When an import repeats an activity, the athlete chooses Ignore, Import anyway or Combine (`feed/import-duplicates`). What they see to choose by today:
- **The batch's duplicate card:** both dates, the device and a one-line reason.
- **The opened row's sheet:** a small two-column block (sport, start, length, distance, device; `Comparison` in `ImportBatchForm.kt`, iOS `ImportComparison`).
- **The single-file import's duplicate notice:** only the reason.

None of these shows the route, the climb or which streams each recording has. Those are the facts that separate "another device on the same ride" (Combine) from "a different ride that overlaps" (Import anyway).

All three entry points are inside the import screen (`ImportActivityScreen`: a single file, a batch, or Add a recording). The file's side exists only in the import presenter's memory: the parsed file, already re-read for the opened row (`ImportItemPreview`). The other side is one of:
- an activity in the log (`getActivity` and `getActivityStreams`)
- one still uploading (its local copy)
- an earlier row of the batch (its parsed file)

## Goals / Non-Goals

**Goals:**
- One Compare page on Android, desktop, web and iOS, from the decision round.
- Answer the three questions the choice turns on (same ground, which is longer, what each adds), each answered in its card's heading.
- The choice made there is the duplicate's choice, and the page closes.

**Non-Goals:**
- No change to how duplicates are found, their defaults or what Combine does (`feed/combined-activities`).
- No lexicon, AppView or query changes: the logged activity is read with the queries the activity page uses.
- No comparison of more than two recordings, and none for activities already in the log (the combine picker has its overlap lanes).

## Decisions

### D1. The layout: Three questions, then choose
The decision round dealt three structures (seed:235fc5639df69aaddfc68ee78552801f):
- **Three questions, then choose**
- **The combined activity first:** a preview of what the chosen option makes, each figure tagged by source.
- **Only what's different:** the map full width, then only the differences, with the full figures behind a link.

The athlete chose **Three questions, then choose** (sketch `.impeccable/mocks/decision/dup-questions.html`; surface brief `.impeccable/surfaces/ytracker-app-record-duplicatecompareui-kt-62ade38b.md`). The combined preview leads with a result the athlete hasn't chosen, and has nothing to show for an exact copy. Only what's different hides the figures that let the athlete check the summary.

The page, top to bottom:
1. **The bar:** back and the title "Compare".
2. **The reason:** a muted status line after an info icon, as the batch's warning reads (`DuplicateWarning`), with the start time. For example "Same ride on another device · Sep 8, 7:02 AM", "Exact copy of what's already in your log", "Recorded twice in this batch", or "Starts 3 hours apart, same length: check the time zone".
3. **Same ground?** (D4)
4. **Which is longer?** (D5)
5. **What does each add?** (D6)
6. **With Combine chosen:** one muted line on what Combine keeps (D6).
7. **The choice bar,** pinned at the bottom (D7).

Each card's heading carries its answer as a trailing muted line ("96% of the route overlaps", "This file, by 0.8 km", "Edge 840 adds 3"), so the headings alone settle most choices.

### D2. A page of the import, not a screen of its own
Compare is a state of the import screen: `ImportActivityState.compare: DuplicateCompare?`, opened by `ImportActivityEvent.OpenCompare(index)` and closed by `CloseCompare`. Compose draws it as a full page over the import. iOS pushes `DuplicateCompareView` from the state (`navigationDestination(item:)`), as it does the opened row.

The proposal named a new Circuit screen. That would have to carry the parsed file through navigation or a holder in session scope, and a choice made on it would have to come back as a result. As a state of the import presenter it reads the file the presenter already holds, and a choice is the existing `DuplicateActionChanged(index, action)`. It has no URL, so `app/links` is untouched: a compare page can't outlive its import.

**The opened row's sheet** loses its small comparison block. It gets a "Compare with Morning Ride" strip that opens this page instead.

### D3. What it reads
`DuplicateCompare` holds, for both sides:
- a label (device name, else "In your log", "This file" or the batch file's name)
- the route (or none)
- the figures
- the stream channels present
- the start and end

It also holds the reason, the chosen action, the actions offered, `exactCopy` and a load state for the other side.

- **The file's side:** from the parsed file, as `ImportItemPreview` reads it.
- **An activity in the log:** `ActivityRepository`'s activity and streams, as the activity page loads them. The athlete's own activity, so every tier is theirs to read.
- **Still uploading:** the local copy the outbox holds.
- **Earlier in the batch:** that row's parsed file.

The other side loads beside the page. Until it has loaded, its column and map line show placeholders. If it fails, each card says "Couldn't load Morning Ride" with Retry, and the choice bar still works, since choosing never needed the comparison.

### D4. Same ground?
**The overlap:** the share of the file's track length that lies within `SegmentGeometry.CORRIDOR_M` of the other track, measured with the stretch test `PathOverlap` uses. It is rounded down to a whole percent, so 99.6% reads 99% and only a true match reads 100%.

**The heading's answer:**
- "96% of the route overlaps"
- "The same route" for an exact copy
- "Different routes" under 10%

**The map:** both routes on one `RouteMap`, the other side's route over the file's:
- **The other side** (the athlete's own activity) in Ridgeline Violet, 4px, with the white casing.
- **The file** dashed in ink, 3px.
- **Markers:** the start and end in route-start and route-end, once for the file.
- **Legend:** under the map, one entry per line, naming where it is and its device ("In your log · Apple Watch", "This file · Edge 840").
- **Interaction:** the map is static, so a drag scrolls the page.

**With no route on either side** (indoor, a dive without GPS), the card shows the two recordings' time spans as the combine picker's two-lane bar (`CombineLanes`), with its words: "Overlaps 7:12 AM to 8:15 AM". The heading's answer becomes "Same time". With a route on one side only, the map shows that one, and the legend says the other has no route.

### D5. Which is longer?
- **Columns:** a label column, then one column per recording, headed by its label: the other side first, the file second. Two sides of the same device are headed "In your log" and "This file".
- **Rows:** distance, moving time, climb, the sport's speed or pace (`StatText`), and average heart rate. A row shows only when either side has it.
- **Values:** semibold, with the label muted.
- **Differences:** under the file's value, muted and signed ("+0.8 km", "−1:28"), only where the values differ.
- **The heading's answer:** "This file, by 0.8 km", "In your log, by 0.8 km" or "Identical". By moving time when neither side has a distance.

### D6. What does each add?
- **The grid:** a row per channel that either side has: heart rate, power, cadence, altitude, temperature, and for dives depth and water temperature. One column per recording, as in D5.
- **The marks:** a filled ink check where a recording has the channel, a hollow grey ring where it doesn't. Never violet, which would read as selected.
- **The heading's answer:** "Edge 840 adds 3", or "Nothing new" when the file adds no channel.

**With Combine chosen,** a muted line under the card says what Combine keeps, in `feed/combined-activities`' terms: "Combine keeps both: each stream comes from the recording with the most of it. The activity keeps Morning Ride's title, photos and who sees it." For a duplicate within the batch it names the earlier row.

### D7. The choice bar
- **Placement:** pinned at the bottom on Surface Variant.
- **The line over it:** "Sep 8 · what should the import do?"
- **The control:** a three-way segmented control (`AppSegmentedButtons`; iOS a `Picker` with the segmented style) with the actions the duplicate offers. While the logged activity is still uploading Combine is left out, and the line says why.
- **Choosing:** sends `DuplicateActionChanged` and closes the page, so the duplicate's card shows the new choice.
- **Opened from Add a recording:** there is no choice to make, so the bar is absent and Back returns to the import.

### D8. Where it opens
- **The batch:** a "Compare" text link on each duplicate card, trailing its reason.
- **The single-file import:** "Compare" on the duplicate notice.
- **Add a recording:** a "Compare with Morning Ride" strip under the preview's From card. The reason line says "Adding to Morning Ride".
- **The opened row's sheet:** the strip from D2.

### D9. Wide windows
From 840dp (iOS: `sidePaneFits`), the batch keeps its grid in the side pane. Compare opens in that pane in its place (400dp, scrolling), with a close button in place of back, and the list stays beside it. Closing it, or choosing, puts the grid back. The single-file import and Add a recording have no side pane, so Compare opens as a page there at every width.

### D10. Platforms and texts
- **Compose:** builds from `ui/adaptive` and `:app-common-ui`.
- **The second route:** `RouteMap` gains a second route with a dashed ink line style, in Compose and iOS (`RouteMapView`'s MapKit overlay). It's added where the next map that compares two routes will find it.
- **iOS:** the page is a `List` with a section per card and the bar in a bottom `safeAreaInset`.
- **Texts:** every text with a rule is chosen in Kotlin (`DuplicateCompareTexts` in `feature/record/api`): the reason, each heading's answer, the differences, the legend, the Combine line and the bar's line. iOS reads them through Swift export.
- **DESIGN.md:** gains one entry, "Two routes on one map", shown to the user before it lands.

### D11. Accessibility
- **The map** is decorative. The heading's answer, and for no route the lanes' words, carry it.
- **A figures row** reads as one element: "Distance: Apple Watch 42.3 km, Edge 840 43.1 km, 0.8 km more".
- **A streams row** reads as one element: "Power: Edge 840 only", "Heart rate: both".
- **The choice bar** reads its line, then each option with "selected" on the chosen one.

## Risks / Trade-offs

- **Three cards make a long page on a phone** → Each heading carries its answer, and the bar is pinned, so the athlete can choose without scrolling past the first card.
- **Loading the logged activity's streams costs a request per opened comparison** → It runs only when Compare opens, and the page works without it (D3).
- **The overlap share can mislead on a short or looping file** → Exact copies and the no-route case have their own answers, and the map is there to check by eye.
- **A second line style is a new map piece on both platforms** → It's the only addition to `RouteMap`, and DESIGN.md records it so later two-route maps reuse it.

## Open Questions

None.
