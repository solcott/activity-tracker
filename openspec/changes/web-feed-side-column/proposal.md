# Proposal

## Why

On a wide web window the feed is one 720dp column centred in a 1040dp page, so its heading in the sky starts well left of the cards under it, and the right of the page is empty. The approved web sketch (`.impeccable/mocks/decision/sky.html`) has the feed's cards under the heading's left edge and a side column beside them; `web-shell` left both out.

## What Changes

- **Content lines up with the heading.** In the web shell, a page's column starts at its heading's left edge inside the 1040dp page instead of being centred, whenever a side column fills the right. Pages with no side column stay centred (open question 1).
- **The feed's side column** on wide web windows (from 840dp): Your week (the week's days, distance and time, as goals' This week reads it), Your clubs (the clubs the athlete belongs to, each opening its page) and Find athletes (opening Search). It sits beside the cards, clear of the sky's ranges, and scrolls with the page.
- **Filters in the header.** Once the feed's sky has scrolled away, the header shows the feed's filters as one "All types · Any time" button after the title, opening the same filter choices (the scrolled sketch, `sky-scrolled.html`).
- Under 840dp nothing moves: one column, no side column.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/web-feed-side-column-*.html`; they're working material and aren't committed.

- **Surfaces:** the feed on the web at 840 to 1440dp: the column and its alignment, the three side cards, the scrolled header's filter button.
- **Builds on** `web-shell` (the sky, `WebChromeMaxWidth`, `webChromeMargin`), the feed's cards (`FeedUi.kt`) and goals' This week. Web only: Android and desktop keep their layouts, and iOS draws its own.
- **Recorded:** the direction goes into the shell's surface brief (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, whose deferred list names this phase), and the change gets a row in `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it, its verdict recorded in the brief, and DESIGN.md's "Web shell" and "Wide windows" updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: content alignment with the heading, and the header's filter button once scrolled.
- `feed/feed-cards`: the web's wide layout, with the side column beside the cards.

## Impact

- **UI:** `FeedUi.kt` (a side pane on the web, like `ListScreen`'s `sidePane`), `ReadableList`/`readableWidth` alignment under `LocalWebChrome`, `WebHeader` (filter button), `WebPage` carrying header extras.
- **Presenter:** the feed's state gains the week's figures and the athlete's clubs, from the goals and clubs repositories.
- **Depends on** `web-shell` (archive it first, so `ui/web-shell` exists).
- **Open questions:**
  1. Should every wide web page line up with its heading (leaving the right empty where there is no side column), or only pages with a side column?
  2. Does Your week need goals turned on, or does it show plain weekly totals for everyone?
