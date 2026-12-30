# Design

## Context

See proposal.md for why. What shapes the approach:

- Streams, laps, lengths, sets, gas switches and segment tracks count seconds from the activity's start. Only the full track (`feed.activityTrack`, a GPX in `self`) and the original file hold clock times.
- The exact start is in the Start time category. When that is hidden, the activity record holds only the local day's midnight. `utcOffset` is core.
- Manual entries already move: `EntryEditor` has the date and start pickers, `FiguresChange.startedAt` carries the change, and `ActivityMoves` applies it as the queued move is sent.
- The AppView matches an activity again when its exact start changes (`MatchInputs`), but not when only its UTC offset does, though effort dates use the offset.
- `correct-recordings` sets the pattern: a replaced value is kept in a `recorded…` field beside it, in the same category, and the page has one line that names edits.

## Goals / Non-Goals

**Goals:**
- The recorded start is never lost, and Restore is exact.
- A move sent twice, or sent after a trim on another device, still ends in the right place.
- A typed time can't produce a race result.

**Non-Goals:**
- Clocks that ran fast or slow, and moving several activities at once. Dives from one logbook are moved one by one; a batch move is a change of its own if that proves too slow.
- Moving a combined activity itself. Its members are moved.
- Suggesting a correction, for example for a ride dated 2000.

## Decisions

### 1. The When strip

Chosen Dec 29, 2026 from three layouts (`.impeccable/mocks/decision/shift-time-options.html`).

A recording gets the strip manual entries have. Open, it holds:

1. Date and Start.
2. Once changed: "Recorded Fri, Dec 26 · 12:10 AM" and Restore.
3. Time zone.
4. "Move by hours instead", which swaps Date and Start for Earlier or Later, hours (0 to 99) and minutes. "Pick the time instead" swaps back.
5. One quiet line: "Moves the whole ride 7 hours later. Its length, laps and charts stay the same." It adds that race results leave it out, and that others who see the start time see it was edited.

Alternatives: the amount first (a clock that reset to 2000 is 26 years off), and a page like Trim (a save of its own for one value).

A manual entry's strip doesn't change: it has no recorded time, and no zone field.

### 2. Picking keeps the seconds

The start picker works in minutes. On a recording the recorded seconds are kept, so picking a time 7 hours later is the same as moving by 7 hours, and picking the recorded minute again restores it exactly.

### 3. The time zone asks which was right

A wrong zone means one of two things. A watch that didn't update has the right moment and the wrong clock. A dive log placed in the wrong zone has the right clock and the wrong moment. Nothing stored says which, so after a pick that changes the offset the strip shows two radios with their results: "Same moment, 1:00 AM" (chosen at first) and "Same clock time, 9:00 AM".

The field is the import screen's zone search (`SearchableMenuField` and its options), moved from `feature/record` to `app/common`. Only an offset is stored, so before a pick the field reads "UTC−7", or "Not recorded" when there is none.

A new date can cross a daylight saving change, and an offset alone doesn't say. If the stored offset is the device zone's on the recorded date, the device zone's rules are used for the new date. Otherwise the offset stays, and the athlete can pick a zone.

### 4. One new field, `recordedStart`

An object on `feed.activity` and `feed.activityDetails`, in the Start time category:

- `at`: when the device said it started.
- `utcOffset`: the recorded offset, absent when there was none.

It is there only while the start or the offset is corrected. `at` equal to `startedAt` means only the zone was. `at` is absent only on a combined activity (decision 8).

An object rather than two fields, because "corrected, and none was recorded" has to be told from "not corrected" for the offset.

It joins `DetailCategory.SUMMARY_FIELDS` under Start time, so hiding the start hides the mark. The corrected offset itself stays core, as today.

Everyone shown the start time sees the mark, chosen Dec 29, 2026. Alternative: keep the recorded start in `self`. Others would then take a typed time for a recorded one.

### 5. Saving stores how far, not where to

`FiguresChange` gains the shift from the recorded start in milliseconds, and the offset. As the move is sent:

1. The recorded start is the stored `recordedStart`, or the stored start when there is none.
2. The new start is that plus the shift.
3. With no shift and the recorded offset, `recordedStart` is removed.

Applying it twice gives the same result, and a trim that moved the recorded start meanwhile is kept. Storing the target time would undo such a trim; storing a shift from the current start would apply twice.

The record and details are the only things written. Streams, blobs and tracks aren't touched.

### 6. The full track stays on the recorded clock

