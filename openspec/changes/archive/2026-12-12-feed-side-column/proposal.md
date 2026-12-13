# Proposal

## Why

Wide windows on every platform leave the feed's right side empty: one readable column of cards, centred. This change was the web's side-column phase; the app shells' redesign (`.impeccable/surfaces/app-shells-dusk-dock.md`) needs the same column on iPad, Android tablets and desktop, so it now covers all of them.

On a wide web window the feed is one 720dp column centred in a 1040dp page, so its heading in the sky starts well left of the cards under it, and the right of the page is empty. The approved web sketch (`.impeccable/mocks/decision/sky.html`) has the feed's cards under the heading's left edge and a side column beside them; `web-shell` left both out.

## What Changes

- **Every platform's wide feed** (from 840dp, or a regular-width iPad) gains the side column beside the cards. On the apps it holds Coming up (the next events across the athlete's clubs, `club.getUpcomingEvents`) and Find athletes; Your clubs stays in iPad's and desktop's navigation, and the Your week card from `app-shell-foundation` heads the feed and isn't repeated. Compose draws it once for Android, desktop and web (`ListScreen`'s side pane); iOS draws its own.
- **Content lines up with the heading.** In the web shell, every wide page's column starts at its heading's left edge inside the 1040dp page instead of being centred; pages with no side column leave the right empty.
- **The feed's side column** on wide web windows (from 840dp): Your week (a compact dusk card from `athlete-week-summary`), Your clubs (each opening its page), Coming up and Find athletes (a search field; Return opens Search with the query). It sits beside the cards, clear of the sky's ranges, and scrolls with the page.
- **Filters in the header.** Once the feed's sky has scrolled away, the header shows the feed's filters as one "All types · Any time" button after the title, opening the same filter choices (the scrolled sketch, `sky-scrolled.html`).
- Under 840dp nothing moves: one column, no side column, on every platform.

## Design round

Settled (2026-12-11, sketch `.impeccable/mocks/decision/feed-side-column-details.html`, verdict in the shell's surface brief): every wide web page lines up with its heading (1B); the apps' column holds Coming up and Find athletes (2A); the week isn't repeated (3A); one filter button in the scrolled header (4A); Find athletes is a search field (5A), since the AppView has no suggestions query. Tasks open with the brief and end with the finish review, its verdict in the brief, and DESIGN.md's "Web shell" and "Wide windows" updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: every wide page's content aligned with its heading, and the header's filter button once scrolled.
- `feed/feed-cards`: the wide layout on every platform, with the side column beside the cards.

## Impact

- **UI:** `FeedUi.kt` (a side pane on the web, like `ListScreen`'s `sidePane`), `ReadableList`/`readableWidth` alignment under `LocalWebChrome`, `WebHeader` (filter button), `WebPage` carrying header extras.
- **Presenter:** the feed's state gains the athlete's clubs (web) and upcoming club events (`ClubEventRepository.upcoming()`); the week comes from `athlete-week-summary`. No suggestions query exists, so nothing is suggested.
- **iOS:** the feed's wide layout in `FeedPage` (or its iOS view) with the same column.
- **Depends on** `web-shell` (archive it first, so `ui/web-shell` exists), `athlete-week-summary`, and the three app shells (`android-shell-bar`, `ios-shell-dock`, `desktop-shell-dock`), so the column is laid out beside the finished navigation.
