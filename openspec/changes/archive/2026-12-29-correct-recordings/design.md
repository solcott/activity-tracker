# Design

## Context

See proposal.md for why. What shapes the approach:

- A manual entry's figures are edited with `EntryEditor` and saved as a `FiguresChange` inside the queued move (`ActivityMoves`). When the move is sent, `isManual` is asked again and the figures are dropped for anything recorded.
- A summary figure alone doesn't say whether a device recorded it. Once typed into a recording, it looks the same as a recorded one.
- Distance is core, and so is the distance stream. Speed, laps' speeds and best efforts are in Pace/Speed. Heart rate, power and calories each have a category, so each may be on a details record in a narrower space.
- A trim works out distance as the record's distance minus what the distance stream says was cut. A combined activity takes distance from its members' streams. Both go wrong when the total and the stream disagree.
- A repo record can be read by anyone, whatever the app shows.

## Goals / Non-Goals

**Goals:**
- A figure the device measured is never lost: only distance can be replaced, and its recorded value is kept.
- One way of marking and undoing a correction that `shift-recording-time`, `correct-pool-lengths` and `complete-recorded-dives` can reuse.
- The page, charts, laps, goals and exports agree on one distance.

**Non-Goals:**
- Working elevation gain out from terrain. A typed gain is enough.
- Correcting a combined activity itself. Its members are corrected, as manual members are.
- Replacing any other measured figure, such as a wrong wrist heart rate.

## Decisions

### 1. The Figures strip

Chosen Dec 29, 2026 from three layouts (`.impeccable/mocks/decision/correct-recordings-options.html`).

Edit activity's Figures strip, which manual entries have, is offered on a recording with only the fields that can change. Closed, it reads as theirs does: "8.5 km · 45:12 · 5:19 /km". Open:

1. Distance, when it can be corrected. Once it differs from the recorded one: "Recorded 8.2 km" and Restore.
2. The figures the device left out, each "Optional".
3. One quiet line on why the rest isn't there: "Your device recorded the time and heart rate, so those stay as they are."

There is no When strip and no duration. A recording with nothing to fill in shows no Figures strip.

Alternatives: a row per figure with a sheet each (two more taps a figure), and a page of its own like Trim (its own save, for what is usually one number).

### 2. Which figures can change

A single rule in `core/model`, `FigureCorrections`, answers it for the form, for the send and for tests:

| Figure | Can be typed when |
|---|---|
| Distance, recorded | No track, no route line, no recorded pool lengths, and at most one leg |
| Distance, not recorded | The same |
| Elevation gain | None recorded, and no altitude channel |
| Temperature | None recorded, and no temperature channel |
| Average or max heart rate | That one isn't recorded, and no heart rate channel |
| Average power | None recorded, and no power channel |
| Calories | None recorded |

- A figure marked as typed (decision 3) can always be changed or cleared.
- A recorded 0 counts as not recorded for every figure but temperature: treadmills and trainers write 0 for climb and calories.
- **Any** stored track locks distance, however short. A few stray positions are rare, and a threshold would be one more rule to explain.
- With several legs, one total can't say which leg was wrong.
- Dives and combined activities aren't offered the strip. Pool swims with lengths get the rest of it; their distance belongs to `correct-pool-lengths`.
- Temperature wasn't in the proposal. Manual entries have it, and leaving it out would need explaining.

When the streams, the track's presence or a details record can't be read, the strip says so and can't be opened, as for manual entries. An unread figure is never taken for a missing one.

### 3. Two new fields

- `typedFigures`, on `feed.activity` and `feed.activityDetails`: which of that record's own figures the athlete typed. An open list of known tokens: `distance`, `elevationGain`, `avgTemperature`, `avgHeartRate`, `maxHeartRate`, `avgPower`, `calories`.
- `recordedDistance`, on `feed.activity`: meters, what the device recorded, only while a correction replaces it.

Each record lists only the figures it holds, so a hidden heart rate's mark is hidden with it. The splitter moves a token with its figure, and laying a details record over an activity joins the lists. Its parts belong to different categories, so `DetailCategory.SUMMARY_FIELDS` has one entry for it per category, each reading and stripping only that category's tokens: everything that walks the summary fields then handles the marks unchanged.

`typedFigures` with no `recordedDistance` reads as "added". With it, distance reads as "edited".

Both are as visible as the figure, by the athlete's choice on Dec 29, 2026. Alternative: keep them in the athlete's `self` space. Others would then see a typed figure as if it were recorded, and every correction of a Public activity would need a private record.

