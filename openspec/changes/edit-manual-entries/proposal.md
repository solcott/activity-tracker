# Proposal

## Why

An activity entered by hand is always saved as ending now, and its distance, duration and temperature can't be changed afterwards. Yesterday's run lands on today, sometimes in the wrong week of the athlete's goals; a typo can only be fixed by deleting the activity with its likes and comments; and a recording imported later isn't recognized as the same activity, because duplicates are found by overlapping times.

The athlete typed the whole activity, so there is no recording to protect: every figure of it should be theirs to set and to correct.

## What Changes

- **Add activity** gains the date and start time, starting from what it saves today (ending now), and a duration in hours, minutes and seconds instead of decimal minutes.
- It also gains elevation gain, and under More: average and max heart rate, average power and calories. All are optional.
- **Edit activity**, for a manual entry, offers the same figures: date, start time, duration, distance, elevation gain, temperature, heart rate, power and calories. Clearing an optional one removes it.
- Pace and speed are always worked out from distance and time, never typed.
- A manual entry is an activity with no recorded samples, no track and no source file. One with typed sets is still a manual entry. Every other activity keeps its figures locked.
- Each figure is stored in its existing detail category, so a typed heart rate is as private as a recorded one, and a changed start time respects a hidden Start time.
- A moved activity moves in the athlete's profile, week, goals and club totals. It keeps its likes, comments and address, and an edit never puts it in a feed above when it was posted.
- On every platform, with the native form on iOS.

Out of scope, each in its own change: crag, routes, venue and dive site in Add activity (`manual-entry-sport-details`), dive figures (`manual-dive-details`), pool swims (`manual-pool-swims`), and correcting recordings (`correct-recordings-without-gps`). Also out: laps, and typed race times counting toward distance time goals.

## Decided

Settled on December 27, 2026, with the open card layout chosen from three:

- **Trim** is no longer offered on an activity with no samples and no track. Editing its times does more, and a trim left a typed distance unchanged, which made the pace too fast.
- **An entry inside a combined activity:** editing it rebuilds the combined activity.
- **A combined activity's own figures** aren't edited, even when all its members are manual entries. They are worked out from the members.
- **A copy from an invite** with no samples and no track is a manual entry like any other.
- **"Entered by hand"** isn't shown to other viewers in this change. It would need a new public field.
- **Time zone:** a new entry uses the device's zone, by that date's rules. An edit keeps the entry's own offset.

## Capabilities

### New Capabilities
- `record/manual-entry`: what a manual entry is, the figures Add activity and Edit activity offer for one, their limits, and what follows when they change.

### Modified Capabilities
- `feed/activity-visibility`: the native manual entry form's fields, and the When and Figures strips in Edit activity's About it card.
- `feed/activity-trim`: an activity with no samples and no track isn't trimmed.
- `feed/combined-activities`: editing a member that is a manual entry rebuilds it.

## Impact

- **Shared code:** `feature/record`, `feature/edit`, `app/common` (one figures form for both), `core/data-activity` (the edit, and telling a manual entry apart, which `FormyMirror.sourceOf` already does from the source file and track), `feature/trim` (its clock-time mode goes), `ui/designsystem` (a time picker, the app's first), `app/fixtures`, strings.
- **iOS:** `ManualActivityView`, `EditActivityView` and their shared form sections.
- **AppView:** no new query. Verify that a rewritten start, duration or distance updates goals, club stats, gear use and profile order.
- **Lexicons:** none.
- **for-my mirror:** a shared activity's copy follows the edit, as for a title.
- **Existing data:** none rewritten. Entries already saved become editable.
