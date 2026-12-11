# Proposal

## Why

Wide windows on every platform leave the feed's right side empty: one readable column of cards, centred. This change was the web's side-column phase; the app shells' redesign (`.impeccable/surfaces/app-shells-dusk-dock.md`) needs the same column on iPad, Android tablets and desktop, so it now covers all of them.

On a wide web window the feed is one 720dp column centred in a 1040dp page, so its heading in the sky starts well left of the cards under it, and the right of the page is empty. The approved web sketch (`.impeccable/mocks/decision/sky.html`) has the feed's cards under the heading's left edge and a side column beside them; `web-shell` left both out.

## What Changes

- **Every platform's wide feed** (from 840dp, or a regular-width iPad) gains the side column beside the cards: Your clubs and Find athletes, plus Your week on the web (on the apps the Your week card from `app-shell-foundation` already heads the feed, so the column holds the clubs and suggestions). Compose draws it once for Android, desktop and web (`ListScreen`'s side pane); iOS draws its own.

- **Content lines up with the heading.** In the web shell, a page's column starts at its heading's left edge inside the 1040dp page instead of being centred, whenever a side column fills the right. Pages with no side column stay centred (open question 1).
- **The feed's side column** on wide web windows (from 840dp): Your week (the week's days, distance and time, as goals' This week reads it), Your clubs (the clubs the athlete belongs to, each opening its page) and Find athletes (opening Search). It sits beside the cards, clear of the sky's ranges, and scrolls with the page.
- **Filters in the header.** Once the feed's sky has scrolled away, the header shows the feed's filters as one "All types · Any time" button after the title, opening the same filter choices (the scrolled sketch, `sky-scrolled.html`).
- Under 840dp nothing moves: one column, no side column, on every platform.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/feed-side-column-*.html`; they're working material and aren't committed.

- **Surfaces:** the feed on the web, iPad, Android tablets and desktop at 840 to 1440dp: the column and its alignment, the three side cards, the scrolled header's filter button.
- **Builds on** `web-shell` (the sky, `WebChromeMaxWidth`, `webChromeMargin`), the feed's cards (`FeedUi.kt`) and goals' This week. The web's alignment and header filters stay web only; the column itself is on every platform, iOS's drawn natively.
- **Recorded:** the direction goes into the shell's surface brief (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, whose deferred list names this phase), and the change gets a row in `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it, its verdict recorded in the brief, and DESIGN.md's "Web shell" and "Wide windows" updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: content alignment with the heading, and the header's filter button once scrolled.
- `feed/feed-cards`: the wide layout on every platform, with the side column beside the cards.

## Impact

- **UI:** `FeedUi.kt` (a side pane on the web, like `ListScreen`'s `sidePane`), `ReadableList`/`readableWidth` alignment under `LocalWebChrome`, `WebHeader` (filter button), `WebPage` carrying header extras.
- **Presenter:** the feed's state gains the athlete's clubs and suggested athletes; the week comes from `athlete-week-summary`.
- **iOS:** the feed's wide layout in `FeedPage` (or its iOS view) with the same column.
- **Depends on** `web-shell` (archive it first, so `ui/web-shell` exists), `athlete-week-summary`, and the three app shells (`android-shell-bar`, `ios-shell-dock`, `desktop-shell-dock`), so the column is laid out beside the finished navigation.
- **Open questions:**
  1. Should every wide web page line up with its heading (leaving the right empty where there is no side column), or only pages with a side column?
  2. On the apps, does the column repeat a compact Your week once the card has scrolled away, or never?
