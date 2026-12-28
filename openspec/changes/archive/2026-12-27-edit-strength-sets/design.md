# Design

## Context

Sets live in the activity's streams (`feed.activityStreams#set`), as core data at the activity's own tier. Three summary fields on the record (`setPreview`, `setCount`, `setVolume`) draw the Sets picture. Nothing in the app writes a set except the FIT import.

- Edit activity rewrites the record alone. Fields placed by a category (gear, crag, ticks, venue) go through `ActivityMoves` instead: one queued operation that reads every place, then saves each part to its tier, every write before a removal.
- A streams record isn't rewritten by an edit today. Only combine and trim do that, and both refuse while other writes for the activity are queued.
- `FitExercises` holds the FIT profile's categories and exercise names. Twenty exercises have a label in `strings.xml`; the rest show their token made readable.

## Goals / Non-Goals

**Goals:**
- Correct a watch's sets, or type a session's, in one trip per exercise.
- Never invent a time, and never lose a recorded one.
- Hiding sets hides everything made from them.

**Non-Goals:**
- Live logging, rest timers, routines, records, warm-up or effort marks, custom exercise names.
- Editing recorded times or rests.
- Labels for the whole FIT catalogue. The readable token is good enough to search and show.

## Decisions

### 1. One sheet per exercise

The Sets strip in About it, closed, reads "8 sets · 4,900 kg" or "None". Open, it lists one row per exercise ("Squat", "3 × 10 · 90 kg"), then Add exercise. A row opens a sheet:

```
+------------------------------------+
| Cancel         Squat          Done |
|                                    |
| [ Reps | Time ]                    |
| Set     Reps      Weight, kg       |
|  1      10        80            x  |
|  2      10        90            x  |
|  3      10        90            x  |
| + Add set           Copies set 3   |
|                                    |
| Change exercise                    |
| Remove exercise                    |
+------------------------------------+
```

- A new exercise's sheet confirms with Add instead of Done. Cancel drops what was typed in the sheet.
- The strip's change is named "Sets" in the save bar.
- Wide windows show the sheet as a dialog, and Tab moves through reps and weight. A Time column shows there when sets have recorded times.
- iOS uses its own sheet with grouped rows, swipe to delete, and Remove exercise in a group of its own.
- A form row keeps its control trailing, as elsewhere.

Alternatives: editing in the strip (folds inside an already open strip, and a 20-set form), and typed shorthand such as "10 @ 80, 90" (has to be learned, slow on a phone).

**Change exercise** wasn't in the mockups. Without it, fixing a watch that took a squat for a deadlift means removing the exercise and losing its recorded times.

### 2. Rows group like the picture; order stays as recorded

Rows group sets by `exercise`, else `category`, in the order first done, as `EffortPictures` does. Sets with neither share one row, "Exercise". The editor holds the flat list, rests included, and each row knows its sets' places in it:

- An edit changes a set where it is, so a circuit keeps its rounds.
- An added set goes right after that exercise's last set.
- A new exercise goes at the end.
- Rests stay where they are. When no active set is left, they go too.

Alternative: store sets per exercise. It would lose a circuit's order, which the page's table shows.

### 3. `start` and `elapsed` become optional

A typed set has neither. A typed hold has `elapsed` and no `start`. A recorded set has both. So `start` alone says a set has a place in the recording, and trim, combine and export ask only that.

A set with an `elapsed` and no `reps` opens on Time. Choosing Time on a recorded set drops its reps and keeps its recorded time.

Loosening a required field would break an older reader. The app isn't in production, so there's none to protect. Alternatives: writing 0 for both (a false claim every reader must know to ignore), or spreading sets over the session (invented data).

### 4. Untouched numbers keep their stored grams

Weights are stored in grams and typed in kg or lb. Only a field the athlete changed is converted. Otherwise opening a 60 kg set in pounds and tapping Done would store 60,010 g.

### 5. Sets is a detail category

`DetailCategory.SETS` takes the `sets` channel and the three summary fields out of core. The fields join `feed.activityDetails`, so a narrower Sets keeps its picture for the viewers it admits. Unset, it follows the activity, like every category but Gear.

- `CardPreviewData.withoutCore` then drops only the lengths' summaries.
- `ActivityStreamData.overlaid` returns the narrower part alone when the wider has no samples. A manual entry has no samples, so it must merge the rest as usual.
- Combining already takes the narrowest tier any member has, per category.

