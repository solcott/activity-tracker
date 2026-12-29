# Design

## Context

See proposal.md for why. What shapes the approach:

- Compose draws every card through `AppCard` (an outlined `Surface`) or `AppStripCard` over it. Pages place them 12dp apart in lazy lists, and rows inside reach the card's edges with `HighlightPlacement.Fill`, relying on the card's clip.
- iOS draws a card as a section of an inset grouped `List` with `cardSpacing()`, or as `AppCard` in a stack.
- The dusk palette already exists on both platforms (`ShellPalette`, `shellColors()`, `ShellColors.swift`) with white and muted-white text roles.
- Nothing is in production, so a half-moved app between groups harms nobody.
- Mocks: `.impeccable/mocks/decision/open-page.html` (working material, not committed).

## Goals / Non-Goals

**Goals:** one grouping vocabulary, enforced so cards don't creep back; each group of screens landable on its own; the same rhythm on every platform.

**Non-Goals:** renaming the word "card" in the specs, code names or tests. A "card" there names a group of content (the training load card, a feed card); after this change it says nothing about a border. Renaming would touch hundreds of requirements for no behaviour.

## Decisions

**New components, then delete the old one.** `AppGroup` (a heading slot, content on the page's 16dp gutter, the section gap above) and `AppRowGroup` (the same for rows split by hairlines) join the design system, with `AppTile` for the listed exceptions. Screens move to them group by group, and the last task deletes `AppCard` and `AppStripCard`. The alternative, making `AppCard` draw nothing, moves every screen at once but keeps card padding inside page padding, doubles the gutters and leaves screens that were never looked at.

**A ratchet, not a promise.** A detekt rule, `NoCardSurface`, reports `AppCard`, `AppStripCard` and a bordered `Surface` in feature code, except in the files its `allowed` list in `detekt.yml` names, today's users. A group's last step takes its files off the list, so it only shrinks. The repo has no detekt baselines, and starting them would hide other findings too.

**Rhythm.** Section headings go from `titleSmall` to `titleLarge` (20/26, semibold), 40dp above and 10dp below. Subheadings inside a section stay `titleSmall`. Hairlines split rows of one group and feed items, and nothing else. Spacing replaces the box, so these are tokens (`PageRhythm`) rather than literals.

**Rows.** With no card to clip them, rows take the rounded highlight that lists use today, reaching 12dp past the text into the gutter. `AppGroup` tells its rows they are on the page, so `HighlightPlacement.Fill` draws that way there and rows move over unedited; the placement goes with `AppCard`.

**What keeps a surface.** The four cases in `ui/card-pages`. A group of controls on a form isn't one of them: strips sit on the page.

**The activity header.** `ActivityHeader` replaces `LogbookPanel` and takes `MediaMosaic` in. It provides a dusk colour scheme to its subtree (white text, `ridgeline-violet-dark` for marks), the same in light and dark, so the effort pictures draw on it unchanged. Map tiles keep the page's own scheme, since they follow the basemap. A picture of a place (map, photos) leads on a phone; an effort picture follows the figures, because the title says what the bars mean.

**The status bar and app bar sit on the header.** The bar takes the dusk ground while the header is under it and the page's ground once it has gone, as the phone sky does. `TabSky`'s light status bar icons are reused.

**Wide layout.** The 400dp leading side pane becomes a trailing column of the same width under the header, so All data still opens in it. The header scrolls away and the column then stays in view. Leading charts read as the page's body, with the talk beside them.

**The framed picture.** The first build ran the wide header's picture to the window's edge. On a wide window a map became a slab with no relation to the columns under it, and an upright photo a cropped strip. It is now a rounded frame over the trailing column, 270 to 360dp tall, and a lone upright photo keeps its shape (`HeaderFrame`): the map takes what's left, or the violet does.

**Telling items apart.** Hairlines between feed items read as one long page. A 10dp grey band (`AppItemBand`) splits them, and titles go up to the group heading's size. Cards again was the alternative, and what this change is leaving.

**Charts on a panel.** With no card behind it a chart ran into the page. `AppChartPanel` gives it a tile's grey, called where a full chart is drawn rather than inside the chart, so sparklines, tiles and the header's picture stay as they are.

**No back button on the web.** The browser has one. `AppTopBar` draws none there and still hands its back to Escape; `BrowserHistorySync` sends the browser's Back down the same path, and steps the history forward again when the page stays, so a form still asks before losing changes.

**The web's frame belongs to each page.** The shell used to frame whatever was on top, so the page under an opening form lost its header, margins and violet while it was still showing. `PageFrame` frames each page by its own screen, inside the page change, and the header is drawn over them and fades with it.

**Web.** The title and sport icon are the page's heading, level with its actions, and the header leaves them out. The header draws on the sky's colours there instead of dusk and the ranges are left out. Two violet bands with a mountain range between them was the alternative.

**iOS.** Content pages (feed, activity, profile, places, clubs, gear items, goals) use a plain `List` on the system background with the shared rhythm. Settings and forms keep `insetGrouped`: it's the platform's own idiom, has no outline, and DESIGN.md already says iOS shouldn't look like Material.

**Order.** Foundation, activity page, feed, then the groups of `.impeccable/redesign-status.md`. The two screens the user chose from come first, so the direction is judged on real screens before the rest follows.

**Views, values and filters are three controls.** One outlined control did all three jobs. The test for a call site: it swaps the page's content, it's a tab; it sets something the app keeps, sends or measures by, it's a radio; it only narrows the list under it, it's a chip.

| Job | Today's uses | Android, desktop, web |
|---|---|---|
| View | Clubs home, a club's five views, Manage club, Profile | `AppTabs` |
| Value | units, settings, AI use, event answer, trim axis, reps or time, trail status, export format, duplicates, new devices, goal and club forms, report destination, vouching | `AppChoiceRow` |
| Filter | Everyone or Following on a board, a venue's sport | `AppFilterChip` |

This reverses DESIGN.md's "never underline tabs", written when every group was a box. On an open page the hairline is already the divider, and tabs read as neither filters nor settings.

**No more controls than before.** `AppTabs` replaces both `AppSegmentedControl` for views and `AppViewRow`, over Material's scrollable tab row, keeping the row's edge fades and scroll to the chosen one. `AppChoiceRow` lives beside `AppChoiceList` and draws the same radio, so a choice looks alike in a row and in a list. Both outlined controls are deleted, and `UseAdaptiveComponents` points at the new pair.

**A row of radios stacks as a whole.** `AppChoiceRow` measures its labels and turns into a column when one doesn't fit, which also replaces the menu chip the duplicate choice falls back to at large text. An event's bottom bar spreads its answers over the width, equally while each label fits a third; "Not going" doesn't on a 360dp phone, so there each takes what it needs. Tab reaches each choice and arrows move focus without choosing, as now, so passing over a value never saves it.

**iOS stays Apple's.** One modifier on the segmented `Picker` holds it to 420pt and swaps it for a menu at accessibility sizes, since the system's control doesn't grow with text. A club's five views put the same `Picker` at its natural width in a sideways `ScrollView`, replacing the capsules in `ClubViewRow`. A copy of the control in our own drawing was the alternative, and would drift from the system's.

## Risks / Trade-offs

- [Radios are quieter than a filled segment, and an event's answer is its page's main action] → The bar spreads them over its width at 48dp, with the chosen one violet and bold. It's in the group 4 check with the user.

- [Without boxes, dense pages blur together] → Section gap and heading size are fixed tokens. Trail pages and Club are the densest, so each is reviewed on a phone before its group lands.
- [Thousands of re-recorded references can hide a regression] → Re-record per group, never all at once, and read the changed images of each group at phone and wide widths, light and dark, and at large text.
- [Charts and grouped tiles on dusk may miss contrast] → Contrast tests cover the header's text, marks and audience badges on both dusk and sky colours.
- [Other work adds cards meanwhile] → The detekt rule fails new ones from the first group on.
- [Active changes touch the same screens (`manual-dive-details`, `manual-pool-swims`, `correct-recordings`)] → Each group starts from current main. The Edit and Add activity group goes late.

## Migration Plan

Each group lands alone with its screenshots and docs. Reverting a group reverts its commits, since old and new components live side by side until the last group.
