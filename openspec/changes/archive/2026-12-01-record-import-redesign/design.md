# Design

## Context

- **Record** (`RecordUi.kt`, iOS `RecordView`) is one scrolling form: the sport picker as chips, the timer and figures, then title, description, gear and visibility, then the controls. `RecordState` carries the totals and the form fields. It has no live track, no GPS accuracy and no photos. `ActivityRecorder` holds the track and saves it as it goes (`record/gps-recording`).
- **Manual activity and Record** don't use the shared details form (`DetailsForm`, `ActivityDetailsFields`). That form is how import and edit get a description, a dive site and up to `maxMedia` photos, and it already compresses photos once (`PhotoCompression`, `PhotoPick` on iOS).
- **The import batch form** (`ImportBatchForm.kt`, iOS `ImportBatchSections`) already lists every activity by month, oldest first, with checkboxes. It filters to All / New / Duplicates, sets one action for every shown duplicate, and previews each row with the duplicate's match beside it (`feed/batch-import`). Notices (time zone, duplicates, devices) are separate cards of prose (`TimeZoneNotice`, `DuplicateNotice`, `NewDevicesForm`).
- **`ImportBatchScreen`** (feature/feed) is the feed's page of an already-imported batch: activity cards by month (`feed/import-cards`). **`UploadsScreen`** lists the upload queue's items and import groups (`data/upload-queue`).
- **Directions:** the surface briefs hold the chosen directions: `.impeccable/surfaces/tt-activitytracker-app-record-recordui-kt-58291b32.md` (Record) and `…importactivityui-kt-40a89c20.md` (import). Mockups are in `.impeccable/mocks/decision/` (not committed).

## Goals / Non-Goals

**Goals:**
- Record becomes a map with a three-height sheet. Its description, gear, visibility and photos move to a Save step after Finish. Recording behaviour (background, recovery, pauses, saving as it goes) doesn't change.
- Save, Manual activity and the single-file import preview share one activity form built on `ActivityDetailsFields`, so all three can take photos.
- The batch form gains the month grid as a date-range filter and puts duplicates first. Every behaviour `feed/batch-import` already has stays.
- Uploads leads with the import's count and what needs the athlete.
- Both shells (Compose and SwiftUI) draw the same content, chosen in Kotlin.

**Non-Goals:**
- Auto-pause, heart rate sensors (`record-heart-rate-sensors`), live segments (`record-live-segments`) and the duplicate Compare screen (`import-duplicate-compare`). Record leaves visual slots for the second and third, and the duplicate card a Compare link for the fourth, which isn't shown until that change ships.
- A screen lock for Record (offered in the mockups, not chosen).
- Desktop and web recording. They keep manual entry and import only.

## Decisions

**1. The sheet's height is UI state; what it shows is presenter state.**
- The sheet's three heights (down, middle, up) are each platform's own: a Material bottom sheet in Compose, SwiftUI presentation detents on iOS. That keeps the platforms' drag physics and accessibility.
- What each height shows (the figures, the tiles chosen for the sport, laps) comes from `RecordState`, and its text from `RecordTexts`. That way both UIs agree.
- *Alternative:* a hand-built draggable panel. Rejected: it fights each platform's gestures and VoiceOver/TalkBack.

**2. `RecordState` gains the live track, GPS quality, laps and the picked photos.**
- **Live track:** a `RouteMap` of the live track, so the existing map pieces draw it on both platforms (`RouteMapView`, the Compose map). Its `key` stays fixed while recording, so adding points doesn't reframe the map. The view follows the position until the athlete pans, and Recenter starts following again.
- **GPS quality:** a `GpsSignal` (Searching, Weak, Good, Lost), derived in the presenter from the last fix's age and accuracy. The thresholds live in one place, beside the recorder.
- **Laps:** the recorder starts a lap when the athlete taps Lap. Laps are kept with the recording, so recovery restores them, and saved as the activity's laps.
- **Photos:** an `ActivityDetailsFields`, as import has. A photo taken mid-recording is compressed at once (`PhotoCompression`) and kept with the recording in the recording store, so a crash doesn't lose it. Its position comes from the last fix and is shown on the map only. No location is written into the photo, which keeps `PhotoCompression`'s strip-metadata rule.
- *Alternative:* keep photos in memory until Save. Rejected: `record/gps-recording` promises recovery after the app stops, and photos are part of the recording now.

**3. Ready, Recording, Paused and Finishing are one screen with a phase, not separate screens.**
- The phase comes from `RecordingState.Status` plus a new `finishing` flag (the Finish question).
- **Save is a separate full-screen form:** the shared activity form, pushed after Save ride. It needs the keyboard and room for strips, and its back returns to the paused recording rather than discarding it.
- Discard keeps its confirmation (`record/gps-recording`).

