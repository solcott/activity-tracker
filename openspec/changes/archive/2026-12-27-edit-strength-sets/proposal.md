# Proposal

## Why

Sets can only come from a FIT file. A session logged by hand never gets a Sets picture or table, and an athlete can't fix a watch that counted the reps wrong or missed the weight. Sets are also always as visible as the activity, so sharing "Leg day, 52 min" means sharing every weight with it.

## What Changes

- Edit activity and Add activity gain a **Sets** strip on Strength, HIIT and Cardio activities, and on any activity that already has sets. It lists one row per exercise. A row opens a sheet with that exercise's sets: reps or a time, and an optional weight.
- **Add set** copies the last one. **Add exercise** searches the FIT exercise list already in the code, with the athlete's recent exercises first.
- Sets become their own detail, **Sets**, with a visibility per activity and a default in Settings. Until the athlete sets it, it follows the activity, so nothing existing changes.
- A set's start and time become optional, so a typed set doesn't claim a time nobody measured. Recorded times and rests stay when reps or weights are corrected.
- An activity whose sets were all typed can be trimmed, and a trim keeps those sets. Sets with recorded starts still prevent a trim.
- FIT export and import carry sets with no times.
- A combined activity's sets are edited on it, and later rebuilds keep the edit.

Out of scope: logging sets live in the gym, rest timers, routines, personal records, warm-up or effort marks, custom exercise names, and editing recorded times or rests.

## Capabilities

### New Capabilities
- `feed/set-editor`: adding, correcting and removing sets by hand in Edit activity and Add activity, on every platform.

### Modified Capabilities
- `feed/strength-sets`: a set's start and time are optional, and the page's table follows the Sets detail.
- `feed/detail-visibility`: Sets joins the detail categories.
- `feed/effort-pictures`: the sets summary has the Sets audience, and a hold has a block of its own.
- `feed/activity-trim`: only sets with a recorded start prevent a trim.
- `feed/activity-export`: a FIT file carries sets with no times.
- `feed/combined-activities`: a combined activity keeps the sets its athlete edited.

## Impact

- **Lexicons:** `feed.activityStreams#set` no longer requires `start` and `elapsed`, `#streamData` gains `setsEdited`, `feed.activityDetails` gains the three set summary fields, and `actor.activityDefaults#details` gains `sets`. No new permission.
- **Shared code:** `core/lexicon`, `core/activityfile`, `core/model`, `core/data-activity`, `app/common`, `feature/edit`, `feature/record`, `feature/settings`, `app/fixtures`, strings.
- **AppView:** serving sets by their own tier and bounding sets with no times. No migration.
- **iOS:** the native edit and manual entry forms, and the exercise sheet.
- **Existing data:** none rewritten. The app isn't in production, so older versions needn't read a set without times.
- **Docs:** `privacy-model.md` and the Edit activity surface brief.
