# Design

## Context

The Compose shell (`AppShell`) chose a bottom bar, rail or sidebar by width; the web shared desktop's sidebar. Screens draw their own bar through `AppTopBar` inside `AppScaffold`, with `rememberAppTopBarScrollBehavior` (pinned) on the scaffold's nested scroll. The direction came from an Impeccable decision round (approved sketch `.impeccable/mocks/decision/sky.html`, scrolled states in `sky-mid.html` and `sky-scrolled.html`), recorded as the direction contract in `.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`.

## Goals / Non-Goals

**Goals:**
- A website frame on the web without touching any screen's code beyond the feed's duplicate Add.
- The sky belongs to the page (it scrolls with it); the header belongs to the site (it stays).

**Non-Goals:**
- The feed's side column, aligning content with the heading, a sky over Settings' split, ranges from data, a footer on loading and error pages, the signed-out site: the follow-up changes.
- Any change to Android, desktop or iOS.

## Decisions

- **One composition local, provided by the shell.** `LocalWebChrome` (null by default) carries a `WebChrome` holding the shown page. `AppTopBar` draws `SkyTopBar` instead of Material's bar when it is set, and `rememberAppTopBarScrollBehavior` returns exit-until-collapsed instead of pinned. Screens already pass their scroll behaviour and nested scroll, so every screen gets the sky and its scrolling with no change. Alternative considered: a shell-drawn heading fed by each screen, which would need every screen to report its title and actions.
- **Scroll away, don't squash.** `SkyTopBar` is a custom layout: it measures its full height, sets the bar state's offset limit to minus that, lays out at full height plus the offset and places its content at the offset, clipped. Material's large bar shrinks its title instead, which is not what a website does.
- **The page tells the header its title.** Each `SkyTopBar` registers a `WebPage` (title, title menu, bar state) with the chrome in a `DisposableEffect`, clearing it only if still registered, so the outgoing page of a transition can't clear the incoming one. The header shows the title past 70% collapsed and fades it in over the rest.
- **Ranges at a fixed scale.** The two ranges are point lists over a 1440dp span (`y` a fraction of the band's height), drawn as straight slopes with each corner rounded over 16% of the slopes beside it (the approved "eased" peaks), centred and repeated across wider windows. A fraction-of-width mapping squeezed them into spikes on phones.
- **Footer as the last item.** `ListScreen` and `ReadableScrollColumn` end with `WebChromeFooter` when the chrome is set; the footer widens itself past the column's side padding with a layout modifier so it spans the window. Its links come from the shell through `WebChrome.footer`, keeping the design system free of app types.
- **Settings' panes opt out.** The list-detail decoration provides `LocalWebChrome provides null` to both panes until `settings-split-heading`.

## Risks / Trade-offs

- A page whose content isn't a `ListScreen` or `ReadableScrollColumn` (loading and error states, custom layouts) has no footer → `web-footer-everywhere`.
- Two scroll behaviours by platform mean a screen's bar behaves differently on web and desktop; covered by the scroll behaviour being chosen in one place.
- No web-specific screenshot coverage: the screenshot suite renders Android; the web look is checked in the browser and by a UI test (tasks).
