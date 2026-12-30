# Proposal

## Why

A dive computer logs depth and time but often not the rest. Without a pressure transmitter there are no tank pressures, most files have no tank size or visibility, and a new computer starts its dive count at 1. Divers write these in a logbook, and can't add them to an imported dive.

## What Changes

- Edit activity offers the **Dive** strip from `manual-dive-details` on a recorded dive too.
- The diver can fill in what the file lacks: visibility, water type, lowest water temperature, the gases breathed, and each tank's size, gas and start and end pressure, including a tank the computer didn't know about.
- They can correct what a file often has wrong: the dive number, the visibility, and a tank's size and gas.
- Whatever the computer measured stays locked: depth, times, ascent rates, deco, and recorded water type, water temperature and tank pressures.
- A corrected value can be put back to the computer's.
- On every platform, with the native form on iOS.

Out of scope: editing the depth profile, alerts or deco state; buddies, whose names the app doesn't publish; and renumbering several dives at once.

## Settled in the design

Chosen Dec 29, 2026:
- The strip shows only what can be filled in or corrected. One line says what the computer recorded.
- A recorded gas can be corrected. The page says so, and that the deco and oxygen figures are for the gas the computer was set to.

The rest is in design.md: a recorded water type stays, since the computer's depths came from it; a computer's own air use wins unless its tank size was corrected; the diver's number replaces the computer's, which can be restored; a typed visibility or temperature counts at the dive site; and rebuilt files hold the typed values.

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `feed/dive-editor` (added by `manual-dive-details`): which fields of a recorded dive can be filled in or corrected.
- `feed/dive-data`: a recorded dive's summary may hold typed values.
- `feed/activity-visibility`: Edit activity's About it card offers Dive on a recorded dive.
- `feed/combined-activities`: a rebuild keeps typed dive values.
- `feed/activity-export`: which values a rebuilt file holds.

## Impact

- **Needs:** `manual-dive-details` (the Dive strip) and `correct-recordings` (how a correction is marked and restored).
- **Shared code:** `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `app/fixtures`, strings.
- **iOS:** the native edit form and the dive sheet.
- **Lexicons:** the recorded values and a list of typed ones, on the dive and on each tank.
- **AppView:** a dive's site visit follows a change of its visibility, water temperature or depth.
