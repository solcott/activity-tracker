# Tasks

Needs `app-shell-foundation` merged first, and `SidebarClubs` from `ios-shell-dock` (or its task 2.3 done here first).

## 1. Brief

- [x] 1.1 Re-read the surface brief's contract and "Desktop round" before editing. Verify: the verdict lines are quoted in the PR description.

## 2. Page bars

- [x] 2.1 Extract `ShellPage` from `WebPage`, and add `DesktopChrome` and `LocalDesktopChrome`, with `AppTopBar` drawing the large title inline and handing title, menu and actions to the chrome. Verify: `WebChromeTest` still passes, and a new `DesktopChromeTest` covers the hand-off and the title once scrolled.

## 3. The shell

- [x] 3.1 Add `NavigationStyle.Panel` for desktop and `DesktopPanel`: expanded from 840dp, icons under it, hidden on request; destinations, Your clubs with badges, hover, tooltips. Verify: a jvmTest of the style per width and platform, and Hot Reload screenshots at 1,280dp and 760dp.
- [x] 3.2 Build the toolbar: sidebar button, Back and Forward (the per-tab forward list), the handed-off title and actions, the search field, and `ShellAddSplitButton`, with drag and double-click zoom on its empty space. Verify: a jvmTest of the forward list (back, forward, cleared by goTo, kept per tab), and a screenshot.
- [x] 3.3 Add `SearchHandoff` and its consumption in `AthleteSearchPresenter`. Verify: a presenter test where a handed-off query fills the field and searches.

## 4. The window

- [x] 4.1 Set macOS's full-window-content properties and pad the panel for the traffic lights. Verify: a screenshot on macOS.
- [ ] 4.2 Add `DesktopCommands` and the `MenuBar` with its shortcuts, the macOS app menu handlers, and disabled states. Verify: a jvmTest of each command's enabled state, and a checklist run of every shortcut on macOS.
- [x] 4.3 Add `DesktopWindowPrefs`: size, position, display, sidebar; restore with an off-screen check; full screen. Verify: a jvmTest of the restore rules (same display, missing display, below minimum).

## 5. Finish

- [x] 5.1 Run the Impeccable finish review on Hot Reload screenshots at 1,280dp, 760dp and full screen, light and dark, fix what it finds, and record the verdict in the brief. Verify: the verdict line in `app-shells-dusk-dock.md`.
- [x] 5.2 Update DESIGN.md's Navigation and `adaptive-ui.md`'s desktop paragraph (panel, toolbar, menus). Verify: every heading DESIGN.md cites exists.
- [x] 5.3 Run `./gradlew check` through gradle-runner. Verify: it passes.
