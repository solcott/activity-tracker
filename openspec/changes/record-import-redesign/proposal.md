# Proposal

## Why

Recording, manual entry and import are how every activity gets in, and they still use stock platform layouts from before the redesigns. They don't use DESIGN.md's card pages, strips, stat order or colour rules. Each screen arranges its fields, progress and errors its own way. These screens come first because every later page depends on what they put in.

## What Changes

- **Record** (`RecordScreen`, iOS `RecordView`). The direction is chosen: a full-screen map with a figures sheet.
  - The live route fills the screen. Back, a sport chip and a status pill float over it; recenter and camera sit on its edge.
  - A bottom sheet holds the timer, three figures, and Pause and Finish.
  - Pulled down, the sheet keeps one line of time and distance, and Pause.
  - Pulled up, it shows figure tiles chosen per sport, laps and a Lap button.
  - GPS status is an icon: a target glyph with signal bars. It's dashed while searching, muted when weak, ink when good, and red and slashed when lost, with a one-line banner when it changes.
  - **Ready step:** sport chips in the sheet, and Start waits for a GPS fix, with Start without GPS beside it. (Auto-pause is not in this change.)
  - **Finish** asks once in the sheet: Save ride, Keep going, or Discard.
  - **Camera on the way:** a photo taken mid-recording is pinned on the map and attached to the activity.
- **Save, Manual activity and the import preview** share one activity form:
  - a map and figure card,
  - a Photos row (taken on the way, or added here),
  - the Sport, Title and description, Gear and Who sees it strips.

  The same form serves Edit activity in `edit-activity-redesign`.
- **Import activity, Import batch and Uploads** (`ImportActivityScreen`, `ImportBatchScreen`, `UploadsScreen`; iOS `ImportActivityView`, `ImportBatchView`, `UploadsView`). The direction is chosen: on the calendar.
  - **One file:** the shared activity form under a From card (file, device, start).
  - **A batch:**
    - **Duplicates up front:** a banner ("3 duplicates need a look", Review) above everything else. Each duplicate is marked on the month grid, apart from new activities (a diamond beside the dots).
    - **Filter chips** (All, Duplicates, New) narrow the list. Under Duplicates, each row is a decision card:
      - this import beside what it repeats (in your log, or earlier in this batch);
      - a one-line reason (exact copy, same activity on another device, recorded twice in this batch);
      - Ignore / Import anyway / Combine, with the default from `feed/import-duplicates` already chosen.
      - a Compare link, which does nothing until `import-duplicate-compare` builds the screen it opens.
    - One Before you save strip for the rest: time zone, new devices, who sees them.
    - Every activity is listed by month by default.
    - **Bottom bar:** says what saving will do ("13 to save · 11 new · 2 combined · 1 ignored"), then Save.
  - **Filtering:** the chips and the grid combine. Tapping two days on the grid filters the list to that range. A chip naming the range, with its x, or Show all, clears it. The filter only narrows what's shown; Save still saves every chosen activity.
  - **Uploads:** the uploaded count with a progress bar, then Needs you (refused and skipped), then progress by month, and Cancel the rest.
- **DESIGN.md** gains the patterns this group settles:
  - a live capture screen (map with a figures sheet)
  - the GPS status glyph
  - the shared activity form with Photos
  - the batch's month grid as a date-range filter
- **Not in this change:** live heart rate is `record-heart-rate-sensors` and live segments are `record-live-segments`, and comparing a duplicate with what it repeats is `import-duplicate-compare`. Record leaves room for both (a heart rate slot in the status pill, a Segments group in the raised sheet).

## Capabilities

### New Capabilities
- `record/record-screen-layout`: covers the recording screen's map and sheet, GPS status, the Ready step, laps, photos taken while recording, the Finish question and the Save step.

### Modified Capabilities
- `record/gps-recording`: the recording screen no longer holds the activity's details. Description, gear and who sees it move to the Save step, and Finish asks in the sheet.
- `feed/batch-import`: the batch form gains the month grid as a date-range filter, and duplicates come first (banner, grid marks, decision cards, a save bar that counts the outcome).
- `feed/import-cards`: the feed's batch screen gains the read-only month grid.
- `data/upload-queue`: Uploads leads with the import's count, then what needs the athlete, then progress by month.
- `ui/card-pages`: one activity form (figures, Photos, strips) for Save, Manual activity and the single-file import preview.

## Impact

- **Contracts and presenters:** `RecordState` gains the live track for the map, the GPS signal, laps and picked photos. Manual activity and the import preview gain photos.
- **UI modules:** `feature/record/ui`, `feature/feed/ui` (import batch), `feature/uploads/ui`.
- **Shared parts:** the map in `app/common/ui`, and on iOS `RecordView` with the native map.
- **Design systems:** `ui/adaptive` and `iosApp/iosApp/Design` for the sheet, status pill and GPS glyph.
- **Tests:** `:app-fixtures` samples, Android screenshot references and iOS snapshots.

Mockups (not committed): `.impeccable/mocks/decision/record-final.html`, `record-states.html` and `imp-calendar-v2.html`.
