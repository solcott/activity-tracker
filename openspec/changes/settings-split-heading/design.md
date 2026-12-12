# Design

## Context

`SettingsListDetailDecoration.kt` (composeApp) lays Settings out with Material's `ListDetailPaneScaffold` from 840dp:
- a 360dp list beside the detail;
- 24dp between the two;
- both panes live (`OnScreen`);
- `LocalWebChrome` is cleared in both panes, so each `AppTopBar` draws a plain bar;
- the detail's first page drops its back button (`LocalIsPaneRoot`).

On the web, `AppTopBar` under a `WebChrome` draws its heading in the sky and registers a `WebPage` (title, title menu, `barState`) that the header shows once the sky has scrolled away. The sky scrolls through `rememberAppTopBarScrollBehavior`'s nested-scroll connection.

`android-shell-bar` and `desktop-shell-dock` land before this change. Under the latter, a page's `AppTopBar` hands its title to the desktop toolbar through `DesktopChrome`/`ShellPage`, and panes beside another were left drawing their own bars.

## Goals / Non-Goals

**Goals:**
- One heading over the split on the web, Android tablets and desktop.
- On the web, the sky scrolls away with either pane, and one footer sits under both.
- The page pane heads itself compactly.
- The split lines up with the header's width on the web.

**Non-Goals:**
- iOS, whose split already has column headers.
- Narrow windows, which keep one page at a time.
- Other list-detail layouts (there are none today).

## Decisions

### The heading is an `AppTopBar` above the split
The decoration draws `AppTopBar(title = "Settings", onBack = …)` above the panes, outside them. It's the same bar any page has, so each platform's shell treats it as a page heading:
- on the web it's the sky, and the header takes "Settings" when it scrolls away;
- on Android it's one top bar;
- on desktop it hands "Settings" to the toolbar.

On desktop, the inline large title isn't drawn over a split: the decoration provides `LocalShowLargeTitle = false`, so the toolbar holds the title from the start. The panes keep `LocalWebChrome`/`LocalDesktopChrome` cleared, as today.
- *Alternative considered:* a sky the decoration draws by hand. Rejected, because it would duplicate the heading, its title hand-off and its colours.

### Page pane header: a `PaneHeader` mode of `AppTopBar`
A new `LocalPaneHeader` (`ui/adaptive`) with three values:
- `None`: normal, the default.
- `Compact`: the detail pane. A 48dp row on the pane's background with no container colour or elevation. It holds the back arrow when not `LocalIsPaneRoot`, the title in `titleMedium`, and the actions trailing. Below it sits a hairline that shows once the pane's content has scrolled under it.
- `Hidden`: the list pane. The list's own `AppTopBar` draws nothing, because the heading above says Settings.

Each pane keeps its own scroll behaviour for its hairline. This keeps the change inside `AppTopBar`, so no settings page changes.

### One outer scroll, panes of fixed height, then the footer (web)
On the web, the decoration's content is one outer vertical scroll:
- the heading (sky);
- a `Box` whose height is the viewport under the header, holding the two panes;
- the full-width footer (`WebChrome.footer`, `WebChromeFooter`).

How the panes' nested scroll drives the outer one:
- **Pre-scroll down:** the outer scroll consumes the scroll until the sky is gone, through the heading's scroll behaviour, as on any page. This gives "either pane lifts the sky".
- **Leftover down:** the outer scroll takes it only when both panes are at their end. A small `PaneEnds` tracker wraps each pane in a `NestedScrollConnection`. A pane counts as at its end once a downward scroll left leftover, and stops counting the moment it consumes an upward scroll. A pane that has never scrolled is measured: its content fits if its first downward gesture is wholly left over. This gives "the footer only once both panes end".
- **Up:** the outer scroll (footer, then sky) gives way first, then the panes scroll. The sky returns only while both panes report being at their top, using the same tracker's top flags.

On Android and desktop there is no footer or sky, so the heading is a plain fixed bar over the panes.
- *Alternatives considered:* a footer in each pane (picks 3A and 3B, rejected in the round), and the outer scroll as the only scroll with panes at their natural heights. Rejected, because the settings pages are lazy lists that can't sit unbounded inside another scroll.

### Width on the web
The panes' `Box` takes `widthIn(max = WebChromeMaxWidth)` with `webChromeMargin` sides, centred, so the list's left edge lines up with the header's wordmark.

### Keyboard and focus
Unchanged. The outer scroll only moves through nested scroll, never by focus, so a focused field in a pane scrolls only its pane. That's checked in the UI test.

## Risks / Trade-offs

- **[Nested scroll edge cases]** A fling that ends a pane can carry into the outer scroll and reveal the footer suddenly. *Mitigation:* the tracker lets the outer scroll take fling leftover only after the pane reported its end on a previous gesture, which a test covers.
- **[Screenshot churn]** Every wide Settings reference changes on Android, desktop and web. They're updated in one task after looking at them.
- **[Ordering]** It needs A3's shells to land first. The implementation order already places it after A3.

## Migration Plan

UI only. It ships with the next client build.
