# Proposal

## Why

The desktop app only partly reads as a desktop app: a Material rail under 840dp, a sidebar above it, no menu bar, no toolbar, few shortcuts, and the window forgets its size. The chosen direction (`.impeccable/surfaces/app-shells-dusk-dock.md`, mock `shell-e-final.html`) gives it an inset dusk sidebar panel, a unified toolbar and a real menu bar.

## What Changes

- **The sidebar is an inset dusk panel**: rounded, 10dp in from the window's edges, holding the destinations (the selected one a violet pill), then a Your clubs section opening each club's page. Each club shows its unread discussion count, as on iPad. It hides and shows with ⌃⌘S (Ctrl+Alt+S elsewhere) and its toolbar button, and windows under 840dp collapse it to a 64dp column of icons rather than switching to a bottom bar or rail.
- **A unified toolbar** across the content (on macOS in the title bar's row, the traffic lights inside the panel; on Windows and Linux under the system's title bar and the menu bar): the sidebar toggle, back and forward (⌘[ and ⌘]), the page's title once its large title has scrolled away, a search field (⌘F, opening Search with the query), and Add activity (⌘N; Import a file ⌘O).
- **A real menu bar** (Compose Desktop's `MenuBar`): File (New activity, Import a file, Export your data, Close window), Edit, View (Feed ⌘1, Search ⌘2, Clubs ⌘3, You ⌘4, Hide sidebar), Go (Back, Forward), Window, Help; Settings… ⌘, in the app menu on macOS and under File elsewhere.
- **The window remembers** its size, position and sidebar state, has a minimum size, and supports full screen.
- **Pointer density**: 32dp sidebar rows, tooltips naming each toolbar button's shortcut, hover states on rows and buttons.

## Design round

Settled (2026-12-11, sketch `.impeccable/mocks/decision/desktop-shell-dock-details.html`, verdict in the surface brief): macOS draws into the title bar with the window's own properties, no library (1A; Jewel's decorated window would need JetBrains Runtime shipped); Windows and Linux keep the system title bar with the menu bar under it (2A); the panel collapses to icons under 840dp (3A); search is a field in the toolbar (4A); Your clubs carry unread counts (5A). Tasks open with the brief and end with the finish review, desktop checked through Compose Hot Reload's screenshots, and DESIGN.md's Navigation updated.

## Capabilities

### New Capabilities
- `ui/desktop-window`: the desktop window's menu bar, shortcuts, toolbar and remembered state.

### Modified Capabilities
- `ui/app-shell`: desktop's sidebar panel and toolbar.
- `ui/window-layout`: desktop never shows a bottom bar or rail; narrow windows collapse the sidebar.

## Impact

- **UI:** `AppShell.kt` (the panel sidebar and toolbar under `UiPlatform.Desktop`), `desktopApp`'s `main.kt` (`MenuBar`, window state, key handling).
- **No new library:** Jewel's `int-ui-decorated-window` (0.43, Compose 1.13 beta) was checked and declined: it needs JetBrains Runtime and pulls in IntelliJ's UI, icons and JNA; macOS's own window properties give the mocked title bar.
- **Depends on** `app-shell-foundation`. Runs alongside `android-shell-bar` and `ios-shell-dock`.
