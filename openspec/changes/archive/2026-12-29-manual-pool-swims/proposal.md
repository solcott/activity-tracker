# Proposal

## Why

Swimmers count lengths, but a pool swim added by hand asks for a distance and can't say how long the pool is. The page's pool length and the figures that depend on it come only from FIT files.

## What Changes

- Add activity and Edit activity gain a **Pool** strip on a pool swim entered by hand: the pool length (25 m, 50 m, 25 yd or another) and the number of lengths.
- The two give the distance, which then isn't typed. An athlete who doesn't know the lengths can still type a distance alone.
- The pool length starts from the athlete's last swim at the venue they picked, the venue's own pool, or their last pool swim.
- A swim's page shows the pool length and the number of lengths, on imported swims too. With no length times, a typed one shows no lengths table and no lengths picture.

Out of scope: the time, stroke or stroke count of each length, and correcting the lengths a watch recorded (a missed turn, a misread stroke). The second is `correct-pool-lengths`.

## Settled in the design

- **Layout:** a Pool strip after Venue. While there are lengths, they give the distance, which can't be typed.
- **Number of lengths:** stored as typed in `lengthCount`, so it reads back exactly. Saving and visibility changes stop wiping a count with no recorded lengths behind it.
- **Starting pool:** the athlete's last swim at the picked venue, then the venue's pool, then their last pool swim. It is stored only once it is used.
- **A sport without a pool:** Add saves nothing of the strip. A saved entry keeps its figures, and the strip, until they are cleared.
- **Export:** none, as for other typed activities without samples.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `record/manual-entry` (added by `edit-manual-entries`): the pool strip, and distance worked out from lengths.
- `feed/swim-lengths`: a pool length may be typed, and a swim may have a count with no lengths behind it.

## Impact

- **Needs:** `edit-manual-entries`. Independent of `manual-dive-details`, but both edit the same forms, so run them one at a time.
- **Shared code:** `feature/record`, `feature/edit`, `app/common`, `core/data-activity`, `core/model` (the card summaries), `app/fixtures`, strings.
- **iOS:** the native forms.
- **Lexicons:** no field changes. `feed.activity` already has `poolLength` and `lengthCount`; the second's description is reworded.
