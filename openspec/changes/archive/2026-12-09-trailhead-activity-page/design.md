# Design

## Context

See proposal.md for why. On 2026-12-09 the user chose the **Logbook panel** from two mockups (`.impeccable/mocks/activity/logbook.html`, beside `same-bones.html`).

The user's answers in that round:
- **What leads:** the mosaic and the figures. The mosaic stays as it is.
- **Likes and comments:** stay high, right after the figures. This holds the 2026-11-24 choice.
- **Sign look:** a neutral panel shaped like the place sign, not the sign's colours.

What the approach builds on:
- **The header and hero are separate today.** Compose: `Header` and `HeroCard` in `ActivityDetailUi.kt`. iOS: `ActivityHeader` and the hero rows in `ActivityPage.swift`.
  - The header holds the moderation notice, the author (violet) and visibility, the club event line, the start, the title, the sport and device, the dive site line, the description, the recordings and members, the combine banner, errors and notices.
  - The hero is `ActivityPageContent.hero`, at most six `Figure`s by sport (`HeroRow`).
- **Section jumps already come from Kotlin.** `ActivityPageTexts.jumps(page)` gives the `PageJump`s, with each one's key, label and card.
  - Both UIs draw them as chips: Compose `StickyJumps`, then `SectionChips` (`AppFilterChip`) in `ActivityDataUi.kt`; iOS `SectionChips` (`AppChip`) in `ActivityDataView.swift`.
  - The page pins them once the mosaic scrolls away. All data keeps them above its list.
- **The title rule exists.** The Headline Names The Page Rule came with `trailhead-place-pages`: `rememberHeadlineGone(listState)` and `AppTopBar(titleShown)` in Compose, and `headlineTitle(_:headlineBottom:)` on iOS.
- **The story needs no new data.**
  - Segment PRs: an effort's `best` (`EffortTexts.pr`) across `state.segments`.
  - Segments: how many distinct segments have efforts.
  - Who it was with: `state.partners`.
- **Concurrent work.** Another session has uncommitted edits to `ActivityDetailScreen.kt`, `ActivityDetailUi.kt` and the place pages' shared layout (`PlacePageLayout.kt`). Building starts only once those are committed, and builds on them.

## Goals / Non-Goals

**Goals:**
- One logbook panel component per platform. It merges the header's identity lines and the hero into one block under the mosaic.
- The bar title follows the panel's title, as the Headline Names The Page Rule says.
- One section bar pattern, defined in DESIGN.md, replaces the chips on the activity page and on All data, on both UIs.
- The author's name is no longer violet. It's not an action colour on a name.

**Non-Goals:**
- No new data, query or presenter loading.
- The mosaic, the social card, the metric cards, strips, tables, Together with, segments and lifts keep their contents and order.
- The feed card keeps its own header. It's the page in brief, and it doesn't take the panel.
- The place sign and its colours are unchanged. The panel never uses park brown, asphalt, the centre-line yellow or dive navy.
- The import preview, which draws the page's sections, takes the panel for its preview but adds nothing else.

## Decisions

### The panel's lines are chosen in Kotlin, once
- **`ActivityLogbook`** in `feature/detail/api`, built by `ActivityPageTexts.logbook(page)`, gives:
  - the kicker: the sport's icon token, the sport label and the start as `StartText`;
  - the visibility;
  - the title (`heading`);
  - the author's name and DID;
  - the device line;
  - the hero figures (`page.hero`);
  - the story items.
- **Story items:** each `LogbookStory` is a kind (`Prs`, `Segments`, `With`), its `AppText` and the `PageJump` key it opens.
  - Items with nothing to say are left out. "2 PRs" needs a PR; "with Bob" or "with Bob and 2 others" needs partners.
  - Both UIs draw the list as given, so Swift never counts PRs.
- **Alternative rejected:** each UI composing the panel from the state's fields. The story's counting and order would be written twice.

