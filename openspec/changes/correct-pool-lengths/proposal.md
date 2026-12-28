# Proposal

## Why

Watches miscount pool swims: a missed turn joins two lengths into one, a pause mid-length splits one into two, and a drill reads as freestyle. A pool length set to 25 m in a 25 yd pool makes every figure wrong. The swimmer knows what they swam and can't fix it, so distance and pace stay wrong.

## What Changes

- Edit activity gains a **Lengths** strip on a pool swim with recorded lengths. The swimmer can:
  - split a length into two or more, for a missed turn;
  - merge a length with the next one;
  - remove a length that wasn't swum;
  - change a length's stroke, for one or several at once;
  - correct the pool length for the whole swim.
- Distance, pace, stroke counts, SWOLF and laps are worked out again from the lengths. The swim's start and total time don't change.
- The original lengths can be restored.
- On every platform, with native lists and sheets on iOS.

Out of scope: typing each length's time or stroke count; adding lengths to a swim recorded without any (`manual-pool-swims` covers typed swims); and open water swims.

## To settle in the design

- **Split and merge:** how the time and stroke count are shared between the parts, and whether a shared stroke count is shown as recorded.
- **Finding likely mistakes:** a length about twice as long as its neighbours is probably a missed turn. Decide whether to point those out, which would save scrolling through 80 rows on a phone.
- **Choosing several lengths** on a phone, a wide window and with a keyboard.
- **Removed lengths:** whether the time becomes a rest or stays swimming time.
- **The distance stream and laps:** both have to match the corrected lengths, as do best efforts, which count toward distance time goals.
- **A correction in both places:** a pool swim has no GPS, so `correct-recordings` would also offer its distance. Lengths should decide it when there are any.
- **Later rewrites:** a trim or a rebuilt combined activity must keep the corrected lengths, as with edited sets.
- **Where the original lengths are kept,** and whether other viewers see that they were edited.
- **Exports:** whether a rebuilt FIT file holds the corrected lengths.

A UI design round is due when the design and specs are written.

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
- **Lexicons:** probably a mark that the lengths were edited, stored with them, and somewhere for the originals.
- **AppView:** none expected beyond serving the new field at the lengths' own visibility.
