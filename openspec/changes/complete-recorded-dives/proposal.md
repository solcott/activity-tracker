# Proposal

## Why

A dive computer logs depth and time but often not the rest. Without a pressure transmitter there are no tank pressures, most files have no tank size or visibility, and a new computer starts its dive count at 1. Divers write these in a logbook, and can't add them to an imported dive.

## What Changes

- Edit activity offers the **Dive** strip from `manual-dive-details` on a recorded dive too.
- The diver can fill in what the file lacks: visibility, water type, lowest water temperature, the gases breathed, and each tank's size, gas and start and end pressure, including a tank the computer didn't know about.
- They can correct the settings a computer often has wrong: the dive number, the water type, and a tank's size and gas.
- Whatever the computer measured stays locked: depth, times, ascent rates, deco and recorded tank pressures.
- A corrected value can be put back to the computer's.
- On every platform, with the native form on iOS.

Out of scope: editing the depth profile, alerts or deco state; buddies, whose names the app doesn't publish; and renumbering several dives at once.

## To settle in the design

- **Gases:** the recorded deco state and oxygen exposure were worked out for the gas the computer was set to. Decide whether a corrected gas is safe to show beside them, or whether gases may only be added when there are none.
- **Water type:** the computer turned pressure into depth using it. Decide whether correcting it is only a label or isn't offered.
- **Air consumption:** whether SAC and RMV are worked out from typed pressures and tank sizes, and which wins when the file has its own.
- **Dive number:** the lexicon calls it the computer's own count. Decide whether a diver's number replaces it or sits beside it.
- **Dive site conditions:** a site's page takes visibility and temperature from its dives, so a typed value would count there. Confirm that it should.
- **Telling typed from recorded,** later and to other viewers, in the same way `correct-recordings` settles it.
- **Combined dives:** a rebuild must keep what was typed.
- **Exports:** whether a rebuilt UDDF or FIT file holds the typed values.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `feed/dive-editor` (added by `manual-dive-details`): which fields of a recorded dive can be filled in or corrected.
- `feed/dive-data`: a recorded dive's summary may hold typed values.
- `feed/combined-activities`: a rebuild keeps typed dive values.
- `feed/activity-export`: which values a rebuilt file holds.

## Impact

- **Needs:** `manual-dive-details` (the Dive strip) and `correct-recordings` (how a correction is marked and restored).
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `app/fixtures`, strings.
- **iOS:** the native edit form and the dive sheet.
- **Lexicons:** possibly a mark for typed values, and a wider description of `diveNumber`.
- **AppView:** dive site conditions take in typed values, if the design says so.
