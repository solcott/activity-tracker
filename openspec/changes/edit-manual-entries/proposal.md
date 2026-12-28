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
- A moved activity moves in the athlete's profile, week, goals and club totals. It keeps its likes, comments and address, and an edit never brings it back to the top of a feed.
- On every platform, with the native form on iOS.

Out of scope, each in its own change: crag, routes, venue and dive site in Add activity (`manual-entry-sport-details`), dive figures (`manual-dive-details`), pool swims (`manual-pool-swims`), and correcting recordings (`correct-recordings-without-gps`). Also out: laps, and typed race times counting toward distance time goals.

## To settle in the design

- **Trim:** whether manual entries stop offering it. Editing the times does more, and a trim leaves a typed distance unchanged, which makes the pace too fast. Recommended: stop offering it.
- **A manual entry inside a combined activity:** whether an edit rebuilds the combined activity, or is refused with the reason.
- **A combined activity made only of manual entries:** whether its own figures can be edited, or only its members'.
- **A copy from an invite (`copyOf`) with no samples or track:** whether it counts as a manual entry. Its figures came from someone else's activity.
- **"Entered by hand" on the page:** the owner's app can work it out, but other viewers can't tell a manual entry from a recording whose data is hidden from them. Showing it to them needs a new public field on the record. Decide whether it's worth one.
- **Time zone:** an entry dated on a trip uses the device's current offset today. Decide whether the form offers another.
- **A start in the future,** and the limits for each figure.

A UI design round for both forms is due when the design and specs are written.

## Capabilities

### New Capabilities
- `record/manual-entry`: what a manual entry is, the figures Add activity and Edit activity offer for one, their limits, and what follows when they change.

### Modified Capabilities
- `feed/activity-visibility`: the native manual entry form's fields, and a figures strip in Edit activity's About it card.
- `feed/activity-trim`: whether a manual entry can be trimmed.
- `feed/combined-activities`: what an edit to a member that is a manual entry does.

## Impact

- **Shared code:** `feature/record`, `feature/edit`, `app/common` (one figures form for both), `core/data-activity` (the edit, and telling a manual entry apart, which `FormyMirror.sourceOf` already does from the source file and track), `app/fixtures`, strings.
- **iOS:** `ManualActivityView`, `EditActivityView` and their shared form sections.
- **AppView:** no new query. Verify that a rewritten start, duration or distance updates goals, club stats, gear use and profile order.
- **Lexicons:** none, unless "Entered by hand" is shown to other viewers.
- **for-my mirror:** a shared activity's copy follows the edit, as for a title.
- **Existing data:** none rewritten. Entries already saved become editable.
