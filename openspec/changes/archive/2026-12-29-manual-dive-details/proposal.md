# Proposal

## Why

A dive can be added by hand, but there is nowhere to enter its depth, gas or tank pressures. A diver without a dive computer, or with an old paper logbook, can log only a duration and a temperature.

## What Changes

- Add activity and Edit activity gain a **Dive** strip on a dive entered by hand: max and average depth, bottom time, lowest water temperature, visibility, water type and dive number, and each tank's gas, size and start and end pressure. Every field is optional.
- Units follow the form's: meters or feet, °C or °F, bar or psi.
- The dive's page, feed card and exports show typed figures as they show imported ones.
- No depth line is drawn, since nobody recorded one.

Out of scope: typing a depth profile, deco state and dive computer settings; a dive that came from a dive computer (`complete-recorded-dives`); and buddies, whose names the app doesn't publish.

## Settled in the design

- **Layout:** a Dive strip with the common figures, the rest under More dive figures, and each tank in a sheet of its own.
- **Privacy:** typed figures are as visible as the activity, as an imported dive's summary is.
- **Air use:** RMV is worked out from the tanks, average depth and time, shown in the form and saved.
- **Temperature:** a dive has one, its water temperature, in the Dive strip.
- **Gases** come from the tanks, with no field of their own.

## Capabilities

### New Capabilities
- `feed/dive-editor`: adding and correcting the figures of a dive entered by hand.

### Modified Capabilities
- `feed/dive-data`: a dive's summary may be typed, with no samples behind it.
- `feed/activity-export`: UDDF and FIT files of a dive with a summary and no depth profile.
- `record/manual-entry`: a dive's temperature is in the Dive strip, and distance and elevation gain are left out while empty.
- `feed/activity-visibility`: Edit activity's About it card offers Dive on a typed dive.

## Impact

- **Needs:** `edit-manual-entries` (the rule for what is a manual entry) and `manual-entry-sport-details` (the dive site in Add activity).
- **Shared code:** `feature/record`, `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `core/model` (unit conversions), `app/fixtures`, strings.
- **iOS:** the native forms and a dive sheet.
- **Lexicons:** no field changes. `feed.activity#dive` already holds these figures; its descriptions are reworded.
