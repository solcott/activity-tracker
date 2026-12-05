# Proposal

## Why

When an import repeats an activity, the athlete has to choose what to do with it: Ignore, Import anyway or Combine (`feed/import-duplicates`). The redesigned batch (`record-import-redesign`) puts those choices up front, but each card shows only both dates and a one-line reason. To choose well, the athlete needs to see the two side by side: did they cover the same ground, which one is longer, and which has heart rate or power. This change was split out of the redesign because it's a new screen with its own data, not a layout.

## What Changes

- **A Compare screen** for one duplicate and the activity it repeats, opened from:
  - the batch's decision card (a Compare link);
  - the single-file import's duplicate notice;
  - the activity page's Add a recording preview.
- **What it shows:**
  - **Map:** both routes on one map, told apart by line style rather than by trail-sign or extra brand colours (DESIGN.md's colour rules).
  - **Figures:** time, distance, climb and averages side by side, values over labels, with each difference called out.
  - **Sources:** which device recorded each, and which streams each has (heart rate, power, cadence, altitude, temperature).
  - **The reason it's a duplicate:** exact copy, another device, recorded twice in the batch, or zone-shifted by N hours.
  - **For Combine:** which recording the combined activity starts from and what it takes from each, as `feed/combined-activities` defines.
- **The same three choices** (Ignore / Import anyway / Combine). Choosing one returns to the batch with it chosen.
- **Wide windows:** the comparison sits beside the batch in the side pane, as DESIGN.md's Wide windows describes, instead of opening over it.

## Capabilities

### New Capabilities
- `feed/duplicate-compare`: the Compare screen, what it compares, where it opens from, and how a choice made there returns.

### Modified Capabilities
- `feed/import-duplicates`: each duplicate offers Compare; a choice made in Compare is the duplicate's choice.

## Impact

- **Comparison content:** built in shared code (`ImportActivityTexts` or a new `-api` texts object), so Compose and SwiftUI draw the same thing.
- **The logged activity's data:** read from the AppView, or from the device for one still uploading; the import's comes from the parsed file.
- **The route map:** draws two routes (`RouteMap` and the Compose map) with a second line style.
- **The rest:** a page of the import screen in `feature/record` (`-api`, `-presenter`, `-ui`; a state of the import presenter rather than a screen of its own, design D2), its native iOS view, fixtures, screenshots and snapshots.

Depends on the batch layout from `record-import-redesign`.
