# Tasks

Needs `app-shell-foundation` merged first.

## 1. Brief

- [ ] 1.1 Re-read the surface brief's contract and "Android round", and the Impeccable craft floor, before editing. Verify: the verdict lines are quoted in the PR description.

## 2. The phone bar

- [ ] 2.1 Replace `BottomBar` in `AppShell.kt` with Expressive's `ShortNavigationBar` in `ShellColors` (dusk, or attached dusk in dark mode, a violet indicator, white selected and muted unselected), with no shadow, `YouAvatar` as You, and `navigationBars` padding so the dusk runs under the gesture bar. Verify: `AppShellTest` (new, `composeApp/src/jvmTest/.../nav/`) checks the four destinations, You named "You" and Feed selected.
- [ ] 2.2 Hide the bar and Add while the keyboard is open on phones, and drop `barHeight` bookkeeping for that case. Verify: a UI test with the IME inset set shows no bar, and on a device the comment field sits just above the keyboard.

## 3. Add on phones

- [ ] 3.1 Lay `ShellAddFab` over the screens at the bottom end, 16dp above the bar, on every page that shows the bar, and provide `LocalShellAdd`, so the feed drops its Add and Record button on Android. Verify: `AppShellTest` finds Add on Feed and on a club page, and `FeedUiTest` finds no Record button under the shell.
- [ ] 3.2 Hide Add on downward scroll over 8dp and show it on upward scroll, at the end of the content, and on pages that can't scroll (a non-consuming `NestedScrollConnection`), fading only with reduced motion. Verify: a UI test scrolls the feed sample down and up and asserts Add's visibility.
- [ ] 3.3 Add `shellFabInset` (88dp) to the bottom insets passed to screens on phones. Verify: a UI test scrolls a long profile list to its end and the last card's action row isn't under Add.

## 4. The tablet rail

- [ ] 4.1 Replace `NavigationRail` with the collapsed `WideNavigationRail` (96dp, dusk, no shadow), with `ShellAddFab`'s 56dp rail form in its header opening the menu beside it, then the destinations with labels and `YouAvatar`. Verify: `AppShellTest` at 800dp finds the rail, Add first and Feed selected, and opening Add lists three choices on a recording device and two otherwise.

## 5. Finish

- [ ] 5.1 Update the Android screenshot references for every screen with the shell (`:androidApp:updateDebugScreenshotTestDefaultTestSuite`) after looking at phone, tablet, light and dark. Verify: `:androidApp:testDebugScreenshotTestDefaultTestSuite` passes.
- [ ] 5.2 Run the Impeccable finish review on a phone and a tablet (emulator screenshots, light and dark) against the brief, fix what it finds, and record the verdict in the brief. Verify: the verdict line in `app-shells-dusk-dock.md`.
- [ ] 5.3 Update DESIGN.md's Navigation for Android (the dusk bar, Add above it and hiding on scroll, the 96dp rail). Verify: every heading DESIGN.md cites exists.
- [ ] 5.4 Run `./gradlew check` through gradle-runner. Verify: it passes.
