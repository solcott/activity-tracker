# Design

## Context

See proposal.md, and the surface brief's "Android round" for this change's verdict.

**Today:**
- **Compose shell:** `AppShell.kt` chooses a `NavigationStyle`: `Bar` under 600dp on any platform, `Sidebar` on pointer platforms from 840dp, and `Rail` otherwise. It draws them with Material's `NavigationBar` (`surfaceContainer`) and `NavigationRail`.
- **Where Add is:** the feed alone has a FAB, Android's Record button.
- **Full-screen flows:** `TopLevelDestination.FullScreenFlows` (Record, Manual activity, Edit profile) hide navigation.
- **Keyboard:** it doesn't hide the bar. The bar consumes its own height from the screens' bottom insets so a field pads above the keyboard.
- **Material 3 1.13:** the multiplatform library in the catalog has Expressive's `ShortNavigationBar`, `WideNavigationRail` (collapsed, 96dp) and `FloatingActionButtonMenu` in `commonMain`, so no new dependency is needed.
- **From `app-shell-foundation`:** `ShellColors`, `ShellAddFab`, `ShellAddChoices`, `LocalShellAdd` and `YouAvatar`.

## Goals / Non-Goals

**Goals:**
- Android's bar and rail in dusk, Add in the shell, and no Add or Record left in the feed on Android.

**Non-Goals:**
- Desktop. Desktop windows under 840dp also take `Bar` or `Rail` today, and they get this look until `desktop-shell-dock` replaces them with its icon sidebar. That keeps desktop consistent in between.
- The web, which keeps `Website`.
- A week mark on the bar, which was dropped in the round.

## Decisions

### Expressive components, recoloured, not custom bars

The phone bar is `ShortNavigationBar` and the tablet rail is `WideNavigationRail` in its collapsed state (96dp). Their selected indicator, icon and label colours come from `ShellColors`:
- `containerColor`: `dusk`, or `duskAttached` in dark mode;
- indicator: `selected`;
- selected icon and label: `onDusk`;
- unselected: `onDuskMuted`.

Material's own indicator motion is the round's 3A, and it honours the system's reduced-motion setting. `NavigationBar` and `NavigationRail` stay out of the shell. `ShortNavigationBar` is Expressive's replacement for phone bars, with a 64dp height and the label under the icon.

- *Alternative: draw the bar by hand.* Every accessibility and motion behaviour would have to be redone.

### Add on the phone: `ShellAddFab` in a shell overlay

On phones the shell lays `ShellAddFab` over the screens, bottom end, 16dp above the bar, inside a `Box` with the screens. It provides `LocalShellAdd`, so the feed drops its Add and Record (foundation's rule).

**Hiding on scroll (2C):** the shell puts a non-consuming `NestedScrollConnection` on the screens' container. A downward scroll delta over 8dp hides Add, and any upward delta, or a scroll that reaches the end, shows it. Add slides down and fades with the theme's short motion; with reduced motion it fades.

**Room at the end of lists:** the shell adds the FAB's height plus its margin (88dp) to the bottom `WindowInsets` it passes on, as `WindowInsets.navigationBars` plus a `shellFabInset`. Screens already pad their scrolling content by their insets (`ListScreen`, `ReadableList` take `AppScaffold`'s padding), so the last item scrolls clear of Add without a change per screen. A screen with its own bottom bar (a `SaveBar`, Comments' composer) is a full-screen flow or covers Add by z-order. Full-screen flows show no Add at all.

### The rail's Add

`WideNavigationRail`'s `header` slot holds a 56dp `ShellAddFab` in its rail form. Its menu opens beside the rail, anchored to the FAB, with the items expanding to the end, as Expressive's FAB menu does from a rail.

### The keyboard hides the bar

On phones, while `WindowInsets.isImeVisible`, the shell removes the bar and Add with no animation and stops consuming the bar's height, so the page's field pads by the keyboard's inset alone. This replaces today's `barHeight` bookkeeping for that case.

### Edge to edge

The bar takes `WindowInsets.navigationBars` as its own padding, so its dusk fills under the gesture handle. The rail takes `safeDrawing` on its start and vertical sides. `MainActivity` already draws edge to edge, and the navigation bar's scrim is turned off in the theme for the bar to show through.

## Risks / Trade-offs

- **Expressive APIs are experimental (`@ExperimentalMaterial3ExpressiveApi`).** **Mitigation:** opt in on the shell file only. They are part of Material 3 1.5, which Compose Multiplatform 1.13 ships.
- **A hidden Add can't be found.** This was accepted in the round. Add returns on any upward scroll, at a list's end, and on pages that can't scroll.
- **The 88dp end inset adds space under every list on phones,** including ones that never scroll under Add. It's the same space Material's own scaffolds reserve for a FAB.
- **Screenshot churn.** Every phone and tablet reference with the shell changes. They're updated in one task after looking at them.

## Migration Plan

UI only. Update the references with `:androidApp:updateDebugScreenshotTestDefaultTestSuite` after review. Rollback is reverting the shell file.