A manual entry carries neither: everything on it is typed.

For the three changes that follow: a replaced value is kept in a `recorded…` field beside it, in the same category, and what was only added is named in a list.

### 4. Correcting distance rescales what comes from it

The factor is the new distance over the one stored now, applied through the recorded total: each value goes back to its recorded one, rounded, and on to the new one, so repeated corrections don't add up their rounding. The move keeps the factor with it before its first write, so a save cut short and retried scales once. Applied to the stored data:

- **Scaled:** the distance and speed channels, laps' and the leg's distance and speeds, max speed and average stroke distance.
- **Worked out again:** average speed from distance and moving time, `lapSpeeds`, and `bestEfforts`. So a corrected run can meet a distance time goal, or stop meeting one, as the watch's own estimate already can.
- **Untouched:** time, altitude, heart rate, power, cadence, running form, cycles.

Everything that reads the streams then needs no change: charts, splits, trim, combine and exports.

Restore scales back to `recordedDistance` and removes both marks. The total is exact. A chart's sample may differ from the recorded one by a centimeter or a millimeter per second, because lexicons hold whole numbers. The imported file, when there is one, is never changed.

With no distance stream, only the totals change. A distance that wasn't recorded has nothing to scale.

Alternatives: changing the total alone (laps and charts don't add up, and trim subtracts the wrong amount), and scaling as the data is read (every reader, other apps included, would have to know).

### 5. Saving

`FiguresChange` already carries each figure as its new value or cleared, and that is enough:

- For distance, a value equal to the recorded one, or clearing a corrected one, means Restore. An untouched recorded distance can't be cleared: the field asks for one.
- As the move is sent, `FigureCorrections` is asked again with what is stored then, and only what it allows is applied. A figure that has since arrived from the device wins.
- `ActivityMoves` scales the stored streams in the same step and saves record, details and streams together, every write before a removal, as for sets.
- `queuedFigures` and the laid-over view show it at once. Charts show it through `feed.localStreams`.

### 6. Trims

A trim runs on the rescaled streams, so distance needs no new rule. Then:

- `recordedDistance` shrinks by the same share as distance.
- Typed calories shrink with moving time, as a device's do.
- Other typed figures stay as typed, since nothing says how they were spread.
- The marks stay.

### 7. Combined activities

- Correcting a member changes the member and rebuilds the combined activity, both or neither, the way a manual member's figures do. It needs a connection.
- Where members overlap, a figure a device recorded is taken before one the athlete typed, whatever the ranking. A corrected distance keeps its rank: it replaces a guess and doesn't fill a gap.
- The combined activity's `typedFigures` names each figure that took a typed value. It has no `recordedDistance`, since there is nothing to restore on it.

### 8. What people see

One line under the page's stats, to everyone given the figures: "Distance edited, recorded as 8.2 km. Calories added by hand." It says "Distance edited" alone on a combined activity. Feed cards, links and stories say nothing.

Alternative: a mark on each figure. It crowds the tiles, and a mark that has to be tapped is easy to miss with a screen reader.

### 9. Duplicates and copies

- An imported file is compared by the recorded distance, or by none when it was added, so importing the same file again is still an exact copy.
- An invite's copy takes the corrected distance and no marks. It is the invitee's own entry, with every figure theirs to change.

### 10. Exports

Rebuilt files hold the corrected and typed figures, as they hold everything else the app stores. The export screen says so when there are any. Imported back, they read as recorded: no format has a place for the mark.

## Risks / Trade-offs

- **A typed distance can win a weekly club board** → manual entries can already, and now it says "edited". Segment boards need a track, so they can't be touched.
- **Two devices correct the same distance** → the last one sent wins. The factor comes from what is stored at that moment, so the streams stay in step.
- **`recordedDistance` lost or without its mark**, from another app → the figure reads as recorded or as added. Nothing breaks, and Restore isn't offered.
- **Repeated corrections add rounding** → each goes through the recorded total, so a sample is never more than a unit off. A test corrects ten times and restores.
- **Marks are public on a Public activity** → chosen, and the form's line says others can see it.
- **`manual-dive-details` and `manual-pool-swims` change the same editor**, and the first modifies the same visibility requirement → one at a time, and the second to be archived copies the requirement again.

## Migration Plan

The AppView ships with or before the clients, so it serves the marks. Stored activities need no rewrite: having no marks means nothing was typed. No table changes are expected.
