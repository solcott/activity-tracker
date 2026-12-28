# Design

## Context

See proposal.md for why. What shapes the approach:

- Manual entry builds an `ActivityDraft` that starts at now minus a duration typed in decimal minutes.
- Edit activity saves in two ways. A title, sport or photo change rewrites the record (`ActivityManager.edit`). Anything placed by a detail category (gear, crag, ticks, venue, sets) goes through one queued operation, `ActivityMoves`, which reads every place the activity is stored and saves each part to its tier.
- The figures here are spread over categories: start time, heart rate, power, pace and speed, and calories each have a tier, while duration, distance, elevation and temperature are core. With a hidden start, the record holds only the local day.
- No field says an activity was entered by hand. `FormyMirror.sourceOf` works it out for the owner from the stored source file and track.
- `AppDatePickerDialog` exists. No Compose time picker does.

## Goals / Non-Goals

**Goals:**
- One set of fields and rules for Add and Edit, on every platform.
- An edit that works offline, and never puts a figure at a wider tier than its category's.
- No figure of a recording editable by mistake, even when its data can't be read.

**Non-Goals:**
- A figures editor for recordings (`correct-recordings-without-gps`). The fields and texts should be reusable by it.
- Moving time apart from elapsed time. An entry's two are the same.

## Decisions

### 1. Add lies open, Edit folds

Chosen from three layouts (`.impeccable/mocks/decision/manual-entry-options.html`, details in `manual-entry-details.html`).

- **Add:** the figures card at the top holds units, date and start, hours, minutes and seconds, distance and elevation gain, and temperature, then one line with when it ends and its pace. More figures opens average and max heart rate, average power and calories in place.
- **Edit:** two strips in About it, after Sport: When ("Yesterday · 7:10 – 8:02 AM") and Figures ("10.2 km · 52:30 · 5:09 /km"). Figures shows every field, with no More.
- Large text stacks paired fields. Wide windows put four across.
- iOS uses its own form rows with the control trailing, the system's date and time pickers, and hour, minute and second wheels for the duration.

Alternatives: strips in both (the date is folded away, which is how yesterday's run lands on today), and tiles that each open a sheet (a tap and a sheet per figure).

### 2. What counts as a manual entry

An activity of the athlete's own that isn't combined and has no samples, no track and no source file. Typed sets don't count as samples. An invite's copy qualifies by the same rule.

- One rule in `core/data-activity` answers yes, no or unknown. It reads the source record and track from the athlete's `self` space and takes the streams Edit already loads. An entry still in the outbox answers from what is queued there.
- Unknown (offline, or a failed read) isn't "yes". The strips say the figures couldn't be loaded and don't open, as Sets does.
- `FormyMirror` uses the same rule for its source, so the two can't disagree.
- The move checks again when it is sent. If the stored activity turns out to have a track or samples, the figures are left as they are and the rest of the move applies.

Alternative: a field on the record. It would have to be public to be worth more than the rule, and entries already saved wouldn't have it.

### 3. The edit is part of the queued move

`MovePayload` gains `figures`: only the figures that changed, each with its new value or a mark that it was cleared. `ActivityMoves` lays it over the full record, exact start included, then splits it by tier as it does everything else.

- The hidden start needs nothing special: the split already writes the local day on the record and the exact start on its tier.
- `laidOver` applies it to a record rewrite sent after the move, so a title change doesn't bring old figures back.
- Edit opens from the last queued figures, so a second offline edit starts from the first.
- Changes to different figures on two devices both survive. For the same figure, the last one sent wins.

Alternative: put figures in `ActivityEdit`, which rewrites the record alone. It can't reach a figure in a narrower tier, and it needs the PDS to answer first.

### 4. What follows from a figure

Worked out in one place for Add and Edit: moving time equals elapsed time; average speed comes from distance and time, and is absent without a distance; best efforts, laps and pictures stay absent.

An edit that changes neither duration nor distance leaves the stored moving time and speed alone, since an invite's copy brought its own.

### 5. Untouched figures keep their stored value

Figures are stored in meters, seconds and tenths of a degree, and typed in the athlete's units. Only a field the athlete changed is converted. Otherwise opening a 6.21-mile run and saving would store a slightly different distance. Switching units in Edit redraws untouched fields in the new unit and leaves typed digits alone, as Add does today.

The start keeps its stored seconds unless the date or time is changed. A picked start is on the minute.

### 6. When

- **New entry:** it ends now until the athlete picks a date or a start, so the start shown moves back as the duration is typed. It is fixed when saved. Picking either one stops that.
- **Offset:** the device's zone at the picked date and time, so a July run logged in December gets summer time. A time that the clocks skipped moves forward by the gap.
- **Edit:** the entry's own `utcOffset` is kept, and the pickers read on it. An entry with none is read in the device's zone and stays without one.
- Changing the duration in Edit moves the end, not the start.

### 7. Limits

| Figure | Accepted |
|---|---|
| Start | January 1, 1970 to now |
| Duration | 1 second to 720 hours; minutes and seconds over 59 carry over |
| Distance | up to 10,000 km |
| Elevation gain | up to 100,000 m |
| Temperature | -100 to 100 °C |
| Heart rate | 20 to 300 bpm, max not below average |
| Average power | 1 to 5,000 W |
| Calories | 1 to 50,000 kcal |

Only the start is checked against now, not the end. A stored value outside these is kept until it is changed. Everything is optional except the duration. A distance or elevation gain of 0 is saved as none.

### 8. An entry inside a combined activity

Saving first sends what is queued for the combined activity and its members and reads them all, as every rebuild does. If that fails, nothing is saved and the form stays open with the reason. Otherwise the rebuild uses the entry's data with the edit laid over it in memory, and the entry's move and the combined activity's rewrite are queued together.

Reading before queueing matters: queueing the entry first and then failing to rebuild would leave the two disagreeing.

Alternative: queue a "rebuild" operation for later. Rebuilds aren't outbox operations today, and only this case would need one.

### 9. Trim needs something to cut

`TrimRules` refuses an activity with no samples and no track. That covers manual entries, and also the rare imported file that holds only totals, for which a trim had the same fault. The clock-time mode of the trim screen, its texts and its samples are then unreachable and go.

`TrimDrafts` uses the same rule, so an unsaved import with only totals isn't offered a trim either.

### 10. A time picker

`AppTimePickerDialog` joins the `ui/adaptive` wrappers over Material's time picker, which every Compose target has. It opens on typed entry for desktop and web and on the clock face on Android, follows the system's 12- or 24-hour setting, and `UseAdaptiveComponents` covers the widget it wraps.

## Risks / Trade-offs

- **A recording mistaken for a manual entry** would let its figures be overwritten → unknown never counts as yes, and the move checks again when it is sent.
- **A figure written at a wider tier** → it goes through the same split as every category field, with tests for each category narrower than the activity and for a hidden start.
- **Moving an entry to another day while it is in a combined activity** can stretch the combined one over days → allowed, as combining distant activities is. The athlete can remove the entry from it.
- **A new category appears when a figure is first typed** (heart rate on a Public entry) → it starts at the athlete's default for that category, capped at the activity, as Sets does.
- **Editing the start changes goals already met or missed** → intended. Goals are worked out from the activities as they are.
- **Typed figures count in club totals** → they already do for manual entries. Segment boards rank GPS tracks only.

## Migration Plan

No lexicon change, database migration or rewrite. The AppView needs a deploy only if the tests in tasks.md find an index that doesn't follow a changed start or distance. Queued moves from before the update have no `figures` and mean what they did. Entries already saved become editable at once.
