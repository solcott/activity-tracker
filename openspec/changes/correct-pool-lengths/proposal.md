# Proposal

## Why

Watches miscount pool swims: a missed turn joins two lengths into one, a pause mid-length splits one into two, and a drill reads as freestyle. A pool length set to 25 m in a 25 yd pool makes every figure wrong. The swimmer knows what they swam and can't fix it, so distance and pace stay wrong.

## What Changes

- Edit activity gains a **Lengths** strip on a pool swim with recorded lengths. The swimmer can:
  - split a length into two or more, for a missed turn;
  - join a length with the next one;
  - remove a length that wasn't swum;
  - change a length's stroke, for one or several at once;
  - correct the pool length for the whole swim.
- Distance, pace, stroke counts, SWOLF and laps are worked out again from the lengths. The swim's start and total time don't change.
- The original lengths can be restored.
- On every platform, with native lists and sheets on iOS.

Out of scope: typing each length's time or stroke count; adding lengths to a swim recorded without any (`manual-pool-swims` covers typed swims); and open water swims.

## Settled in the design

Chosen Dec 29, 2026:
- The strip points out likely miscounts, each with a one-tap fix. The full list opens in a sheet.
- A removed length becomes a rest and leaves the moving time.

The rest is in design.md: a split shares time and strokes evenly, the recorded lengths are kept beside the corrected ones, everyone who sees the lengths sees that they were edited, and rebuilt files hold the corrected lengths.

## Capabilities

### New Capabilities
- `feed/length-editor`: correcting a recorded pool swim's lengths and pool length, what is worked out again from them, and restoring the originals.

### Modified Capabilities
- `feed/swim-lengths`: a swim's lengths and pool length may differ from its file's.
- `feed/activity-visibility`: Edit activity's About it card offers Lengths.
- `feed/activity-trim`: a trim keeps corrected lengths.
- `feed/combined-activities`: a rebuild keeps corrected lengths.
- `feed/activity-export`: which lengths a rebuilt file holds.

## Impact

- **Needs:** `manual-pool-swims` (the pool length field) and `correct-recordings` (how a correction is marked and restored). It follows the set editor's way of saving.
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `app/fixtures`, strings.
- **iOS:** the native edit form and a lengths editor.
- **Lexicons:** `recordedLengths` in the streams, `recordedPoolLength` on the activity, and a known value for `typedFigures`.
- **AppView:** none expected beyond serving the new field at the lengths' own visibility.
