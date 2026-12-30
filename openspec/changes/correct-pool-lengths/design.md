# Design

## Context

See proposal.md for why. What shapes the approach:

- A length in the streams (`feed.activityStreams#length`) has a start, a time in whole seconds, a stroke, a stroke count and whether it was a rest. Lengths are core: they are stored at the activity's own tier.
- The record holds what is worked out from them: `lengthCount`, `lengthTimes`, `lengthRests`, and `poolLength` beside them. `CardPreviewData` builds the first three.
- A pool swim's distance chart is the device's own series. It measures nothing between the walls.
- `movingTime` is the file's timer time, which on most watches includes the rests at the wall.
- `correct-recordings` sets the pattern: a replaced value is kept in a `recorded…` field, `typedFigures` names what was typed, and the page has one line that says so. It never offers distance on a swim with recorded lengths.
- `ActivityMoves` applies a change as the queued move is sent, reading what is stored first.

## Goals / Non-Goals

**Goals:**
- The recorded lengths are never lost, and restoring them is exact.
- Table, picture, laps, charts and totals always agree with the lengths.
- The common mistakes are fixed without scrolling through the whole list.

**Non-Goals:**
- Typing a length's time or stroke count, or adding a length the watch has no time for.
- Turning a recorded rest into a length.
- Finding a wrong stroke or a wrong pool. Only miscounted turns are pointed out.

## Decisions

### 1. The Lengths strip

Chosen Dec 29, 2026 from three layouts (`.impeccable/mocks/decision/correct-lengths-options.html`).

The strip comes after Venue, where a typed swim has Pool. Closed, it reads "62 × 25 m · 2 to check". Open, it holds:

1. The pool, with the Pool strip's own radios and Other.
2. **Check these:** each likely mistake with its fix as one button (decision 2). At most three show; a fourth and later are marked in the list. Left out when there are none.
3. **All 62 lengths**, which opens the sheet.
4. What it comes to: "62 × 25 m = 1,550 m".
5. Once changed: "Recorded 60 × 25 m" and Restore, which puts back the lengths and the pool together.

The sheet lists every length and rest, with number, stroke, time and strokes. A tapped length shows Split in 2, Join with the next, Remove, and its stroke. Done keeps the changes and Cancel drops them.

**Select several** turns rows into checkboxes, with one action, Change stroke. With a keyboard, arrows move, Space selects and Shift extends. On iOS it is the list's edit mode.

Alternatives: every length in the form (60 to 100 rows), and a page with the picture (bars too narrow to tap on a phone, and a save of its own).

### 2. What counts as a likely mistake

A pure rule in `core/model`. A length is compared with the median time of up to three swum lengths of its stroke on each side, itself left out. It needs at least three to compare with, and a rest ends the search on that side only when enough have been found. When its own set has fewer than three, those there are must agree with the wider comparison too, or the end of a fast set beside a slow one looks like an extra turn. The two halves of an extra turn are left out of every other comparison, since they say nothing of how long a length takes.

- **Missed turn:** 1.7 to 2.4 times the median offers Split in 2; 2.6 to 3.4 times offers Split in 3. When both have stroke counts, the length's must also be at least 1.5 times theirs, so a slow length isn't taken for two.
- **Extra turn:** two lengths side by side with no rest between, each under 0.7 of the median and together 0.8 to 1.25 of it, offer Join.

Nothing is changed unasked. A swimmer who leaves a suggestion alone sees it again only in Edit.

The bounds are first values. Task 2.2 tries them on real swims in the fixtures before they are fixed.

### 3. How time and strokes are shared

- **Split** into 2, 3 or 4: the time and the stroke count are shared evenly, and the earlier parts take what is left over. Not offered when a part would be under a second.
- **Join**, only with the next swum length and no rest between: from the first's start to the second's end, strokes added, and the stroke of the longer one.
- **Remove:** the length becomes a rest with the same start and time. At least one length must stay.
- **Put back**, on a removed length: the recorded one returns.

Splits keep the total of both figures true. The sheet says a split length's time and strokes are shared evenly. The table on the page doesn't mark each row, since the page's line already says lengths were edited.

### 4. What is worked out again