### The panel is a component per platform
- **Components:** `LogbookPanel` in `feature/detail/ui` and `LogbookPanelView` in `iosApp/iosApp/Screens`. The panel is the activity page's alone, so it lives with the page, not in the design system.
- **Drawing:**
  - A white card with the hairline outline at 16px, its top edge drawn as a 5px ink rule (`onSurface`; iOS `.primary`) inside the card's shape.
  - **The head:**
    - The kicker in label small caps with 0.08em tracking, ink muted, led by the sport icon at 16px, with the visibility badge trailing.
    - The title in `headlineSmall` semibold (iOS title2), the page's heading.
    - The author line: a 22px avatar, the name in ink semibold, and "· device" muted. Tapping the name opens the profile through a quiet highlight, never violet.
  - **The head's other lines** follow the author in today's order: club event, dive site, description. Recordings, members, the combine banner, errors and notices stay outside the panel, right after it, as rows of the page. They're about managing the recording, not the effort.
  - **The figures:** a ruled grid under a full-width hairline. Three columns on a phone, split by 1px Outline Variant lines. Each cell is a Stat Block. With three figures or fewer, one row of larger Stat Blocks, as "Little data" says. With none, no grid.
  - **The story foot:** under a 1px dashed Outline line, the items in one wrapping row, each an icon and its text in label medium. A PR icon is amber, the kudos colour, since a PR is an achievement; everything else is ink. Each item is a button that jumps to its section.
- **Dark scheme:** the same roles, so the rule is the light ink of dark mode. No fixed colours.
- **Accessibility:**
  - The title is the page's heading (`semantics { heading() }`; iOS `.accessibilityAddTraits(.isHeader)`).
  - The figures grid reads as one group of "value unit label" lines.
  - The kicker reads as "Ride, yesterday at 7:12 AM, Followers".

### The bar title follows the panel's title
- **Compose:** the page passes `rememberHeadlineGone(listState)` for the panel's title to `AppTopBar(titleShown)`. The bar shows the sport icon and title only once the panel's title has scrolled away.
- **iOS:** `headlineTitle(_:headlineBottom:)`, as the place pages use.
- **Wide windows:** in the side pane the panel never leaves the screen with the cards, so the title stays hidden while the pane shows it. The pane scrolls on its own, so its scroll position decides.

### One section bar replaces the chips
- **What it shows:** a bar pinned under the top bar. On its leading side, two lines: the place ("Section 2 of 9", muted label) over the name of the section in view (title medium). On its trailing side, a Sections button in the primary colour with a chevron.
- **How it works:**
  - The button opens the platform's menu of the jumps, the one in view checked. Choosing one scrolls there and opens a strip it names, as a chip does today.
  - The bar's background is the page's, with the hairline under it once content scrolls beneath it.
- **Components:** `SectionBar` in `feature/detail/ui`, replacing `SectionChips` and the `StickyJumps` chips. On iOS, `SectionBar` in `ActivityDataView.swift`, replacing `SectionChips`. Labels and order still come from `ActivityPageTexts.jumps` and All data's sections.
- **On the page:** it appears once the panel has scrolled away, below 840dp, where the chips do today.
- **On All data:** it shows from the top, since All data has no panel, naming its sections.
- **Why a menu, not a row:** the critique's complaint was chips that scroll off the edge and read as filters. A menu holds any number of sections, says where you are, and uses no filter vocabulary.
- **Alternative rejected:** the "Jump to" button alone in the bar (the Same bones mockup). The user chose the pinned section name, which also says where you are.

### What leaves the page
- **Compose:** `HeroCard` as its own card, and the header's author row and type row. Their content moves into the panel.
- **iOS:** the same parts of `ActivityHeader`.
- **Chips:** `SectionChips` on both platforms, with its `AppFilterChip` and `AppChip` use here. Other screens' chips are untouched.
- **Fixtures:** the samples keep their names. Screenshot references and iOS snapshots are re-recorded, not renamed.

## Risks / Trade-offs

- **[Risk] The panel reads as a place sign.** → It keeps the page's neutrals, outline and corner. Only its shape echoes the sign: kicker, name, figures. DESIGN.md names it a separate component, and the Sign Colours Stay On Signs Rule stays.
- **[Risk] A ruled three-column grid at the largest text sizes.** → Cells wrap their labels, as "Readable figures" requires. From the accessibility text sizes the grid drops to two columns (iOS `dynamicTypeSize >= .accessibility1`; Compose font scale 1.5 or more).
- **[Trade-off] The header's management lines move out of the panel.** Recordings, members and the combine banner now sit between the panel and the social card. They show only to the owner or on a combined activity, so most viewers see the panel run straight into likes.
- **[Risk] Many references change.** → Re-record the activity page's and All data's references and snapshots in their own commits, after looking at them.

## Migration Plan

UI only. It ships with the app and needs no data migration. Reverting the commits restores the old page.

## Open Questions

- None that block the build. Whether the feed card later takes a compact panel is a question for another change.
