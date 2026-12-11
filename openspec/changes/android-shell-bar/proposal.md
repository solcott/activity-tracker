# Proposal

## Why

Android's shell is Material's bottom bar under 600dp and its rail above: correct, and plain. The chosen direction (`.impeccable/surfaces/app-shells-dusk-dock.md`, mocks `shell-e-final.html` and `shell-e-dark.html`) gives phones F's attached dusk bar, whose top edge is the athlete's week, with the violet Add above it, and tablets D's attached dusk rail with Add at its top.

## What Changes

- **Phones (under 600dp): an attached dusk bar that carries the week.** Material's navigation bar on dusk: Feed, Search, Clubs and You (the avatar), the selected one a violet pill. Its top edge is seven 4dp segments, one per day of this week: violet for a day with activity, white for today, faint for the rest. The violet Add is an extended FAB above the bar at the right, opening Record, Manual activity and Import a file.
- **Tablets and mid-width windows (from 600dp): the attached dusk rail.** Full height on dusk, Add at its top as a violet FAB, then the destinations with labels, the selected one a violet pill; the avatar as You.
- **No shadows** on the bar or rail; the FAB keeps Material's own elevation.
- **Full-screen flows hide the bar and rail** as they hide them today; the keyboard hides the bar.
- **Edge to edge**: the bar's dusk runs under the gesture bar, the rail inside the display cutout.
- Large titles and the Your week card come from `app-shell-foundation`; this change only lays them over the bar.

## Design round

The direction is chosen. This change's round settles Android's details before its specs: the week edge's segments (height, gaps, whether it's tappable), Add's shrink on scroll, the pill's motion between destinations, the rail's width and Add's size, and whether the rail carries the week too. Sketches under `.impeccable/mocks/decision/android-shell-bar-*.html`, uncommitted. Tasks open with the brief and end with the finish review, the verdict in the brief, screenshot references updated and DESIGN.md's Navigation updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/app-shell`: Android's bar with the week edge, and the rail.
- `ui/window-layout`: the shell's widths on Android (the bar under 600dp, the rail from 600dp).

## Impact

- **UI:** `AppShell.kt` (the dusk bar with its week edge and the dusk rail, from Material's `NavigationBar` and `NavigationRail` with shell colours), the Android screenshot tests' references.
- **Depends on** `app-shell-foundation` and `athlete-week-summary` (the week edge). Runs alongside `ios-shell-dock` and `desktop-shell-dock`.
- **Open questions:**
  1. Does Add shrink to its icon on scroll?
  2. Is the week edge tappable (opening Goals or the week), or only a mark?
  3. Does the tablet rail carry the week too?
