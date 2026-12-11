# Proposal

## Why

`web-shell`'s footer closes pages built as a `ListScreen` or `ReadableScrollColumn`. Pages still loading, failed loads (the feed or profile with the server down), empty states and pages with their own scroll (maps, the activity page's panes) end without it, so the site's frame comes and goes. The footer also lacks the About column the approved sketch has.

## What Changes

- **The footer on every framed page.** Loading, failure and empty states (`ContentStateLayout`) end with the footer at the foot of the window; a page shorter than the window pushes the footer to the window's foot rather than leaving a gap under it.
- **Pages with their own scroll.** The activity page and other custom layouts end with the footer after their last card; a full-window map (map browse, the enlarged maps) shows none.
- **About.** A third column: Privacy (what the app keeps and who sees it, from the privacy page or the AppView's site), Source code (the repository), and "Signed in as @handle", whose handle opens the profile.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/web-footer-*.html`; a small round: the footer exists, this places it on the remaining pages and adds a column.

- **Surfaces:** a short page's footer at the window's foot, a failed load with the footer, the About column at wide and narrow widths.
- **Builds on** `web-shell` (`WebChromeFooter`, `WebFooter`) and `ui/content-loading`. Web only.
- **Recorded:** in the shell's surface brief and `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review, its verdict recorded in the brief.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: the footer on every framed page, its place on short pages, the About column.

## Impact

- **UI:** `ContentStateLayout` and the activity page's layout end with `WebChromeFooter`; a fill-the-window footer layout; `WebFooter`'s About column.
- **Links:** where Privacy and Source code point (configuration, not hard-coded hosts).
- **Depends on** `web-shell`.
- **Open questions:**
  1. Where does Privacy point: an in-app page, or a page on the AppView's site?
  2. Should the repository link show in release builds?
