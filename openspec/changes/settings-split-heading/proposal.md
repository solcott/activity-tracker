# Proposal

## Why

On a wide web window, Settings shows its list beside a page under plain bars. That makes it the one signed-in page with no sky: `web-shell` cleared the chrome in both panes, because one sky over half the window would read as the whole page's. The panes also run the window's full width, while the header stops at 1104dp. On Android tablets and desktop, the split draws two full bars side by side.

## What Changes

- **One sky over the split (web).** Settings' list and page sit under one full-width "Settings" heading in the sky, inside the header's width.
- **The sky scrolls with either pane.** Scrolling either pane lifts the sky away and hands "Settings" to the header, as on any page. It comes back once both panes are back at their tops.
- **One footer under both panes (web).** The site footer runs full width under the split. It's reached by scrolling on once both panes have reached their ends.
- **Only the page heads its pane.** Under the sky, or under the apps' one bar, the page pane has a small header: its title, a back arrow when it's deeper than the pane's first page, and its actions. The list has no header of its own, because the heading above it already says Settings.
- **One bar on Android tablets and desktop.**
  - Android tablets draw one top bar over both panes: "Settings" with back.
  - Desktop's toolbar says "Settings".
  - The page pane keeps its small header, as on the web.
- **iOS is unchanged.** Its split already has column headers.

## Design round

Done (2026-12-12). Sketches are in `.impeccable/mocks/decision/settings-split-heading-details.html`; they're working material and aren't committed. The picks:

1. **A:** one sky over both panes.
2. **A:** either pane lifts the sky.
3. **C:** one footer under both panes, full width.
4. **A:** only the page pane has a header.
5. **A:** one bar over the split on Android tablets and desktop.

The direction is recorded in the shell's surface brief (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, "Settings split round"). The tasks close with the Impeccable finish review against it.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: the split under one sky, its scroll-away and its footer, replacing "Panes beside each other keep plain bars".
- `ui/settings-layout`: the page pane's own header, and one bar over the split on Android tablets and desktop.

## Impact

- **UI:**
  - `SettingsListDetailDecoration.kt` puts the heading's `AppTopBar` above the split, then the panes in a fixed-height area, then the footer, all in one outer scroll that the panes' nested scroll drives;
  - a pane-header mode for `AppTopBar` (`ui/adaptive`);
  - the split constrained to the header's width on the web.
- **Depends on:** `web-shell` (archived), plus `android-shell-bar` and `desktop-shell-dock` for the bar and toolbar the apps' heading goes into. It runs after A3.
- **No data, lexicon or iOS change.**
