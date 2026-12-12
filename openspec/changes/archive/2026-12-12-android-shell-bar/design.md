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

**Hiding on scroll (2C):** the shell puts a non-consuming `NestedScrollConnection` on the screens' container. A downward scroll delta over 8dp hides Add, and any upward delta, or a scroll that reaches the end, shows it; a new page shows it again. Add slides down and fades. Android's reduced motion (Remove animations, the animator scale at zero) makes Compose's animations instant, so it then changes at once; Compose has no other reduced-motion signal in common code.

**Room at the end of lists:** the shell provides the FAB's height plus its margin (88dp) as `LocalShellFabInset`, and `AppScaffold` adds it to the bottom of the padding it hands its content. (Insets can't carry it: the shell consumes the bar's height from them, and consumption only subtracts.) Screens already pad their scrolling content by that padding (`ListScreen`, `ReadableList` take `AppScaffold`'s padding), so the last item scrolls clear of Add without a change per screen. A screen with its own bottom bar (a `SaveBar`, Comments' composer) holds the window's foot instead: `AppScaffold` measures its bottom bar and, while it has height, tells the shell's `ShellAdd` it is covered, and Add steps aside; such a page adds no inset. Full-screen flows show no Add at all.

### The rail's Add

`WideNavigationRail`'s `header` slot holds `ShellAddRailFab`: the 56dp toggle, its menu in a popup beside the rail, level with the FAB, the FAB menu's pills expanding to the end. (`FloatingActionButtonMenu` always stacks its items above its button, which at the rail's top would leave the window, so the rail form lays the menu in a popup with no button of its own.)

### The keyboard hides the bar

On phones, while the keyboard's inset (`WindowInsets.ime`) is above zero (`isImeVisible` is Android-only in this Compose), the shell removes the bar and Add with no animation and stops consuming the bar's height, so the page's field pads by the keyboard's inset alone. This replaces today's `barHeight` bookkeeping for that case.

### Edge to edge

The bar takes `WindowInsets.navigationBars` as its own padding, so its dusk fills under the gesture handle. The rail takes `safeDrawing` on its start and vertical sides. `MainActivity` already draws edge to edge, and the navigation bar's scrim is turned off in the theme for the bar to show through.

## Risks / Trade-offs

- **Expressive APIs are experimental (`@ExperimentalMaterial3ExpressiveApi`).** **Mitigation:** opt in on the shell file only. They are part of Material 3 1.5, which Compose Multiplatform 1.13 ships.
- **A hidden Add can't be found.** This was accepted in the round. Add returns on any upward scroll, at a list's end, and on pages that can't scroll.
- **The 88dp end inset adds space under every list on phones,** including ones that never scroll under Add. It's the same space Material's own scaffolds reserve for a FAB.
- **Screenshot churn.** Every phone and tablet reference with the shell changes. They're updated in one task after looking at them.

## Migration Plan

UI only. Update the references with `:androidApp:updateDebugScreenshotTestDefaultTestSuite` after review. Rollback is reverting the shell file.
