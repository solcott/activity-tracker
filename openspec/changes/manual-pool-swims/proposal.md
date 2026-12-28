# Proposal

## Why

Swimmers count lengths, but a pool swim added by hand asks for a distance and can't say how long the pool is. The page's pool length and the figures that depend on it come only from FIT files.

## What Changes

- Add activity and Edit activity gain a **Pool** strip on a pool swim entered by hand: the pool length (25 m, 50 m, 25 yd or another) and the number of lengths.
- The two give the distance, which then isn't typed. An athlete who doesn't know the lengths can still type a distance alone.
- The pool length starts from the athlete's last pool swim.
- The swim's page shows the pool length and the number of lengths. With no length times, it shows no lengths table and no lengths picture.

Out of scope: the time, stroke or stroke count of each length, and correcting the lengths a watch recorded (a missed turn, a misread stroke). The second is worth its own change if it's asked for, much like the set editor.

## To settle in the design

- **Number of lengths:** the record's `lengthCount` was made for the lengths picture. Decide whether a typed count uses it, or is worked out from distance and pool length.
- **Rounding:** distance is stored in whole meters, and 25 yd is 22.86 m, so a typed count has to read back exactly.
- Whether picking a venue with a known pool fills in the length.
- What happens to the lengths when the sport changes to one without a pool.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `record/manual-entry` (added by `edit-manual-entries`): the pool strip, and distance worked out from lengths.
- `feed/swim-lengths`: a pool length may be typed, and a swim may have a count with no lengths behind it.
- `feed/activity-export`: a FIT file of a pool swim with no recorded lengths.

## Impact

- **Needs:** `edit-manual-entries`. Independent of `manual-dive-details`, but both edit the same forms, so run them one at a time.
- **Shared code:** `feature/record`, `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `app/fixtures`, strings.
- **iOS:** the native forms.
- **Lexicons:** none expected. `feed.activity` already has `poolLength` and `lengthCount`.
