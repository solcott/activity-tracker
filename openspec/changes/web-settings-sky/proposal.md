# Proposal

## Why

On a wide web window Settings shows its list beside a page under plain bars, so it is the one signed-in page with no sky: `web-shell` cleared the chrome in both panes, since one sky over half the window would read as the whole page's. The panes also run the window's full width while the header stops at 1104dp.

## What Changes

- **One sky over the split.** On the web, Settings' list-detail layout gets one full-width "Settings" heading in the sky, over both panes, which scrolls away when either pane scrolls and hands "Settings" to the header like any page.
- **Column headers in the panes.** Under it, the list and the page keep their own small headers (the page's title, its back button when it is deeper than the pane's first page, its actions), as the iOS column headers do.
- **The split takes the page's width.** Both panes sit inside the header's width (1104dp with its margins), lined up with it.
- **A footer** closes the list pane, or the split as a whole (open question 1).

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/web-settings-sky-*.html`; they're working material and aren't committed.

- **Surfaces:** Settings on the web from 840dp wide: the shared sky, the panes' headers, their widths, where the footer goes.
- **Builds on** `web-shell` and Settings' split (`SettingsListDetailDecoration.kt`, `ui/settings-layout`). Web only.
- **Recorded:** the direction goes into the shell's surface brief, and the change gets a row in `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it, its verdict recorded in the brief, and DESIGN.md's "Web shell" updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: the split under one sky, replacing "Panes beside each other keep plain bars".
- `ui/settings-layout`: on the web, the wide layout's heading and pane headers.

## Impact

- **UI:** `SettingsListDetailDecoration.kt` (a sky above the scaffold, both panes' nested scroll driving it), pane headers from `AppTopBar` in a pane under the chrome, `WebChrome` able to frame a split.
- **Depends on** `web-shell`.
- **Open questions:**
  1. Does the footer close the list pane, the page pane, or sit under both once either reaches its end?
  2. Should the sky follow whichever pane last scrolled, or only the list?
