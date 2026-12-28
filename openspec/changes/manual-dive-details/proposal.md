# Proposal

## Why

A dive can be added by hand, but there is nowhere to enter its depth, gas or tank pressures. A diver without a dive computer, or with an old paper logbook, can log only a duration and a temperature.

## What Changes

- Add activity and Edit activity gain a **Dive** strip on a dive entered by hand: max and average depth, bottom time, lowest water temperature, visibility, water type, the gases breathed, each tank's size and its start and end pressure, and the dive number. Every field is optional.
- Units follow the form's: meters or feet, °C or °F, bar or psi.
- The dive's page, feed card and exports show typed figures as they show imported ones.
- No depth line is drawn, since nobody recorded one.

Out of scope: typing a depth profile, deco state and dive computer settings; a dive that came from a dive computer (`complete-recorded-dives`); and buddies, whose names the app doesn't publish.

## To settle in the design

- **Privacy:** a dive's summary is core data today, as visible as the activity, while its charts are in the Dive category. Decide whether typed figures follow that rule.
- **Air consumption:** whether to work out SAC and RMV from the typed pressures, tank size, average depth and time, and how to show that they are worked out.
- **Temperature:** the form already has one. Decide whether a dive's water temperature replaces it.
- Limits for each figure, and which few fields show first.

A UI design round is due when the design and specs are written.

## Capabilities

### New Capabilities
- `feed/dive-editor`: adding and correcting the figures of a dive entered by hand.

### Modified Capabilities
- `feed/dive-data`: a dive's summary may be typed, with no samples behind it.
- `feed/activity-export`: UDDF and FIT files of a dive with a summary and no depth profile.

## Impact

- **Needs:** `edit-manual-entries` (the rule for what is a manual entry) and `manual-entry-sport-details` (the dive site in Add activity).
- **Shared code:** `feature/record`, `feature/edit`, `app/common`, `core/data-activity`, `core/activityfile` (export), `core/model` (unit conversions), `app/fixtures`, strings.
- **iOS:** the native forms and a dive sheet.
- **Lexicons:** none expected. `feed.activity#dive` already holds these figures.
