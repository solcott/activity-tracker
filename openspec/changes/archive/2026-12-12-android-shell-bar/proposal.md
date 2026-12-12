# Proposal

## Why

Android's shell is Material's bottom bar under 600dp and its rail above: correct, and plain. The chosen direction (`.impeccable/surfaces/app-shells-dusk-dock.md`, mocks `shell-e-final.html` and `shell-e-dark.html`) gives phones F's attached dusk bar with the violet Add above it, and tablets D's attached dusk rail with Add at its top.

## What Changes

- **Phones (under 600dp): an attached dusk bar.** Material's navigation bar on dusk: Feed, Search, Clubs and You (the avatar), the selected one a violet pill that grows in place as Material's own does. The violet Add is an extended FAB above the bar at the right, opening Record, Manual activity and Import a file as Expressive's FAB menu (`app-shell-foundation`); it hides while the feed scrolls down and returns on any scroll up.
- **Tablets and mid-width windows (from 600dp): the attached dusk rail.** Material 3 Expressive's 96dp collapsed rail, full height on dusk, Add at its top as a 56dp violet FAB, then the destinations with labels, the selected one a violet pill; the avatar as You.
- **No shadows** on the bar or rail; the FAB keeps Material's own elevation.
- **Full-screen flows hide the bar and rail** as they hide them today; the keyboard hides the bar.
- **Edge to edge**: the bar's dusk runs under the gesture bar, the rail inside the display cutout.
- Large titles and the Your week card come from `app-shell-foundation`; this change only lays them over the bar.

## Design round

Settled (2026-12-11, sketch `.impeccable/mocks/decision/android-shell-bar-details.html`, verdict in the surface brief): no week edge on the bar, since the Your week card carries the week; Add hides on scroll down (2C); Material's own pill motion (3A); the 96dp Expressive rail with a 56dp Add (4B); no week on the rail (5A). Tasks open with the brief and end with the finish review, the verdict in the brief, screenshot references updated and DESIGN.md's Navigation updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/app-shell`: Android's dusk bar and Add on phones, and the dusk rail on tablets.

## Impact

- **UI:** `AppShell.kt` (the dusk bar and the dusk rail, from Material's `NavigationBar` and `NavigationRail` with shell colours), the Android screenshot tests' references.
- **Depends on** `app-shell-foundation` (colours, `ShellAddFab`, the avatar). Runs alongside `ios-shell-dock` and `desktop-shell-dock`.
