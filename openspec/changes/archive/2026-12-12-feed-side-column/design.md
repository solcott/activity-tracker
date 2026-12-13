# Design

## Context

See proposal.md, and the "Side column round" in the shell's surface brief (`lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`) for this change's verdict.

**Today:**
- **The feed:** `FeedUi.kt` lays its cards in `ReadableList`, which centres a 720dp column by padding each side `(maxWidth - 720) / 2`. Forms take `Modifier.readableWidth()`, centred the same way. `ListScreen` already lays a 400dp `sidePane` beside its list on Expanded windows, each scrolling on its own.
- **The web shell:** `WebChrome` gives the page its sky. Headings start at `webChromeMargin` inside `WebChromeMaxWidth` (1104dp: the 1040dp page plus margins), so a centred 720dp column starts well right of the heading. `WebPage` carries the title, title menu and bar state the pinned header shows once scrolled.
- **The feed's filters:** a SubCircuit (`FeedFilterScreen`) whose UI draws chips in the sky's subtitle slot, and whose `Changed` outer event the feed turns into `FeedEvent.FilterChanged`.
- **Events:** `ClubEventRepository.upcoming()` reads `club.getUpcomingEvents` across the athlete's clubs. `ClubRepository.myClubs()` lists their clubs.
- **From earlier changes:** `athlete-week-summary` gives the week (`AthleteWeek`), and `app-shell-foundation` its card. `desktop-shell-dock`'s `SearchHandoff` puts a query into Search.
- **iOS:** `FeedPage` draws the feed natively. `SidePane` (`Design/`) asks `sidePaneFits` (840 by 500 points).

## Goals / Non-Goals

**Goals:**
- The own feed's side column on every platform.
- On the web: every wide page under its heading, the web column's four cards, and the scrolled header's filter button.

**Non-Goals:**
- Side columns on other pages.
- Suggestions: the AppView has no suggestions query, and adding one is out of scope.
- Changing what the feed lists.

## Decisions

### The feed's state gains the column, loaded only when shown

`FeedState` gains `side: FeedSide`, holding:
- `upcoming: ContentState<ImmutableList<UpcomingClubEvent>>`, the first three of `upcoming()`;
- `clubs: ContentState<ImmutableList<ClubViewBasic>>` for the web;
- `find: TextFieldState`.

The UI says whether a column shows with `FeedEvent.SideShown(Boolean)`. The presenter starts the two loads only once it's true, so phones make no requests. Both loads are `produceRetainedContentState`, so they show at once when the athlete comes back and retry on their own Retry. `FeedEvent.Find` submits the query through `SearchHandoff` and goes to the Search tab (`navigator.resetRoot` on Search's root, as the shell's tab switch does).

`FeedSide` is in the feed's `-api`, with a `FeedSideTexts` object for its words and each event row's date (`DateText`), shared with iOS.

### Compose: one `FeedSideColumn`, two placements

