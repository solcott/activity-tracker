# Zone bars in Training zones

## Why

The app has a seven-colour zone palette, and Training zones is the page about zones, yet it shows none of it until a sport is opened. An athlete can't see at a glance how their zones are split or which sports have their own.

## What Changes

- Each closed set of zones, the defaults and every sport with its own, shows a full-width band of colour blocks with each zone's number and its whole range ("116–142").
- The band shows the kind that sport is trained by: pace for running and swimming, power for riding and rowing, heart rate for the rest.
- Seven zones take two rows on a phone, and large text takes as many as it needs, so no range is cut off.
- A set whose zones can't be worked out yet says which threshold to enter.
- An open set is as it is today.

Out of scope: zone models, how zones are calculated, the zone forms, Threshold history and who sees the zones.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `ui/settings-layout`: what a closed set of zones shows on the Training zones page, shared and on iOS

## Impact

- **Shared:** `ZoneSummary` says which kind the band shows, and `ZoneTexts` a zone's range without its unit. The zones are already in the state.
- **Compose:** a new `ZoneBlocks` in `TrainingZonesUi`. **iOS:** the same in `TrainingZonesView`. `ZoneBarUi` stays in the open set and the forms.
- **Design:** a "Zone blocks" section in DESIGN.md. The Zone Palette Rule already covers settings.
- No lexicon, AppView, database or permission change.
