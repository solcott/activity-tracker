# Proposal

## Why

`web-shell`'s footer closes pages built as a `ListScreen` or `ReadableScrollColumn`. Pages still loading, failed loads, empty states, short pages and pages with their own layout (the activity page) end without it, so the site's frame comes and goes. The footer also lacks the About column the approved sketch has, and there's no public page saying what the app keeps and who sees it.

## What Changes

- **The footer reaches the window's foot.** A page shorter than the window, and every loading, failure and empty state, ends with the footer at the bottom edge, with the page's background filling the space above it.
- **Pages with their own layout.** The activity page and other custom layouts end with the footer full width after both columns. A full-window map (map browse, the enlarged maps) shows none.
- **About.** A third column: Privacy, Source code (debug builds only), and "Signed in as @handle", whose handle opens the profile. In a window under 600dp, About folds into one muted line under Explore and You.
- **A public privacy page.** The AppView serves `/privacy`: a plain page, readable signed out, saying in plain language what the app keeps, where it lives and who sees it. It's written from `privacy-model.md`, and its text needs the maintainer's approval before release. The footer's Privacy link opens it, and the app stores and the signed-out site can link to it too.

## Design round

Done (2026-12-12). Sketches are in `.impeccable/mocks/decision/web-footer-details.html`; they're working material and aren't committed. The picks:

1. **A:** the footer sits at the window's foot.
2. **A:** the footer shows under loading, failure and empty states.
3. **A:** after both columns, full width.
4. **A:** About holds Privacy, Source code and "Signed in as".
5. **B:** Privacy opens a page on the AppView's site.
6. **B:** Source code shows in debug builds only.
7. **B:** About folds into one line on a narrow window.

The direction is recorded in the shell's surface brief, "Footer round". The tasks close with the Impeccable finish review.

## Capabilities

### New Capabilities
- `ui/privacy-page`: the AppView's public privacy page.

### Modified Capabilities
- `ui/web-shell`: the footer on every framed page, its place on short pages, and the About column.

## Impact

- **UI:**
  - `ContentStateLayout`, `ListScreen`, `ReadableScrollColumn` and the activity page's layout end with the footer at the window's foot or after their content;
  - `WebFooter` gains About and its narrow line;
  - the Privacy URL comes from the client's AppView base URL.
- **Build:** a debug flag the web and app builds can read, for Source code.
- **AppView:** a static `/privacy` route, its HTML, and a test.
- **Depends on:** `web-shell` (archived). Web only on the client.