**4. Start waits for a fix, with a way past it.**
- Start is held while the signal is Searching. "Start without GPS" starts anyway and records time only until a fix arrives; the route starts at the first fix.
- *Alternative:* start at once and let the route fill in. Rejected: athletes start before the fix and lose the first stretch without knowing.

**5. One activity form for Save, Manual and the single-file import preview.**
- **Shape:** a map-and-figures card (no map for Manual), Photos, then the strips (Sport, Title and description, Gear, Who sees it).
- **Built from:** `AppStripCard` and `AppSummaryStrip` in Compose, and `StripLabel` in SwiftUI.
- **Contracts:** Manual and Record gain `ActivityDetailsFields` and keep their other fields. The form is one composable in `:app-common-ui` and one view in `iosApp/iosApp/Design` (or `ActivityFormSections`), so `edit-activity-redesign` reuses it.
- *Alternative:* one strip per field, as the profile's edit form does. Rejected: title and description belong together, and a single-file import has more fields than fit as one strip each.

**6. The month grid filters the batch.**
- **Shared rules:** the grid's days, dots and range come from shared code (`ImportActivityTexts` or a `BatchCalendar` in `feature/record/api`): which months have activities, each day's new and duplicate counts, the range, and "N of M shown". The UIs only lay it out.
- **Filter state:** the range is presenter state beside the existing All / New / Duplicates filter, and the two combine.
- **Save is unaffected:** select or deselect all, and one action for many duplicates, keep acting on the activities the filter shows (`feed/batch-import`). Save saves every selected activity, whatever is shown.
- **Wide windows:** the grid moves into the 400dp side pane (`ui/card-pages`, Wide windows).
- *Alternative:* a date-range picker dialog. Rejected: the grid is also the batch's overview.

**7. Duplicates lead.**
- **Banner:** "N duplicates need a look", whose Review sets the Duplicates filter.
- **Grid:** marks duplicate days apart from new ones, a diamond rather than a dot, so the mark doesn't rely on colour.
- **Decision card:** under the Duplicates filter, each duplicate's row is a card showing:
  - the import beside what it repeats;
  - the reason, from the existing exact-copy and other-device rules;
  - the three actions as a segmented control: Material's `SegmentedButton` through `ui/adaptive`, SwiftUI's segmented `Picker` on iOS.
- **Save bar:** counts what saving does (new, combined, ignored) from the presenter's selection.

**8. The feed's batch screen takes the month grid too.**
- `ImportBatchScreen` already groups a batch's cards by month. It gains the same grid and range filter, read-only (no duplicates or checkboxes), so an imported batch reads the way it did while importing. DESIGN.md's Read and edit asks for this.
- **Paging:** the grid only marks days of loaded pages; the next page loads as the range reaches it. That avoids loading a whole batch up front.

**9. Uploads leads with the count.**
- **Order:** the import group's uploaded count and progress bar first, then a Needs you group (refused items with Send again, skipped with their reason), then the import's progress by month, then Cancel the rest.
- **Month counts** come from the queue's items for that import, grouped by start month in shared code.
- Every behaviour in `data/upload-queue` stays.

**10. GPS glyph and status pill are design-system parts.**
- `AppGpsStatus` (glyph and bars) and the status pill go in `ui/adaptive` and `iosApp/iosApp/Design`, with their four states in the screenshot suite and the iOS design gallery. The glyph is drawn, not an icon font, so the bars scale with it.
- **Colour:** ink for Good, ink muted for Weak, outline dashed for Searching, error for Lost. Never violet or amber (DESIGN.md's colour rules).

## Risks / Trade-offs

- **[Moving title, description, gear and visibility after Finish changes a habit]** → They were rarely filled in before a ride. The Save step opens with them, and Discard still asks. Record's activity type stays one tap away in the sheet's chip.
- **[A full-screen map costs battery]** → The map follows the athlete's position without animating every fix, and the platforms' maps stop drawing when the screen is off. Recording itself already runs without the screen.
- **[Photos in the recording store grow it]** → They're compressed before they're stored, limited to `maxMedia`, and dropped with the recording on Discard or after Save.
- **[A very long batch makes the grid slow to page]** → The grid shows one month at a time and is driven by the loaded pages (decision 8). Month counts for unloaded pages come from the batch's summary where the import already has it.
- **[Segmented duplicate actions don't fit narrow phones with large text]** → The control wraps to a menu (`AppMenu` / SwiftUI `Menu`) under large Dynamic Type or font scale. That is checked in the large-text screenshot and an iOS accessibility snapshot.

## Migration Plan

UI and contracts only: no lexicon, AppView or migration changes. A recording in progress when the app updates is recovered as today (`record/gps-recording`); laps and photos start with the next recording.