| Figure | Rule |
|---|---|
| Number, times, rests, picture | From the corrected lengths, as at import |
| Distance | Number × pool, only when one of them changed |
| Moving time | Less the time of removed lengths |
| Stroke total | Less the strokes of removed lengths |
| Distance per stroke | Distance over the stroke total |
| Average speed and pace | Distance over moving time |
| Distance and speed charts, max speed | From the lengths: steady between walls, flat while resting |
| Laps | Distance is the lengths that start in the lap × pool; moving time and speed follow |
| Best efforts | From the new distance chart |

Start, elapsed time, heart rate, cadence and calories stay as recorded.

A removed length's time becomes rest, chosen Dec 29, 2026. It leaves the moving time even where the watch counted its own rests as moving, so pace always covers less time after a removal. The alternative, adding it to the length before, makes that length and the average read slower.

Changing only a stroke leaves the distance alone. Some watches add drill distance that no length holds, and a stroke fix shouldn't drop it. When the number or the pool changes, that extra is dropped, and the strip shows the new total before Save.

### 5. Where the recorded values are kept

- `recordedLengths` in the streams, beside `lengths`: the whole recorded list, there only while it differs.
- `recordedPoolLength` on the activity, there only while the pool is corrected.
- `recordedDistance` on the activity, as for other corrected distances.
- `lengths` as a new known value of `typedFigures`, there while either list or pool is corrected.

A whole list, not a list of edits: it is a few kilobytes, restoring is a copy, and a reader needs no replay. The recorded distance chart isn't kept. After a correction or a restore the chart is worked out from the lengths, which is all a pool swim measures.

`recordedLengths` is core, like `lengths`. On an older activity whose lengths are stored narrower than its record, `typedFigures` drops `lengths`, as `CardPreviewData.withoutCore` drops the summaries. `recordedPoolLength` and `recordedDistance` stay beside the pool and distance they are of, which are on that record too. A recorded value of 0 says the device recorded none.

### 6. The page says so

The line under the stats gains "Lengths edited, recorded as 1,500 m.", or "Lengths edited." when the distance is as recorded. Everyone given the lengths sees it, as with a corrected distance. Feed cards say nothing. An invite's copy takes the corrected values and no mark.

### 7. Saving

`FiguresChange` gains a `LengthsChange`: the new list, the new pool, and the recorded list it was made from. As the move is sent:

1. The stored `recordedLengths`, or `lengths` when there is none, is what was recorded.
2. If that isn't the list the change was made from, a trim or another device's import got there first. The lengths part is dropped, the rest of the edit is sent, and the uploads page says the lengths weren't saved.
3. Otherwise the new list and pool are laid over it and decision 4 is worked out from what was recorded, never from an earlier correction.

So sending twice gives the same result. Streams and record are written as `correct-recordings` does, and the charts show at once.

A change equal to what was recorded removes every mark.

Lengths that can't be read aren't edited: the strip says they couldn't be loaded and doesn't open.

### 8. Trims and combined activities

- **Trim:** both lists are cut to the kept range by today's rule, a length wholly within it stays. If they are then equal, the marks go. `recordedDistance` is the recorded lengths left × the recorded pool, not a share. A recorded length that a trim cuts between its two halves is gone from the recorded list, as it would be from an uncorrected swim.
- **Combined:** the strip is offered on the members, not on the combined activity. Saving changes the member and rebuilds the combined activity, both or neither, as for other corrections. The combined activity takes the corrected lengths and pool, carries `lengths` in `typedFigures`, and holds no recorded list.

Editing a combined swim's lengths itself, as its sets can be, would need a second copy of the recorded list that no member holds.

### 9. Import and export

- Duplicates are already compared by the recorded distance.
- A rebuilt FIT file holds the corrected lengths, pool, laps and totals, and Export says so with the sentence it has for typed figures. Imported back, they read as recorded.

### 10. AppView

It serves `recordedLengths` with the lengths, cut to the same 2,000, and `recordedPoolLength` with the activity. Goals, weeks and club stats read the record and need no change.

## Risks / Trade-offs

- **[A suggestion is wrong for a swim with odd sets]** → it only offers, uses lengths of the same stroke, and needs a full fix to change anything.
- **[A long swim makes the sheet slow]** → a lazy list, tested with 400 lengths.
- **[Distance drops by more than the edit, where drills had no lengths]** → the strip shows the new total before Save, and Restore is exact.
- **[Another app reads the lengths and not the mark]** → `typedFigures` and the field descriptions say so.

## Migration Plan

New optional fields, one release. No backfill: a swim imported before is corrected like any other.