The track isn't rewritten, so the move needs no download and can't leave a track half moved. Its points are read on the activity's clock instead: `startedAt − recordedStart.at` is added to each point in one place, and every reader gets the track from there. The readers that compare the two are export, trim, combine, combine suggestions, re-trimming routes and the shared record.

A trim writes its shorter track back on the recorded clock. A combined activity's own track is built from its members after that step, so it is already right, and an absent `at` means nothing is added.

Alternative: rewrite the GPX with new times. That is a large upload for each correction, and a retry after a partial save couldn't tell whether the track had moved.

### 7. What the AppView does

- **Efforts, segments, group pairs, club event links, highlights:** already worked out again when the exact start changes. `MatchInputs` adds the UTC offset, for a zone corrected alone.
- **Week, goals, gear use, club stats, profile order:** read from the activity's own row, which is replaced.
- **Feed place:** `FeedPosition` as today. It never rises above when it was posted.
- **Races:** `finishesOf` leaves out an activity whose `recordedStart.at` differs from its start or is absent, from either the record or its details, whatever tier. It also leaves out a combined activity with such a member. The same rule applies to `activityView.viewer.races`. It is read when the board is, so a restore counts at once.
- **The race effort mark** on segment boards follows the corrected start. It says an effort was on a closed course, which is no reward.
- **The athlete's notice:** `raceViewerState` says, to them alone, that a finish was left out for its moved start.
- **`getAuthorActivitiesByStart`:** also returns the caller's own activities by recorded start, and nobody else's.
- **Shared activities (`FormyIndex`):** pairs at either start, so another app's copy doesn't reappear.

Period leaderboards, Mayors and personal records count a moved activity on its new date, chosen Dec 29, 2026. Manual dates were never possible there, since an effort needs a track, but a wrong week costs little and an honest correction is the common case. Races name a winner, so they don't accept one.

### 8. Combined activities

- Moving a member changes it and rebuilds the combined activity, both or neither, with a connection, as for other corrections. This is how two devices with different clocks are lined up.
- The combined activity carries an empty `recordedStart` while any member's moment was moved: "Time edited", with nothing to restore. Zones alone don't count.
- A member's Start time tier may be narrower than the combined activity's record. The combined Start time is already the narrowest of its members', so the mark follows it.

### 9. Import, copies and exports

- An import is compared with the corrected start as today. The recorded start is used only for an exact copy: start and length within a second, distance within 0.5%, same device. Overlap there means nothing, since the activity didn't happen then.
- An invite's copy takes the corrected start and no mark. A copy accepted earlier doesn't move.
- Rebuilt files hold the corrected time, and Export says so. Imported back, they read as recorded.

### 10. Limits

The activity must end by now, and start no earlier than January 1, 1970, as for manual entries. There is no largest shift: a clock that lost power starts again at 2000 or 1970. Restore skips the limits, since the device's time may itself be in the future.

### 11. Settled while building

- **`StartCorrection` carries the recorded offset** beside the shift and the new one, so applying it needs nothing but the record.
- **`getAuthorActivitiesByStart` takes `recorded: true`** for the search by recorded start, a query of its own, so other callers' answers don't change.
- **`RecordedTrack` is the one place** that puts the full track on the activity's clock.
- **`activity_moves`** says which activities were moved, worked out from every tier. It only decides race finishes, and is served to no one but the athlete, as `movedFinish`.
- **Visits an athlete picked** follow the corrected day.
- **When is offered on a recording even when its figures can't be read**, or none of them can be typed. The start needs only the record.
- **The Figures strip's note says "duration"**, not "time", stays as recorded, since the time can now be corrected beside it.
- **A shift past 99 hours is said in days**, as for a clock that started again at 2000.

## Risks / Trade-offs

- **A typed date can win this week's leaderboard or a Mayor** → accepted. The page says the time was edited.
- **Someone whose computer was wrong on race day gets no result** → they are told why. An organizer's own timing is outside the app.
- **An app that doesn't write the mark** could date a ride into a race → true today of any record, and outside this change.
- **Earlier public records are remembered** by anyone who followed the repo, wrong time included → the same as every edit.
- **A reader that misses the track's clock** draws a track hours away from its charts → one function, one place to read a track, and a test for each reader.
- **The zone question is one more choice** → it shows only after a pick that changes the offset, with both results spelled out.

## Migration Plan

The AppView ships with or before the clients. Stored activities need no rewrite: without `recordedStart` nothing was corrected. The AppView may need a column for the recorded start, in the next free migration.
