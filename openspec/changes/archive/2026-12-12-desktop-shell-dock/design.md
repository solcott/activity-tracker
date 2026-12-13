# Design

## Context

See proposal.md, and the surface brief's "Desktop round" for this change's verdict.

**Today:**
- **The shell:** `AppShell.kt` picks a `NavigationStyle`: Bar under 600dp, Sidebar on pointer platforms from 840dp (`SIDEBAR_MIN`), Rail otherwise, Website on the web.
- **The window:** `desktopApp`'s `main.kt` opens one `Window` at a fixed 1,200 by 800dp with a 400 by 600 minimum. It has no `MenuBar` and no window-level key handling, and the window's state isn't saved.
- **Page bars:** each page draws its own `AppTopBar`. On the web, while `LocalWebChrome` is provided, `AppTopBar` draws its heading into the shell's sky instead and hands its title to the pinned bar once it scrolls away (`WebChrome`, `WebPage`). That is the pattern the desktop toolbar follows.
- **Search:** `AthleteSearchScreen` is a data object whose presenter owns the query's `TextFieldState`.
- **The JDK:** the app builds and ships on the Amazon JDK (Corretto), not JetBrains Runtime.
- **From `app-shell-foundation`:** `ShellAddSplitButton`, `ShellAddChoices`, `ShellColors`, `YouAvatar`. From `ios-shell-dock`: `SidebarClubs` (`:core-data-clubs`), the clubs and unread counts the panel lists.

## Goals / Non-Goals

**Goals:**
- The dusk panel at every width, collapsing to icons under 840dp.
- One toolbar per window, holding the page title and actions.
- macOS's title bar drawn into, through the window's own properties.
- A menu bar, shortcuts, and a window that remembers itself.

**Non-Goals:**
- A drawn title bar on Windows or Linux.
- Several windows.
- Changing the web's or Android's shell.
- New pages' content.

## Decisions

### macOS: AWT's client properties, no library

Before the window shows, on macOS, the root pane gets:
- `apple.awt.fullWindowContent = true`
- `apple.awt.transparentTitleBar = true`
- `apple.awt.windowTitleVisible = false`

These are Corretto's (OpenJDK's) own properties. They leave the traffic lights in the 28pt title bar row, straddling the panel's rounded corner, so while the shell's toolbar shows (`DesktopWindow.toolbarShown`) the window also gets an empty `NSToolbar` in the unified style (`MacTrafficLights`, through the JDK's foreign function API on AppKit's main thread, no library): the title bar becomes 52pt, the toolbar's height, and AppKit keeps the lights centred in it and inset from the corner, inside the panel, through resizes and full screen. Sign-in and full-screen flows drop the toolbar, so their lights stay in the 28pt row their bars sit under. Clicks in the taller title bar still reach the content (checked on macOS). The panel's top pads 28dp, so its rows start under the lights. The toolbar's empty space carries a drag modifier (`WindowDraggableArea`), and its double-click calls the system's zoom through `Taskbar`/AWT, following `AppleActionOnDoubleClick` read from `defaults`.

- *Alternative: Jewel's `decorated-window`* (checked: 0.43, Compose 1.13 beta). It needs JetBrains Runtime shipped and brings IntelliJ's UI, icons and JNA. Declined in the round.

### `DesktopChrome`, as `WebChrome` is for the web

`ui/adaptive` gains `DesktopChrome` and `LocalDesktopChrome`, which the desktop shell provides:
- While it's provided, `AppTopBar` draws only the large title inline at the page's top. It hands the shell its title, its title menu and its actions (`DesktopPage`, the same holder shape as `WebPage`).
- The shell's toolbar shows the title once the large title scrolls away, using the same scroll-behavior signal the web's sky uses.

Full-screen flows and panes beside another (Settings' list and page) get no `DesktopChrome` and draw their own bars, as on the web. Sharing the hand-off with `WebChrome` is the first refactor: one `ShellPage` holder, two shells.

### The panel and its collapse

`NavigationStyle` gains `Panel`, chosen for `UiPlatform.Desktop` at every width and replacing Bar, Rail and Sidebar on desktop. `DesktopPanel` (composeApp's `nav`) draws:
- **the expanded panel** at 220dp from 840dp, `ShellColors`' dusk with 14dp corners and a 10dp inset;
- **the icon column** at 64dp under 840dp;
- **nothing** while hidden.

Hidden state lives in `DesktopWindowPrefs` (below) and is exposed to the shell through `LocalDesktopWindow`. Rows are 32dp with `hoverable` states and the `handCursor`. Tooltips use `TooltipArea` with the shortcut text.

### Forward

Circuit's back stack keeps nothing ahead. The shell keeps a per-tab `forward` list of the screens popped by Back:
- **Forward** pushes the last one.
- **Any other `goTo`** on that tab clears the list, as a browser does.
- **Switching tabs** keeps each tab's list.

The list lives beside `TabStack` in the shell. It isn't saved across restarts.

### Search hand-off

The search field is the shell's own `TextFieldState`. Return:
- puts the query into `SearchHandoff`, a session-scoped holder whose interface is in the search `-api` and is bound in the search `-presenter` (`SessionSearchHandoff`; `:core-data` names no feature), its pending query snapshot state rather than a `StateFlow`, since no `-api` module has coroutines;
- selects Search.

`AthleteSearchPresenter` takes a handed-off query into its `TextFieldState` and clears the hand-off. ⌘F focuses the field, through a `FocusRequester` the shell owns.

### Menus and shortcuts in `desktopApp`

`main.kt` builds Compose Desktop's `MenuBar` inside the `Window` from a `DesktopCommands` interface the shell provides. `DesktopCommands` carries each command's action and `enabled` state, and lives in `composeApp`'s `commonMain` beside the shell that builds it (on `DesktopWindow`, `LocalDesktopWindow`), so the menu and the shell read one source. A full-screen flow disables every command, Back included: its own page has its way out and may ask first. `KeyShortcut` on each `Item` gives the shortcuts, which the menu bar fires on every OS. ⌃⌘S and ⌘[ / ⌘] are listed under View and Go.

On macOS:
- `Desktop.setPreferencesHandler` routes the app menu's Settings… and `setAboutHandler` routes About.
- `apple.laf.useScreenMenuBar` puts the menus in the system bar.

### `DesktopWindowPrefs`

Size, position, display and sidebar state go to the app's preferences file under `DesktopAppDirs`, written debounced on move or resize and on close. The window opens from them through `rememberWindowState(position, size)`, checked against the connected displays' bounds (`GraphicsEnvironment`) and centred on the main display when off-screen. Full screen uses `WindowPlacement.Fullscreen`, with the system's own green button on macOS.

## Risks / Trade-offs

- **AWT client properties are undocumented API.** **Mitigation:** they have been stable since JDK 12 and are used by IntelliJ's own builds. If one stops working, the window falls back to a normal title bar, not a broken one.
- **Screens assume their own top bar.** **Mitigation:** `AppTopBar` is the only bar screens use (detekt's `UseAdaptiveComponents`), so `DesktopChrome` changes all of them in one place. Hot Reload screenshots check each tab's pages.
- **Narrow windows lose names.** Tooltips and the menu bar's View list keep every destination named.

## Migration Plan

Desktop only, with `AppTopBar`'s `DesktopChrome` branch in `:ui-designsystem`. Android's screenshot references stay unchanged (no desktop references exist). The finish review uses Compose Hot Reload's screenshots at 1,280dp, 760dp and full screen, light and dark.