### 6. A set edit is part of the queued move

`MovePayload` gains `sets`: the whole list after the edit. This settles how an edit waits its turn.

- The outbox sends an activity's operations in order, so a set edit follows anything queued before it. Nothing is refused offline.
- When it's sent, `ActivityMoves.apply` puts the list in the stored streams (new ones for a manual entry), works out the summaries again and saves both by tier. `ActivityPlaces.save` takes the changed streams as it takes a changed record.
- `laidOver` adds the queued summaries to a title rewrite sent after the move, so the rewrite doesn't put the old ones back.
- Trim and combine already wait for queued moves.
- The athlete's page shows the edit at once through `feed.localStreams` and `feed.rewrites`.
- The editor opens from the last queued edit when there is one, as gear does, so a second offline edit starts from the first.
- When the streams can't be read, the strip says so and can't be opened. An edit from an empty list would erase the stored sets.

Two devices editing the same activity: the last one sent wins, for the whole list.

Alternative: refuse while anything is queued, as trim does. A trim needs the whole track from the PDS; a set edit doesn't.

### 7. A combined activity's sets are edited on it

Its title, ticks, crag and venue are already its own, and its members are never rewritten. Sets differ in one way: a rebuild takes them from the members' ranking, so it must know whether the athlete edited them. `#streamData` gains `setsEdited`, written beside the sets at their tier, so a viewer who can't see the sets can't tell they were edited.

- With it, a rebuild keeps the combined activity's sets, moving recorded starts when an earlier member changes the activity's start.
- Removing every set stores an empty list with the flag, so a rebuild doesn't bring them back.
- Without it, a rebuild works as today.

Alternatives: a flag on `#combined` (public even when the sets aren't), or editing the member (the member would no longer be what the device recorded).

### 8. FIT: a set with no start is written at the activity's start

FIT's set message has no required times, but Garmin Connect refuses the whole file when a set lacks a start time or a duration (tried on 2026-12-27: a duration alone, a timestamp with a duration of 0, and a start with no duration were each refused; every set at the workout's start with a duration of 0 was accepted, with no recording needed). So export gives a set with no `start` the activity's start as both its `start_time` and `timestamp`, and a set with no `elapsed` a `duration` of 0. A hold keeps its real duration.

Import reads a set that starts and ends at the activity's start as one with no start, and its duration as a hold's when it is over 0. A recorded set's timestamp is its duration after its start, so it isn't taken for a typed one. A set message with none of the start, timestamp or duration is still kept as an untimed set, and one with only a duration as a hold. A file with a timestamp and a duration still has its start worked out.

Alternatives: leaving the times out (the first choice, refused by Garmin Connect); spreading the sets over the workout with estimated times, which would show as recorded wherever the file is read; stamping them with the activity's end, which would import back as sets done in the last second.

### 9. The exercise list

`core/activityfile` exposes the catalogue as a small public list of category and exercise tokens; `core/model` already exports that module. No library or download is needed.

- **Recent** comes from the sets summaries of the athlete's own activities already on the device. Nothing new is stored.
- FIT lists many exercises twice, plain and weighted ("weighted_sit_up"). The list shows the plain one, since the weight field says the rest. A recorded weighted token still shows and is kept.
- Search also finds categories, so a missing exercise can be logged as "Carry".

### 10. Limits

An activity holds at most 500 sets, rests included, which is what the AppView serves. Typed reps are 1 to 9,999, a hold is up to 24 hours, and a weight is up to 2,000 kg. A recorded value outside them is kept until changed.

## Risks / Trade-offs

- **A category moves out of core** → an activity from before categories could widen or lose its sets. Tests cover an unsplit activity, sets narrower than the activity, and a move cut short.
- **`elapsed` is read as a number in several places** → making it nullable turns each into a compile error, so none is missed in Kotlin. Swift reads the shared table texts.
- **Another app may refuse a FIT set without a timestamp** → Garmin Connect did, so decision 8 was reopened: every exported set has a start time, a timestamp and a duration.
- **English readable tokens** ("3 way calf raise") → accepted, as on the page today.
- **Last edit wins across devices** → accepted, as with ticks and gear.

## Migration Plan

Deploy the AppView first, then the clients. No database migration and no rewrite of stored activities: an existing activity's sets stay where they are, at the activity's tier, which is what an unset Sets means. Rolling back leaves typed sets that an older client can't read, which only this app's own test accounts would see.