`FeedSideColumn` (feed `-ui`) draws the cards from `FeedSide`, taking a `web: Boolean` that adds Your week and Your clubs on top.
- **Android and desktop:** at `WindowWidth.Expanded`, the feed lays out as `ListScreen`'s side pane does: the list, then a 400dp column scrolling on its own. The pane code moves from `ListScreen`'s private `ListWithPane` into `:app-common-ui` as `WithSidePane` so the feed (which isn't a `ListScreen`) shares it.
- **Web:** see below.

### The web: content starts under the heading

`ReadableList` and `readableWidth` ask a new `LocalContentAlignment` (`ui/adaptive`), which the web shell provides as `Start(margin)` from 840dp and leaves `Center` everywhere else:
- **Start:** the list pads left by the shell's margin plus half the difference between `WebChromeMaxWidth` and the window, capped as the heading is, so the column's left edge is the heading's.
- **Center:** today's padding, so the apps are unchanged.

On the web feed the column stands in the 1040dp page right of the 720dp cards, 296dp wide (1040 − 720 − 24 of gap). That's narrower than the apps' 400dp pane, since the web's page width is fixed.

**Rising with the sky:** the column is drawn over the list, in a `Box`. Its top follows the list's first item while the sky is on screen (`listState.firstVisibleItemScrollOffset` while index 0 shows), then stays at the header's foot. So it rises with the sky and then stays in view. If it is taller than the window below the header, it scrolls on its own.

### The scrolled header's filter button

`WebPage` gains `headerExtra: (@Composable () -> Unit)?`, which the header draws after the title once the title shows. The feed sets it to `FeedFilterButton`, a single `AppMenuChip` labelled by `FeedFilterTexts.summary(filter)` ("All types · Any time"). It opens a menu built from the same `FeedFilterState` choices the sky's chips offer (types, then times), sending the same filter events. The sub-screen's state is the one the sky's chips draw, read through the record, so the two never disagree.

### iOS

`FeedPage` lays an `HStack` when `SidePane` fits:
- the list, unchanged, with Your week at its head;
- a 400-point `ScrollView` of `FeedSideView`: Coming up rows as `AppItemRow`s, Find athletes an `AppTextField` over `side.find` that sends `Find` on submit.

It sends `SideShown` as `SidePane`'s answer changes.

### As built

Where the build departs from the decisions above:
- **Clubs load everywhere.** The column reads the athlete's clubs on every platform, not only the web, so Coming up can step aside when they have none (`FeedSide.showsComingUp`); Your clubs still shows only on the web.
- **A narrower wide web window.** Between 840dp and the full 1104dp row, the cards shrink to `min(720, page − 320)` (`readableSpan`'s `reserve`), so the 296dp column and its 24dp gap always fit beside them rather than overlapping.
- **The header's extra is `WebChrome`'s.** There is no `WebPage` type: the extra is `WebChrome.headerExtra`, set by `WebHeaderExtra { }` from a screen and drawn by `WebChromeTitle` after the scrolled-in title, so `WebHeader.kt` is untouched.
- **The web's week lives in the column.** On the web Your week shows only at the column's head (compact, opening Goals); a narrow web feed, with no column, has no week card, since the sky's ranges already show the week.
- **Find on iOS.** `resetRoot(AthleteSearchScreen)` reaches the Search tab through the host: `TabStack.resetRoot` to another tab's root asks `SessionHost` to show that tab (`switchTab`) instead of replacing its own stack.
- **iOS's pane.** `FeedSideView` is an inset grouped `List` of the two sections (Coming up's rows `AppItemRow`s, Find athletes a bare `AppTextField` with its line as the section's footer), on the trailing side of `SidePaneStack`; the page sends `SideShown(true)` once the pane shows and never sends false, since the loads, once started, stay.
- **Coming up's line** is one Kotlin rule, `FeedSideTexts.summary` ("Wed, Jun 3 · Lone Peak Riders"), which both UIs draw.
- From the finish review:
  - `readableSpan` takes an `inset`, so a list or form whose items pad their cards in still has the cards' edges under the heading.
  - A form's save bar stands in the same column on the web.
  - Beside the apps' side pane, Record floats over the list's corner, not the window's.
  - Coming up fails with its own `LoadUpcomingEvents`.

## Risks / Trade-offs

- **Every web page moves left.** Pages built assuming centring (forms with side-by-side fields, a page's own side pane) could look off. **Mitigation:** the finish review checks every top page at 1,280dp, and pages beside another (Settings' split) keep their own layout, since `LocalWebChrome` is null there.
- **Upcoming events cost a request when the column shows.** That's one cached query, retained across returns.
- **The web column overlaps the list's scrollbar zone.** **Mitigation:** the list's scrollbar sits at the window's edge, right of the column.

## Migration Plan

UI and presenter only, with no data change. Android screenshot references change for the feed at its Expanded size and for every web-look preview at wide sizes (the alignment). Update them with `updateDebugScreenshotTestDefaultTestSuite` after looking. iOS gets new snapshots of the iPad feed.
