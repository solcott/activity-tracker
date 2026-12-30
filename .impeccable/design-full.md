---
name: Activity Tracker
description: Track your training and find where to go, natively on every platform.
colors:
  ridgeline-violet: "#5B3FC4"
  ridgeline-violet-dark: "#CABEFF"
  ridgeline-violet-container: "#E6DEFF"
  ridgeline-violet-container-dark: "#4929B2"
  dusk-slate: "#605B71"
  dusk-slate-container: "#E6DFF9"
  blaze-amber: "#7C5800"
  blaze-amber-dark: "#F5B83D"
  blaze-amber-container: "#FFDEA8"
  paper-grey: "#FAFAFA"
  card-white: "#FFFFFF"
  surface-container: "#EEEEEE"
  surface-container-highest: "#E2E2E2"
  ink: "#1C1C1C"
  ink-muted: "#474747"
  outline: "#757575"
  outline-variant: "#C6C6C6"
  night-ground: "#141316"
  night-container: "#201F23"
  night-ink: "#E6E1E6"
  night-outline-variant: "#48454E"
  error: "#BA1A1A"
  error-dark: "#FFB4AB"
  trail-easiest: "#FFFFFF"
  trail-easiest-casing: "#424242"
  trail-easy: "#2E7D32"
  trail-intermediate: "#1565C0"
  trail-difficult: "#111111"
  trail-unrated: "#757575"
  route-start: "#43A047"
  route-end: "#E53935"
  route-break: "#FFA000"
  web-sky: "#5B3FC4"
  web-sky-dark: "#33267A"
  web-far-range: "#7C63DC"
  web-far-range-dark: "#4A3A9E"
  web-near-range: "#B9A8FF"
  web-near-range-dark: "#6E5AC8"
  web-dusk: "#2B2140"
  web-dusk-dark: "#1F1830"
typography:
  display:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "34px"
    fontWeight: 600
    lineHeight: "40px"
    letterSpacing: "-0.3px"
  headline:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "22px"
    fontWeight: 600
    lineHeight: "28px"
    letterSpacing: "-0.2px"
  title:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 600
    lineHeight: "22px"
  body:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: "20px"
  label:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 500
    lineHeight: "16px"
rounded:
  xs: "4px"
  sm: "6px"
  md: "8px"
  lg: "12px"
  xl: "16px"
  full: "9999px"
spacing:
  hairline: "2px"
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
  xxl: "32px"
components:
  button-primary:
    backgroundColor: "{colors.ridgeline-violet}"
    textColor: "{colors.card-white}"
    rounded: "{rounded.full}"
    padding: "10px 24px"
    height: "40px"
  button-secondary:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ridgeline-violet}"
    rounded: "{rounded.full}"
    padding: "10px 24px"
    height: "40px"
  button-text:
    textColor: "{colors.ridgeline-violet}"
    rounded: "{rounded.full}"
    padding: "10px 12px"
  button-destructive:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.error}"
    rounded: "{rounded.full}"
    padding: "10px 24px"
    height: "40px"
  tile:
    backgroundColor: "{colors.surface-container}"
    rounded: "{rounded.lg}"
    padding: "12px"
  notice:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ink}"
    rounded: "{rounded.xl}"
    padding: "16px"
  numeral:
    backgroundColor: "{colors.surface-container-highest}"
    textColor: "{colors.ink}"
    rounded: "{rounded.full}"
    size: "28px"
  chip-filter:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ink-muted}"
    rounded: "{rounded.md}"
    height: "32px"
  chip-filter-selected:
    backgroundColor: "{colors.dusk-slate-container}"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    height: "32px"
  result-chip:
    textColor: "{colors.ink}"
    rounded: "{rounded.xs}"
    padding: "3px 8px"
  highlight:
    rounded: "{rounded.md}"
    padding: "8px 12px"
    height: "40px"
  highlight-selected:
    backgroundColor: "{colors.dusk-slate-container}"
    rounded: "{rounded.md}"
    padding: "8px 12px"
    height: "40px"
  text-field:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ink}"
    rounded: "{rounded.xs}"
    padding: "16px"
  web-header:
    backgroundColor: "{colors.web-sky}"
    textColor: "{colors.card-white}"
    height: "60px"
  web-add-pill:
    backgroundColor: "{colors.card-white}"
    textColor: "{colors.web-sky}"
    rounded: "{rounded.full}"
    padding: "8px 16px"
  web-footer:
    backgroundColor: "{colors.web-dusk}"
    textColor: "{colors.card-white}"
    padding: "20px 32px 40px"
---

# Design System: Activity Tracker

## Overview

**Creative North Star: "The Trailhead Board"**

### The Trailhead Board

At a trailhead you need the map board to be clear, signed and trustworthy: what's here, how hard it is, where you are. Nothing on it is decorative, and its one loud vocabulary, the green, blue and black of trail signs, is loud because it carries meaning. A place's own page is headed by that sign itself: the park-brown board at a trailhead, the asphalt of a paved path, the navy of a dive flag, the granite of a summit benchmark (Place sign). This system works the same way. The athlete's data (routes, splits, heart rate, segments, ratings) is the content. The chrome around it is calm, neutral and each platform's own, and colour shows up where it says something: the brand violet on actions and selection, amber on kudos, trail-sign colours on difficulty, and a fixed palette for zones and grades.

The system is **adaptive, not uniform**. Android draws Material 3 with Roboto at Material's sizes. Desktop and web draw the same Compose UI with bundled Inter, a denser type scale, tighter corners and 40px touch targets for pointers. The web frames it as a website rather than an app: a pinned violet bar of links, each page's heading in a violet sky over two mountain ranges, and a footer (Web shell, under Components). iOS draws every screen natively in SwiftUI with SF and system controls, tinted with the same brand colour. Consistency lives in colour, content, terminology and behaviour, never in identical pixels.

The components are native but should grow **sturdy**, like well-made outdoor gear: confident fills on the one main action, clear weights, generous hit areas, and surfaces that read as solid rather than airy. Today they're stock platform controls. That's the floor to build up from, not a ceiling.

**The brand palette is "High country":** Ridgeline Violet with Blaze Amber, dusk over a ridgeline. It replaced the placeholder teal because it stays clear of every semantic palette (trail-sign green and blue, zones, grades, route markers) and of orange. The roles stay as they were: one primary, one warm accent for kudos, plain neutrals.

**Key Characteristics:**
- Data first; chrome recedes into each platform's native idiom.
- One brand colour for actions and selection, one warm accent for kudos.
- Trail-sign colours are the system's only loud colour vocabulary, and they always mean difficulty.
- Flat, outlined surfaces with tonal layering instead of drop shadows.
- Same roles in light and dark; dark is a first-class scheme, not an inversion.
- Layout follows window width (Compact, Medium, Expanded), never the platform.
- Violet sky over mountain ranges opens the web's pages, and on Android and iOS a tab's first page and sign-in. The content under it is the same calm system everywhere; desktop has no sky.

## Colors

The "High country" violet-and-amber brand over plain grey neutrals, beside fixed semantic palettes (trail ratings, zones, grades, route markers) that stay the same whatever the brand becomes. Every role is a full Material 3 tonal set in light and dark, generated from HCT tonal palettes of the violet (hue 294.5) and the amber (hue 81.4) (`ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/theme/Color.kt`). The iOS asset catalog mirrors the brand (`AccentColor`, `LikeColor`) and the semantic palettes (`TrailRating*`, `GradeBand*`).

### Primary
- **Ridgeline Violet** (light `ridgeline-violet`, dark `ridgeline-violet-dark`): the main action, selection, focus, links, the active tab, the main chart line and the athlete's own route line. Its container tone fills selected and emphasised areas, such as the active sidebar item. On iOS it's the app's `AccentColor`, the tint for every system control, with `OnAccentColor` for labels on it. Keep it clearly violet: drifting toward blue would collide with the Intermediate trail line.

### Secondary
- **Dusk Slate** (`dusk-slate`, `dusk-slate-container`): a desaturated violet-grey for selected chips, secondary containers, a chart's secondary line and quiet emphasis that shouldn't compete with the primary.

### Tertiary
- **Blaze Amber** (light `blaze-amber`, dark `blaze-amber-dark`): likes and highlights, and a chart's first comparison line. Light mode uses the dark amber because the bright one can't be read on light surfaces. On iOS it's `LikeColor`.

#### Amber Is Kudos
Amber goes only where something was given or stands out: a given like or repost, the Mayor's crown, a podium rank, a selected segment among violet lines, a highlighted stretch of a route. A note that isn't an alarm (a detail "now hidden"), a leader's title or a status label is never amber: it is ink muted, with an icon where it needs one. A PR is never amber either: it is the solid ink badge (Small badges). The full rule is The Amber Is Kudos Rule (Named Rules, below).

### Neutral
- **Paper Grey** (`paper-grey`): the light background and surface. Plain grey, deliberately not violet-tinted.
- **Card White** (`card-white`): the lowest surface container, and iOS grouped cards on light.
- **Surface Container** (`surface-container`): the middle of the tonal ladder for sheets, bars and wells (`#F4F4F4` low to `#E2E2E2` highest, `surface-container-highest`, which a numeral disc takes).
- **Ink** (`ink`) and **Ink Muted** (`ink-muted`): primary and secondary text.
- **Outline** (`outline`) and **Outline Variant** (`outline-variant`): field strokes and the hairline between rows.
- **Night Ground** (`night-ground`), **Night Container** (`night-container`), **Night Ink** (`night-ink`), **Night Outline Variant** (`night-outline-variant`): the dark scheme's ground, cards, text and hairlines. Dark neutrals keep a faint violet cast, unlike the plain light greys.
- **Error** (`error`, `error-dark`): validation and failure only.

### Semantic palettes (brand-independent)
- **Trail ratings** (`trail-*`): Easiest is a white line on a dark casing, Easy green, Intermediate blue, Difficult black, Extreme a double black line with a white centre, and unrated grey. Every non-Easiest line sits on a white casing so it reads on any basemap. Dark mode brightens green and blue slightly (`#43A047`, `#1E88E5`) and unrated to `#8A8A8A`. Defined once in `TrailRatingColors` and mirrored by `TrailRatingStyle.swift`.
- **Route markers** (`route-start`, `route-end`, `route-break`): green start, red end, amber pause or break.
- **Grade bands**: five steps from green to red for gradient on charts (light `#43A047 → #9E9D24 → #F57F17 → #EF6C00 → #D32F2F`, dark `#81C784 → #D4E157 → #FFD54F → #FFB74D → #E57373`).
- **Place sign** (`PlaceSignColors`; iOS `PlaceSignStyle`): the same in light and dark, since a sign is a sign.
  - **Trail:** park brown `#5A3E2B` with cream `#F3E6C8` lettering, muted `#D9C6A3`, a routed groove, and a cream rating tile.
  - **Paved:** asphalt `#2B2B2B` with white lettering, muted `#C9C9C9`, white edge lines, and a dashed yellow `#F2C200` centre line.
  - **Dive:** navy `#1A3A8F` with white lettering, muted `#C9D4F2`, and the diver-down flag's red `#D21F26` with its white stripe.
  - **Overhead band** (a cave's or cavern's dive sign): deep navy `#10275F` under a white hairline at 14% (`#24FFFFFF`), the title in the sign's white and its line in `#E3E9F8`, each above 7:1.
  - **Summit and pass:** granite `#3D4148` with near-white `#F4F4F2` lettering, muted `#C4C8CE`, faint engraved contour rings (white at 8%, `#14FFFFFF`), and an elevation tile in the lettering's near-white with the glyph and figure in the granite. A white hairline at 20% (`#33FFFFFF`) parts it from a dark sheet.
  - **Steel** (an indoor venue, sites/venues): steel blue-grey `#2C4757` with pale `#EAF1F5` lettering (8.6:1), muted `#B4C8D3` (5.7:1), faint horizontal lines (white at 4%, `#0BFFFFFF`, a 1px line every 16px), and a roof tile and facility chips in the lettering's pale with their glyphs and words in the steel. A white hairline at 20% (`#33FFFFFF`) parts it from a dark sheet.
  - **Tartan** (a running track, segments/lap-tracks): terracotta `#8F3522` with warm white `#FFF4EE` lettering (7.2:1), muted `#F5D5C8`, three white lane lines, and a white hairline at 20% (`#33FFFFFF`) in dark.
  - **Kerb** (a velodrome or circuit): the paved sign's asphalt and lettering, with a band of red `#C8312A` and white kerb blocks in place of the centre line.
  - The name reaches 7:1 on its panel and the kicker 4.5:1. In dark, the paved, dive, summit and venue signs draw a faint white hairline under them to part them from the sheet.

#### Training zones
Seven fixed colours, one per zone tone: recovery grey, then blue, green, yellow, orange, red and purple. Material's 400 tones on a light surface (`#9E9E9E`, `#42A5F5`, `#66BB6A`, `#FFCA28`, `#FFA726`, `#EF5350`, `#AB47BC`) and its 300 tones on a dark one (`#BDBDBD`, `#64B5F6`, `#81C784`, `#FFD54F`, `#FFB74D`, `#E57373`, `#BA68C8`), in `ZoneBars.kt`, with iOS's `ZoneColors.swift` mirroring them. Which tone a zone takes is decided once, in Kotlin's `ZoneTone` (`:core-model`). The same seven colours wherever a zone is drawn: an activity's zone times, a strip's zone bar, the live Heart rate zones card, the settings zone pages' bars and their Z1… swatches. A zone's label stays in the plain text colour beside its swatch, since a yellow label wouldn't read.

#### Semantic Colours Only
Every colour on a screen comes from a theme role or one of the named palettes above, never a literal. The full rule is The Semantic Colours Only Rule (below); its exceptions are the photo viewer's black and the shadow on a mark over a photo.

### Web chrome
The web shell's own colours (`WebChromeColors`: `WebChromeLight`, `WebChromeDark` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/theme/Color.kt`; read through `webChromeColors()`), used by its bar, page headings and footer and by nothing inside a page:
- **Sky** (light `web-sky`, the brand violet itself; dark `web-sky-dark`, deepened so white type keeps its contrast): the pinned bar and each page heading's ground.
- **On sky** (white) and **on sky muted** (white at 80%, about 5:1 on the light sky): the heading, wordmark, current link and You ring; the resting links and a heading's subtitle.
- **Far range** (`web-far-range`, `web-far-range-dark`): the broad, darker range behind.
- **Near range** (`web-near-range`, `web-near-range-dark`): the sharper, lighter range in front, meeting the page.
- **Dusk** (`web-dusk`, `web-dusk-dark`) with white and white at 72% (70% in dark): the footer's band and its words.

### Club grounds
A club's page opens on the club's own colour (Club header). Which of four is picked from its DID, a deep step of its avatar's tone, so a club keeps one colour everywhere: sage (`club-sage`), sand (`club-sand`), slate (`club-slate`) and clay (`club-clay`), the same in light and dark. White reads on all four at 4.5:1 or better, as do the header's muted words. Each has three lighter ranges for its ridge, a step darker in dark so the front one doesn't glare, and one sun, `#F6DDC9`. Kotlin's `ClubHeaderLook` holds them all for both UIs; never a literal in a screen.

### Named Rules

#### The Sign Colours Mean Difficulty Rule
**The Sign Colours Mean Difficulty Rule.** Green, blue and black lines with their casings are reserved for trail ratings. Never use them as decoration, category colour or brand. A club header's sage and slate grounds are the named exception: whole bands of a muted, greyed tone behind white type, never a line, a mark or a chip, so neither reads as a rating.

#### The Sign Colours Stay On Signs Rule
**The Sign Colours Stay On Signs Rule.** Park brown, asphalt, the centre-line yellow, the track tartan and kerb red, dive navy, summit granite, crag sandstone, water's sea glass and venue steel belong to the place sign alone. They never tint a card, chip, button or map line, and nothing else on the page borrows them; a status badge on a sign takes the sign's ink over a faint fill of it, never the theme's colours. Place rows have two marks that stand for a sign rather than borrow from it: a dive site's violet ring and, the one place a sign's colour leaves the sign, a summit's or pass's granite swatch holding its glyph in the sign's ink, with the crag's sandstone, a water spot's sea-glass, a venue's steel and a lap track's surface swatches made the same way (Place row; a track's also marks its row in an activity's Tracks card), so the row reads as the same place as its page. A venue's steel swatch, at 16px, also marks its name on the feed card and in the activity header's story, the one place a sign's colour reaches a card's words, and only beside that venue's name. A route's grade chip is the crag's grade tile in a row (Grade chip), the one chip a sign's colour reaches, and it marks a route's grade alone.

#### The Warning Stays In The Sign Rule
**The Warning Stays In The Sign Rule.** A place's standing danger (a cave's or cavern's overhead environment) is part of its sign, a band in the sign's own deeper colour under its figures, never an error banner, a red or amber alert, or a card of its own. It is the same on every visit, so it reads as the sign's fixed text, not as news; red stays the diver-down flag's, and amber kudos.

#### The Amber Is Kudos Rule
**The Amber Is Kudos Rule.** The warm accent marks likes and highlights: a like, a repost, the Mayor's crown, a podium rank, the selected segment on a Trail page's map and a highlighted stretch of a route (map browse marks its selection with a violet halo instead). It never becomes a second call to action, a warning, a personal record, a leader's title, a status label or a chart's default first series.

#### The Violet Is For Doing Rule
**The Violet Is For Doing Rule.** Ridgeline Violet marks what the viewer can act on or has chosen: actions, links, selection, focus, the main chart line and their own route. It never colours static text: a sport label, a rank, a source note, a change figure, a heading or a fold's caption. Text that only informs is ink or ink muted. The sky (the web shell's, and Android's and iOS's Phone sky) is the one place violet is a ground rather than a mark: it frames the page from outside (its bar and headings, and the web's footer), carries white type, and never reaches into a card, row or control. The two pages that open on a band of colour are the activity's, in dusk or the sky (Activity header), and a club's, the one ground that isn't violet: the club's own (Club header).

#### The Zone Palette Rule
**The Zone Palette Rule.** Zones are drawn in the training-zone palette on every page, settings included. Never as a ramp of the brand colour, so the same zone looks the same wherever it appears.

#### The Semantic Colours Only Rule
**The Semantic Colours Only Rule.** Screens take colour from the theme's roles and the named palettes, never from literals. On iOS that means no `.orange`, `.red` or RGB values in `Screens/`: a failure is `.error` (`iosApp/iosApp/Design/AppColors.swift`: our error red in light, since the system's is too pale for small text on white, and the system's in dark), a warning is muted text with an icon, and a palette (`ZoneColors`, `RouteColors`) lives in `Design/`. Photos are the exception: a full-screen photo viewer sits on black, and a mark over a photo keeps a small shadow so it reads on any picture.

#### The No Orange Primary Rule
**The No Orange Primary Rule.** The brand primary is never orange, in this palette or any future one. Orange may appear only inside semantic palettes (zones, grades, route breaks), where it carries data.

#### The Status Is Ink Rule
**The Status Is Ink Rule.** A status the athlete reads but doesn't act on (GPS signal, a connected sensor, an upload's stage and its progress bar) is ink or ink muted, an icon first and a word when it changes. Only a failure takes the error colour. Status is never violet or amber.

## Typography

**Android:** Roboto at Material 3's default scale.
**Desktop and web:** Inter (bundled, OFL) at a denser scale, which is what the frontmatter records.
**iOS:** SF via the system's text styles, so Dynamic Type works.

**Character:** a neutral grotesque that gets out of the way of numbers. Semibold carries hierarchy and tight negative tracking firms up the larger sizes. There's no display face: the data is the headline.

### Hierarchy (desktop and web)
- **Display** (600, 48 / 40 / 34px, line height 56 / 48 / 40px, tracking −0.5 to −0.3px): rare. Hero numbers and page-level totals.
- **Headline** (600, 30 / 26 / 22px, line height 36 / 32 / 28px, tracking −0.3 to −0.2px): page and section titles.
- **Title** (600, 20px and 15px; 500, 14px): card titles, list row titles, stat labels with weight.
- **Body** (400, 15 / 14 / 12px, line height 22 / 20 / 16px): descriptions, comments and settings summaries. Long text is capped at a readable 720px column (`ReadableMaxWidth`).
- **Label** (500, 14 / 12 / 11px): buttons, chips, axis labels, units.

### Named Rules
**The Numbers Lead Rule.** In a stat, the value is set larger and heavier than its label and unit. Labels are small and muted, so the number is what scans first.

## Layout

Screens lay out by window width, never by platform (`WithWindowWidth`):
- **Compact** (under 600dp): one column, for any phone or a narrow window.
- **Medium** (to 840dp): two columns.
- **Expanded**: a side pane beside the content. A window under 500dp tall is never Expanded, so a phone on its side is Medium.

The navigation shell follows the same widths. Android shows an attached dusk bar on phones and narrow windows (under 600dp), Add floating above it, and a dusk rail with Add at its top on tablets and mid-width windows (Navigation). Desktop never switches to a bar or rail: its inset dusk panel stays at every width, named from 840dp and a column of icons under it (Navigation). The web keeps one website shell at every width instead (Web shell): a pinned bar whose links fold into a menu under 600dp. iOS uses the system `TabView` with a `NavigationStack` per tab. Settings splits into a list beside its page on wide windows.

Spacing runs on a 4px base. In order of use: 8px between related items, 16px for card padding and screen gutters, 12px between groups, 4px for tight pairs, then 24px and 32px for section breaks. Text columns cap at 720px with at least 16px side padding. Density is the platform's own: 48dp touch targets on touch screens, 40dp with a pointer.

### Card pages
A page is open: its groups sit on the page's own background, told apart by space and headings, with no box round any of them. A "card" in these sections names a group of content, never a border.
- **The rhythm** (`PageRhythm`; `AppGroup` and `AppRowGroup` in Compose, the plain list page and `SectionHeader` on iOS): text starts on the 16px gutter; a named group has 40px above its heading and 10px below it; a group with no heading sits 24px from the one before. The group owns the space above it, so a page adds none.
- **Rows:** rows of one group are split by hairlines. Groups never are, and nothing else on a page draws a line but a page's tabs. Items that open pages (activities, posts) are split by a grey band instead.
- **What keeps a surface:** something floating over a map or a page (a sheet, menu, dialog, map selection), tiles in a row that scrolls sideways, an item quoted or embedded in another, a chart's plot, and a notice. It is a fill, never an outline, and never holds another tile.
- **Tiles** (`AppTile`; `AppTileDefaults.color`: Surface Container on light, Surface Container High on dark; iOS `tertiarySystemFill`): a 12px corner, no border, 12px padding.
- **iOS Settings and forms** keep the system's grouped lists and their spacing.
- **Kept by a check:** detekt's `NoCardSurface` fails an outlined surface in a screen.

### Wide windows
Pages that gain a side pane share its measures: a 400dp (400pt on iOS) pane from Expanded (840pt at a regular width on iOS), beside a content area capped at 1040dp for cards and 720dp for a list. Strips go two to a row once their area is 640dp wide. A page with only a list stays one readable column. A pane is never set beside an empty area: once a page knows nothing will fill its content side (an activity with no charts, segments or lifts), it lays out as one readable column instead, deciding only after its loads end so a full page never flips. Explore's map fills its page instead, its 400dp panel floating over it (under Components). In the web shell the same content measures hold under the shell's rows, which are 1104dp at most (the 1040dp content plus 32dp margins each side, 16dp under 600dp), so the bar's wordmark and a heading's title line up with the widest card's edge. From 840dp the web's content starts under the heading rather than centring (`LocalContentAlignment` `Start`, `readableSpan`): a reading list or form stands at the row's start, its cards' left edge the heading's (a column whose content pads its cards in reaches out by that padding, `readableSpan`'s inset), and a form's save bar stands in the same column, while the apps keep centring. Side panes stay inside that row on the web: a list's pane (`ListScreen`'s `sidePane`) is the feed's 296dp column 24dp right of the list (`WebSideColumn`), and a page of two panes (the activity page, a profile, a club) lays both within the row's 1040dp; an edit form's pane (`EditFormScaffold`) is the same 296dp column, Save at its top, staying in view until the form ends. The feed lays a side column beside its cards (feed/feed-cards): on Android and desktop at Expanded, the shared 400dp pane (`WithSidePane`), scrolling on its own and leaving room under its foot for a floating Record; on iOS the same 400pt pane on the trailing side (`FeedSideView`); on the web a 296dp column 24dp right of the cards inside the 1104dp row (the cards giving way to `page − 320` in a narrower window), which rises with the sky, stays under the bar once it has scrolled away, and moves up with the footer. Its cards are 12dp apart, each titled inside: Coming up (the next three events across the athlete's clubs, gone when they have no clubs, "No events coming up" when none is) and Find athletes (a search field that opens Find athletes with the query); on the web Your week (the figures alone, since the sky draws the days, opening Goals) and Your clubs head it.

## Elevation & Depth

Flat and open. Groups of content sit on the page with nothing around them; space and headings do the separating. The few things that keep a surface take one tonal step from the Material ladder (iOS a system fill), not an outline or a drop shadow. Sheets, menus and dialogs take their platform's own elevation and scrim. The one shadow the system adds itself is the web shell's bar: a 6dp shadow that appears once the page's sky has fully scrolled away, since content then passes under the bar; while the sky shows, the bar and the sky are one ground and cast nothing. On iOS, Settings and forms keep the system's grouped-background layering.

### Named Rules
**The Open Page Rule.** Content sits on the page. Don't put an outline, a fill or a shadow round a group to set it apart: give it a heading and the page's space. A hairline splits rows of one group, a grey band one feed item from the next, and nothing else. Platform overlays keep their own shadow, and the web shell's bar its scrolled-under one.

## Shapes

Shapes are rounded and soft, with tighter corners where there's a pointer.
- **Android:** Material 3's default shape scale.
- **Desktop and web:** a pointer scale of 4, 6, 8, 12 and 16px.
- **Tiles and notices:** 12px, continuous on iOS.
- **Buttons:** fully rounded on Android, desktop and web, and the system's bordered shape on iOS. So are the navigation indicators.
- **Interactive highlights:** every other background that answers hover, press or selection (rows, menu items, chips, a title menu, inline links) is one rounded rectangle, the medium shape: 12px on Android, 8px on desktop and web.
- **Fields:** Material's outlined field, with a 4px corner.
- **Ridges:** the web shell's ranges are straight slopes with each peak and valley eased over 0.16 of the slopes either side (Web shell); nothing else in the system draws them.

#### Map lines
Round caps and joins on every line. A trail run is a 3px line in its rating's colour on a 4px casing (`LINE_WIDTH` plus `CASING_EXTRA`, `RatingLegend.kt`; iOS `TrailRatingStyle`), so every rating colour, Easiest's white included, reads on any basemap. A line that isn't a trail (a dive site's outline) has no casing: a 2px line in the outline grey (iOS system grey), and the 3px accent colour once chosen. An activity route is a 3px line with no casing, and 4px on a 1.5px white casing each side when a second route is laid over it (Two routes on one map). A selected run on a Trail page is a 5px line with no casing; in Map browse the selected run keeps its own colour and casing over a wide violet halo instead.

## Components

Native but sturdy. Each platform's own control, tinted with the brand. Every Compose screen builds from the `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive` wrappers (`AppButton`, `AppGroup`, `AppTextField` and the rest), never the raw Material widgets (detekt's `UseAdaptiveComponents`). Every iOS screen builds from `iosApp/iosApp/Design`.

### Buttons
- **Shape:** fully rounded pill (9999px) in Compose; the system's bordered shape on iOS.
- **Primary** (`AppButton`): a filled Ridgeline Violet pill with white label, 40px tall, 24px side padding. On iOS it's `.borderedProminent`. One per screen region: it's the main action.
- **Secondary** (`AppSecondaryButton`): an outlined pill with a violet label. On iOS it's `.bordered`.
- **Text** (`AppTextButton`): a violet label only, for tertiary actions and dialog actions. On iOS it's `.borderless`.
- **Destructive** (`AppDestructiveButton`): see Destructive, below.
- **Icon** (`AppIconButton`): an icon at the minimum touch size, always with a content description, which VoiceOver and TalkBack read.
- **A row's own action** (Unblock, Remove, Add, Invite, Revoke, Stop ignoring, Forget) is an outlined pill at the row's trailing edge. A text button is a row's action only in a dense status row (an upload's Cancel and Send again).
- **A section's action** (Invite people, Post to several) is a text button in the section heading's trailing slot (`AppGroupHeader(trailing:)`, iOS `SectionHeader(trailing:)`).
- **Disabled:** dimmed, and does nothing when tapped.

#### Destructive
An action that deletes or cuts someone off (Block, Leave, Discard, removing a sport's zones) is `AppDestructiveButton`: an outlined pill with its label and 1px outline in the error colour, never filled; disabled, its outline fades to 12%. On iOS it's `AppDestructiveButton`, `.bordered` with the destructive role. It never takes the region's one filled action: beside it, the way out (Done) is outlined. A sheet whose confirm destroys (`AppBottomSheet`'s `destructive`) uses the same pill, and its confirmation says what the action leaves.

### Create actions
Where adding or making something sits depends on how the page is used, never on the redesign that drew it:
- **One floating button, for Add.** Android's Add (`ShellAddFab`, over the bar on every page; heading the rail on a tablet) is the app's only FAB, and its menu holds Record, Manual activity and Import a file, so a stray tap never starts a recording. iOS keeps the same choices in its shell's Add menu; desktop and web don't record.
- **A page's own list:** a page listing things the athlete adds now and then (Feed, Gear, Clubs) offers adding as one add icon in its top bar, named for what it adds ("Add gear", "Create club"), in reach however long the list. Its empty state also offers it as an outlined button under the empty line.
- **Making leads the page:** where making is the viewer's main act (a club's Events for organisers, Discussions for members), the action is the page's one filled button, leading the list.
- **A group's list** that the athlete grows (a collection's items, a gear item's components, Gear's collections, Training zones' sports) ends with the add row (`AppAddRow`; iOS `AddRow`): the add icon and its label in violet as the group's last row, with an optional muted help line. Never a button floating after the group.

### Chips
- **Style** (`AppFilterChip`): Material's filter chip, with an 8px corner and an outline at rest.
- **State:** selected fills with Dusk Slate Container and shows a check. Used for whatever only narrows the list under it: feed, segment and trail filters, a board's Everyone or Following, a venue's sport. On iOS, menu chips (`AppMenuChip`) open a picker.

### Interactive highlight
Every background that changes on hover, press or selection, other than buttons and navigation indicators (which stay pills), is drawn one way (`Modifier.highlight` and `highlightInset`, `AppHighlight` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`).
- **Shape:** the medium shape: 12px on Android, 8px with a pointer. The press and hover layer is clipped to it.
- **Inset:** 12px between the highlight's sides and its content, 8px above and below, and at least the touch target tall (48px touch, 40px pointer). A link inside running text (an author's name, a dive site) keeps its line with 4px above and below instead.
- **Placement:** a row in a padded column or card keeps its text aligned with the heading above it, and its highlight bleeds 12px past the column on each side. A row spanning a list's full width floats its highlight 4px inside the list's edges, so its text sits 16px in, at the screen gutter.
- **Card rows:** see Card rows, below.
- **Fills:** selected is Dusk Slate Container, as a selected chip. A row whose line on a map is under the pointer takes Surface Container High. The athlete's own place on a board keeps its faint violet tint, a "you" marker rather than a selection.
- **Chips** take the shape but keep Material's 8px label inset, since they're 32px compact controls. **Menus** inset each item's highlight 4px from the menu's sides, inside the large shape.
- **Landing:** a page opened at one of its rows (a comment from the Inbox) scrolls it into view a quarter of the way down, already lit in the selected fill as the page appears, and lets the light go after a moment (at once, not faded, with reduced motion). The page never shows its top first: while the rows on the way are laid out it keeps its spinner. A screen reader starts from that row.
- **iOS:** the system list's rows and capsule chips. A selected row in any list has one fill, the system's selected-cell grey (`Color.selectedRow`).

#### Card rows
A row on the page (a toggle or header row, a strip, a gear row, a comment thread's rows) keeps its text on the gutter, and its highlight is the rounded one, reaching 12px past the text on each side. `HighlightPlacement.Row` draws it, with 12px above and below the content. A link in text or a half-width readout keeps the same rounded highlight round itself.

### Cards / Containers
- **A group** has no container (Card pages, under Layout).
- **A tile** is the one surface inside a page: a tonal fill, 12px corners, 12px padding, no border, no shadow. A tile that opens something clips its press layer to its shape.

### Inputs / Fields
- **Style** (`AppTextField`): Material's outlined text field, with the label floating in the stroke and supporting text below. On iOS, `AppTextField` shows a label, the field and explanatory text.
- **Focus:** the stroke thickens and turns Ridgeline Violet.
- **Error:** the stroke and supporting text turn Error. The text says what's wrong ("Enter a number").
- **Searchable choice** (`SearchableMenuField`): a choice among many (a country, a time zone) is a field showing the chosen name; typing part of a name opens a menu of what matches, and closing it puts the chosen name back.

### Lists
- **Style** (`AppListSection`, `AppListRow`): a titled group of rows under a section heading (below). A row has a title, an optional summary of its value, and a chevron when it opens something or a trailing control. On iOS, form rows keep the picker or toggle on one line at the trailing edge while the label wraps.
- **One row, every time:** a row that opens a page ("All data", "History") and a row with a switch ("Approve followers", "Update automatically") are `AppListRow` with a chevron or trailing control, inside a card or a list. Never a hand-built `Row`.
- **Reordering:** a list the athlete puts in order (a collection's items) drags by a handle at each row's trailing end on every platform: Compose's `AppIcon.DragHandle` with `ReorderableColumn` (the Reorderable library), iOS the system's handles in edit mode. Each row also offers Move up and Move down, none past either end, so the order changes without dragging: as accessibility actions, and on Compose in the row's "…" menu (with Remove), which a keyboard reaches.

### Section headings
- **Placement:** a heading that names a group (a card of rows like About or Details, a list's section, a run of cards like Segments) sits above what it names. A strip's title is its own line, and a notice's stays inside it.
- **Style** (`AppGroup` and `AppGroupHeader` in Compose, `AppListSectionTitle` over a list's rows, `SectionHeader` or the system `Section` header on iOS): `titleLarge`, 20/26 semibold (iOS title3 semibold), in the plain text colour, never the brand's violet, on the 16px gutter with the text below it. Screen readers announce it as a heading. A subheading inside a group, a form's fields or a sheet stays `titleSmall` (`AppSectionHeader`). An optional one-line help sits under the title; a note about the whole group goes under it (`AppSectionFooter`, a `Section` footer on iOS). Help about one row (what Add a sport does) is that row's own muted line inside the card, never a footer.
- **Rhythm:** more space above a heading than between it and what it names: 10px below it and 40px above (Card pages, under Layout). The group owns its gap, so a wrapper never adds its own.
- **Every group is named the same way:** a card of rows or strips that names a group has a heading above it, also when its neighbours do. Intro text for a page is a footer-style note under a heading, never a heading's stand-in. On iOS every group header is `SectionHeader` (mixed case; in Settings and forms the system's grouped-list header colour and size, which iOS readers expect), never a bare `Text` in a `Section` header, which the system sets in small caps.
- **No heading inside a group:** a label inside a group (a zone kind, a threshold's name, Photos) is a strip title or a row label, not a `titleSmall` look-alike of a group heading.

### Strips
*Signature component.* The redesigns' main move: a group shows what it holds on one line and opens in place, so a page reads as a summary and every figure is a tap away. Two kinds, one behaviour.
- **Summary strip** (`AppSummaryStrip` in an `AppRowGroup`; iOS `StripLabel` as a `DisclosureGroup`'s label in a grouped `Section`): the title in `bodyLarge` (iOS body), under it a muted summary of at most two lines, then an optional trailing value or `AudienceMark`. Several share a group, split by a 1px Outline Variant hairline (`AppStripDivider`; the list draws it on iOS). At most one is open per group; a strip with an error opens itself. Used for settings, edit forms and grouped details (Edit profile, zones, threshold history, trail details).
- **Figure strip** (`CardHeader` on the page; iOS `FigureStripHeader`): the title in `titleMedium` (iOS headline), the lead figure larger than its label, the second figure muted, then a sparkline or zone bar that fades when it opens. Opening it reveals its chart. Used for metric cards on the activity page.
- **Chevron:** one chevron-down at the trailing edge, turning half a turn when open, in ink muted (iOS `.secondary`). An iOS `DisclosureGroup` takes it from `StripDisclosureStyle`, set once for the app, since the system's arrow points right, as a row that opens a page does. Never two swapped icons, never violet, never on the leading side.
- **Motion:** one spring for every strip (`StripMotion`; iOS `stripMotion`), no bounce. Nothing else animates.
- **Accessibility:** the whole line is one control with the strip's name that says whether it's open.
- **Not a strip:** a tree of sections on a map sheet stays a list; a page link stays a row.

### Choices in a strip
- **Two or three short choices** (Metric / Imperial): radios in a row (`AppChoiceRow`), in the row or in the open strip, with the chosen one's line under it. Each radio and its label is one 48px target, the chosen label is bold, and when one doesn't fit all of them stack. A choice not made yet fills none. iOS: the system's segmented control (`segmentedChoice()`), 420pt at most, which becomes the system's menu at accessibility text sizes.
- **Three or more, or any label that won't fit a phone at large text:** the open strip lists the choices as rows (`AppChoiceList` over Kotlin's `ChoiceOption`s; iOS `ChoiceList`, an inline `Picker` in the strip's `DisclosureGroup`), one per choice, each with a radio (iOS: the picker's check) and a one-line description of what it means (Followers: "People who follow you"). The whole row is the tap target, and labels and lines wrap freely.
- **Unavailable choices** stay in the list, dimmed, with why under their line (a detail wider than new activities: "Wider than who sees new activities"), so the list always shows every choice.
- **Never** a row of choices that cuts a label off or wraps one of them alone, and never the meaning of the choices in a paragraph under them.
- The strip's summary names the current choice. Used on Activity defaults (every audience), Segments & groups (grouping) and Privacy zones (a zone's radius, Hide start and end).

### Explanations
A setting or consent says what it does in one line under its title (`AppExplanation` over Kotlin's `ExplanationText`; iOS `Explanation`). The full explanation (what's shared, with whom, what turning it off deletes) is folded under **More**, a violet text action that opens it in place with the strip motion and turns into Less. The one line is never cut from the full text mid-sentence: it is its own sentence, and More adds to it. While a note applies (Saving…, sign in again), it stands in for the line. A page's intro is a footer-style note under a heading, not a paragraph above the cards. The line is small and muted by default; inside a notice or a numbered row it reads at body size (`style`), and a notice keeps it in ink.

**One More per group.** A group holding several settings whose explanations have more shows More once, at its foot after the settings (`AppExplanationGroup`; iOS `ExplanationGroup` with `ExplanationGroupMore` as the section's row): each setting keeps its one line, and More opens every rest in place, each under its own line, then turns into Less. A row that isn't a setting (Bring in all) stays after it. A group with one explanation keeps More under its line, and two groups never share one: More is never a page footer, which would put a consent's full text away from its switch. While a note stands in for every line, the group shows no More.

**The Unfolded Consequences Rule.** What a destructive action deletes and keeps (Leave Activity Tracker, a device's work when the account left elsewhere) is listed in full and never folded under More.

### Settings search
Settings opens with a search field over its groups (Compose `SearchField`; iOS the system `searchable` in the bar's drawer).
- **What it finds:** a match is any setting on any page, found by its name or by what it controls ("heart" finds Heart rate in Activity defaults and the heart rate zones). The index is Kotlin's `SettingsIndex`; each UI hands it the index in the shown words, so a search finds what the athlete reads, ignoring case and accents, by the start of each word.
- **How matches show:** grouped under their page's name in the list's order, each drawn as the setting itself (its strip, switch or row) from the same parts the pages use, so it can be changed in the results without opening the page, and saves, waits and fails as there. A match that is a page opens it.
- **Nothing matches:** one line saying so, and Clear search.

### AI use
Settings → AI use (profile/ai-preference) says whether AI services may use what the athlete shares here, as a request they may honour, never a lock.
- **The choices** are a group under the page's intro (its one line and More): Allow, Don't allow and No preference as described rows (`AppChoiceList`; iOS `ChoiceList`), each saved the moment it's chosen, with Saving… under them while it saves. When Advanced has set the uses apart, no row is marked and the note under them says why; the Settings row reads Mixed.
- **Advanced** is a summary strip below, naming the same state, that opens to Training, Inference, Synthetic content and Embeddings, each Allow / Don't allow in a row with its line under it, neither chosen while that use isn't said.
- **Another app's account-wide preference** shows first as a notice ("Set for your whole account by another app"), naming what it says of each use, with More saying the page's choices still apply here. It is read only: the app never writes or changes it.

### Privacy zones map
The zones as stored, on a map with 12px corners: each a dashed ink circle (2px, never violet) at its stored, offset centre with its radius, its name on a surface chip at the centre, fitted to every circle whole (`ZonesMap`). Static, so a drag scrolls the page. Where no tiles load (previews, screenshots, the web) the same circles are drawn on a plain tonal ground. No zones, no map.

### Two routes on one map
When a page lays one recording's route over another's (Compare, a duplicate beside what it repeats), the athlete's own route keeps its look and the other is the quieter mark (`RouteMap.second`; Compose `RouteLayers`, iOS `RouteMapView` and `RouteSketch`):
- **The first route**, the one already in the log (or earlier in the import), is the violet line, 4px, on a white casing 1.5px each side, so it stays readable where the two run together.
- **The second**, the file being imported, is a 3px dashed ink line (6 on, 4.5 off, flat caps) drawn under the first: never violet, never a second hue, so where it shows it's the stretch only the file has. The start and end markers sit at its ends.
- **A legend** under the map names each line by a swatch of it, where it is and what recorded it ("In your log · Apple Watch", "This file · Edge 840"), and says "no route" for a side without one.
- **The map is decorative** and static: the group's heading answers what it shows ("87% of the route overlaps"), so screen readers skip it and a drag scrolls the page. With no route on either side the group shows the two recordings' time lanes instead.

### Map browse
Explore (places/explore) is one search for every kind of place, and the map is the page: it fills the area and everything else floats over it (`ExploreUi` over `MapSheetLayout` and `MapBrowseParts` in `:app-common-ui`; iOS `ExploreView`). People are searched on Find athletes, a page of its own opened from Feed and You.
- **The map** runs edge to edge, under the status bar. What floats over it (search and kinds above, the sheet below, a wide window's panel at its leading side) leaves an open part: a place is framed and centred there, and the area listed is what it shows, so a covered place is never "in this area". A full sheet counts as a middle one, so pulling the list up to read it doesn't change it. A chosen or hovered line keeps its own colour on its casing over a wide violet halo (28%), never amber. Recenter sits on the open part's trailing edge where the location can be read.
- **Site marks.** A site shows its outline, muted until it is chosen since violet means chosen here (Map lines), and, at its centre, the mark its row leads with on a plate of the surface colour (26dp; iOS 27pt), ringed in violet while chosen. Marks that would overlap give way to the nearer place; the chosen one never does. Trails keep only their line. The rows carry the marks for a screen reader.
- **Search and kinds** float along a phone's top: a pill search field, then the kinds in one row that scrolls sideways (All, Trails & roads, Dive sites, Crags, Summits, Water, Venues), the chosen one filled. On Android, desktop and web they are the app's filter chips on a floating surface and nothing is a tab or a radio; where there is no touch the row wraps. On iOS they are glass capsules, the chosen one filled with the accent.
- **The sheet** (phones and Medium windows) rests at peek, middle and full, and holds the heading, the filters and the rows. Typing a name raises it to full, since the keyboard would cover a middle one. A full sheet stops under the search and the kinds, never over them.
- **A phone on its side** (600dp or wider and under 500dp tall) is too short for a sheet: the heading and rows stand in a rounded list down the leading side (360dp, or half of a narrower window, 12dp from the edges), a chosen place's card takes the list's place at its foot, and the search and kinds float over the map beside them, which keeps the whole height.
- **The heading** starts the list: "In this area · 12" (the rows shown after the filters; "In this area" alone until they have loaded), or "Results" while a name is searched. Trails & roads' filters are menu chips on its line that say their value ("Sport", then "Ride"), filled while they narrow, wrapping under it when they don't fit. A second chip never repeats the first's word: under Snow it is "Snow type" at All snow (read aloud "Snow type: All snow"), then the kind ("Nordic"). There is no season control: winter-only lines show under every sport that holds one of their groups. A name search's scope is a "This area" chip beside them, and on iOS a segmented This area or Everywhere.
- **Winter only** (segments/segment-browse): a row whose lines are all open in winter alone ends its muted line with " · ", the snowflake glyph (Material `ac_unit`, SF Symbol `snowflake`, 1em, decorative) and "Winter only", all in the line's own muted ink: no blue, and violet and amber stay off it. A row with a summer line among its lines isn't marked; its sports name Snowmobile instead.
- **A chosen place gets a card** in the sheet's place (a phone) or in the map's trailing corner (a wide window, 360dp): the mark and name with a clear button, a muted line of what it is, up to three Stat Blocks in thirds (a trail's Length, Segments and Away; a site's Away; a name result has no Away), and the one filled action, Open ("Open trail", "Open dive site"). The sheet slides away and comes back where it was, its list where it was scrolled. The chosen row stays in the list, marked; a second tap on it opens. On a phone the card carries the sheet's grabber and a pull down closes it, as the clear button does everywhere. It enters and leaves with the strip spring, and the map moves only when the place is off its open part.
- **Amenities** (places/amenities): from street zoom (zoom 14 in; on MapKit a span under 0.03°) the area's amenities of the chosen kind (Trails & roads the trail kinds, Dive sites dive centres and boat launches, All both) are amenity discs on the map, never rows in the list and never in the heading's count. Tapping one shows the card in its amenity form: the tile, the name and the muted line, then the open row's key and value lines, its source line and an outlined Directions, and no Open, since an amenity has no page.
- **Sections** (segments/whitewater-sections): a whitewater section's row and card line read "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments": "Section" in place of "Trail", the class as written, then "Low now", "Runnable now" or "High now" only while its reading is fresh and it has a runnable range, plain muted text like the rest of the line, then its segments; no sport and no one-way wording. Sections list under Trails & roads with Paddle or no sport, never Ride, and under All, and at street zoom under those their rapids are numeral discs and their put-ins, take-outs and portages amenity discs. A rapid's card shows the numeral tile, its name and "Class IV rapid", with no Directions and no Open. One-way paddle lines say "Downstream only" wherever a one-way direction is named.
- **Wide windows:** from Expanded the search, kinds, heading and rows float in one rounded 400dp panel, 16dp from the leading edges, and there is no sheet.
- Android's floating Add steps aside on Explore, where the sheet and card own the bottom edge.
- **An enlarged map** (a segment's, an activity's route) is the map with three Stat Blocks on the page under it, then any data credit, never laid over the map.

### Place row
Every list of places (Explore's rows, dive sites, starred segments) draws a place one way (`PlaceRow` in `:app-common-ui`; `PlaceRow` in `iosApp/iosApp/Design`): the trail-sign swatch (a violet ring for a dive site; for a summit or pass a 22px granite swatch, 5px corners, holding the peak or saddle glyph 10px tall in the sign's ink, `SummitSwatch`; iOS `PlaceMark.summit`; for a crag the same swatch in the crag sign's sandstone holding the carabiner, or a boulder field's boulder, 15px in its cream, `CragSwatch`; iOS `PlaceMark.crag`; for a surf or swim spot the same swatch in the water sign's sea glass holding the wave, kite or swimmer 15px in its foam, `WaterSwatch`; iOS `PlaceMark.water`; for an indoor venue the same swatch in the venue sign's steel holding its lead facility's glyph 15px in its pale ink (the hold for climbing walls or bouldering, the pool's waves, the skate for an ice rink, the track's oval; the roof with no known facility), so a row of venues tells a gym from a pool, `VenueSwatch` and `BrowseMark.Venue`; iOS `PlaceMark.venue` and `VenueSwatch`; for a lap track a 20px rounded square in the board's colour, tartan, asphalt or park brown, holding the lap oval in the sign's ink, with the sign's hairline edge in dark, `TrackSwatch` on both platforms), the name, a muted line of what it is, and how far away it is trailing as value over unit ("0.12" over "km away"), or the item's length on a list that isn't about where you are, then any trailing control (a starred segment's star). A crag's row (sites/crags) reads its kicker's words and area ("Sport · Trad · Crag · Red River Gorge") and trails its grade range over its route or problem count ("5.10a–5.13d" over "142 routes"). In Explore, where every row leads with a mark, an unrated trail's is the grey line the map draws it in (`showUnrated`; iOS `amongSites()`), read as "Unrated"; other lists leave it out. Rows are split by hairlines on the page or the sheet (Card rows); in a lazy list each is an `AppGroupRow`, so a long group is never one composable.
- **A cave's or cavern's line arrow** (sites/cave-dive-sites): every dive site's ring is 22px with a 2.5px violet border, as wide as a summit's swatch, and a cave's or cavern's holds the cave diver's line arrow (`line_arrow`, the arrow a diver clips to the guideline pointing out, 14px in violet). It is unread: the row's line says "Cave · Dive site". On a map (the site's page) the same arrow stands at the site's centre, 17px in a 28px ringed disc of the surface colour with a small shadow (`LineArrowMapMark`), so it reads over any basemap.
- **An amenity's row** (places/amenities): the kind's glyph in ink on a 26px neutral tile (7px corners, the highest surface container; iOS the tertiary system fill), the glyph about 16px inside it, so a wide symbol keeps the same margin as a narrow one (`AmenityTile`). Never a sign colour, violet, amber or a water blue: amenities are reference data beside the place, never a place of their own. The title is the name or, unnamed, the kind ("Drinking water", "Parking"); the muted line is the kind (dropped when a hut's type already names it: "Wilderness hut", never "Hut · Wilderness hut"), then its useful details ("Untreated · Seasonal · May–Oct", "Trailhead · Fee"), then how far it lies from the line more than 50 m off ("Viewpoint · 0.2 km off trail", "off segment"); no line when there's nothing to say. It trails one figure, value over unit: along a line, how far in ("3.2" over "mi in"), or Start or End alone in titleSmall within 150 m of the line's ends; near a site, "6.2" over "mi away". The row reads as one phrase ("Drinking water, seasonal, 3.2 miles in"), and the tile is unread.
- **An amenity's disc** on a map (`AmenityMapMark`, the line arrow mark's family): a 24px disc of the surface colour holding the glyph in ink (about 15px), with the line arrow's small shadow and, unselected, a 1px Outline Variant hairline ring so it holds its edge on a dark basemap. Selected, it takes a 2px violet ring, draws at every zoom and on top of the others, which give way to it (iOS grows it to 30pt with an 18pt glyph). Never read by a screen reader: the rows carry it.
- **A section's swatch** (segments/whitewater-sections): the water swatch in sea glass holding the river glyph in its foam (a spot's holds the wave), in browse rows and anywhere a section is listed (`BrowseMark` river line; iOS `PlaceMark(line:)`).
- **A rapid's row**: the amenity row with the rapid's class numeral (bold, ink) on the same 26px neutral tile in place of a glyph (the rapid glyph when its class is unknown), its name or "Rapid", the muted "Rapid" when named, and how far in trailing; it reads as one phrase ("Class IV rapid, Skull, 8.6 miles in"). Opened, it shows OSM's description and no Directions. Put-ins, take-outs, shared ones and portages are amenity rows with their own glyphs (`ic_amenity_put_in`, `_take_out`, `_put_in_take_out`, `_portage`, shared by both platforms) and words ("Put-in", "Take-out", "Put-in and take-out", "Portage").
- **A rapid's disc** holds its class numeral in ink in place of the glyph; the selected disc's violet ring and priority are the amenity disc's, and where discs crowd the higher class stays and a lower one gives way rather than overlap.

### Mention
A person or a place named with @ in a text (feed/mentions): a comment, an activity's description, a post, a bio, a report's note, a club's thread, a club's description. In the text it is ordinary words in semibold violet (`mentionText`; iOS `MentionedText`): a person's handle with its @ ("@winnie.test"), a place's plain name with none ("Wiggly Woods"). Where the text is read in full each is a link of its own; in a preview that opens as a whole it is only coloured. In the field being written it takes the colour at once on Compose, and on iOS once sent. A mention that isn't served as a link is plain text, with nothing to say why.
- **The list an @ opens** (`UnderMentionList`; iOS `mentionList(_:)`): one card right above the field, over the page, 8px from it, with the page's ground filling that gap under the card and no wider; the field never moves, and a click on a row leaves the cursor in it. On Compose a floating tile (Cards / Containers), at most four and a half rows; on iOS the system's grouped card with hairlines between rows, its corners the system card's, about five. A longer list is always cut through a row, so it shows that it scrolls. As wide as the field with a pointer, as the row on a phone; on an iPad up to 700 points, from the field's leading edge. VoiceOver reads it after the field and Send, so it is reached by going on from the field.
- **A row:** a 36px avatar, or the place's mark centred in the same slot, the name in semibold and one muted line (the handle and their part in the conversation; what the place is, then "On this ride" or how far from it). People first, then places, never under headings: the picture or mark tells them apart, so an unrated trail or segment shows the map's grey line here, where other lists show nothing.
- **The list in a form** (`MentionHost` with `MentionTextField`; iOS `formFoot(_:)` with `MentionField`): the same card, over the foot of the page or sheet instead of over the field: 8px above the keyboard, as wide as the form's cards and keeping clear of what they do at the sides, its rows lined up with theirs, covering the save bar until it closes. The form scrolls so the line being written stays above it, and nothing in the form changes size: a sheet stays as tall as it was. With little height it is as many whole rows as fit, at least one, never one cut. With a pointer it hangs from the field instead, 8px under it, or over it where there's more room, and Enter starts a new line once it's closed.
- **In a text cut short** (a feed card's two lines, a quoted post, the Conditions card, a club's list of threads; `MentionedText` with `maxLines`, iOS `CutMentionedText`): colour alone, since the whole opens as one, and plain where the cut runs through a mention.
- **Someone who won't see it**: one muted line with the eye-off icon under the field (`UnseenLine`), and in an activity's form another right under the choices of who sees it, before any detail's own choices and only while they show, with no icon (`UnseenMentionsUnder`; iOS the strip row's `note` and `VisibilityRows.activityPicker`: "You mention Dana, who won't see it."). Both follow the choice as it changes. Never a warning, and never in the way of Save.
- **Someone who doesn't take the mention** is listed last among people, avatar and name dimmed to half and the reason at full strength ("Only mutuals can mention Dan Reyes"), and can't be picked. Someone in a block with the viewer isn't listed.
- **In a club** its members come first, whatever they chose, each with "Member" or their role after the handle ("@dave.test · Moderator"). In a thread at most two people outside it follow, dimmed the same way ("Not in Lone Peak Riders"). In its description nobody is dimmed: whoever the club can't name isn't listed, so the list never tells what someone chose. Right after an @, a new thread offers who runs the club, a reply who started the thread and who replied, and a description nobody until a letter is typed.
- **The line under a club's description**, once it names a person and unless the club is Private: "Anyone can read this, including the names of people you mention.", ink muted, no icon, the same whoever is named. It never holds Save back.
- **With a keyboard:** the first row that can be picked starts highlighted (Interactive highlight, Gutter); Up and Down move, Enter or Tab picks, Escape closes. Enter never sends while the list is open.
- **"Dana won't see this. Only Carol's followers can."**: one line above the field, in ink muted with the eye-off icon beside its first line. It never holds Send back and is never a warning colour.

### Amenity card
A place's amenities as one group of amenity rows (`AmenityCard`, `amenityCardItems` in a lazy list; iOS `AmenitySection`), titled by what it holds with its count: "Along the way · 8" on a trail or segment, in order along the line; "Nearby · 4" on any site, nearest first (dive centres, boat launches and parking at a dive site; trailheads and parking at a summit, pass or crag). No group when there are none.
- **Five rows, then "Show all 8"** as the app's text action (violet at label weight across the group's width); once every row shows, no further control.
- **One selection, shared with the map:** a row frames its disc and a disc opens its row. The open row takes the one selection band (the rounded highlight) and opens in place, with the strip spring: its key and value lines (label muted, value trailing; a website or phone a violet link), the muted source line with its month ("From OpenStreetMap, updated Dec 2026"), then an outlined Directions (`AppSecondaryButton`) handing the point to the system's maps. Tapping it again closes it. No second sheet and no page. On iOS each row is a disclosure.
- **Hairlines** between the rows and Show all, as Card rows draw them; no second divider treatment inside.
- **Its own OpenStreetMap credit** ("© OpenStreetMap contributors", muted bodySmall at its foot) only where the page credits another source (site pages); along a trail or segment the page's data credit already names OpenStreetMap.
- **Rapids** (segments/whitewater-sections): on a section, and on a segment of one, the rapids leave Along the way for a group of their own, "Rapids · 11", the same rows, fold and Show all, in order down the river, before Along the way (which keeps the put-ins, take-outs and portages, Start and End at its ends). Both groups share the page's one selection: a rapid's disc on the map unfolds Rapids and opens its row.

### Route row
Every list of climbing routes (a crag's Routes, Crag routes, Add route, a tick, the pyramid's grade) draws a route one way (`RouteRow` in `:app-common-ui`; `RouteRow` in `iosApp/iosApp/Screens/RouteParts.swift`): the grade chip, the name, a muted line of style and length (and pitches) ending in the viewer's best result led by the check icon at the text's size ("Sport · 20 m ·" then the icon and "Flash"; never a typed ✓), and the ascents trailing, or the row's own control there (a tick's result chip). Rows fill their card (Card rows).

### Grade chip
A route's grade wherever a route is listed (`GradeChip`, both platforms): the crag sign's grade tile in a row, the grade as written in its cream ink, semibold labelMedium (iOS caption), on the sandstone with 4px corners, 6px by 3px inside and at least 44px wide so a column of them lines up; a dash without a grade. It reads as "Grade 5.11c". The one chip a sign's colour reaches (The Sign Colours Stay On Signs Rule).

### Result chip
A tick's result (`ResultChip`, both platforms): an outlined chip, never filled and never coloured, 4px corners, 8px by 3px inside, labelMedium (iOS caption). A send (Onsight, Flash, Redpoint, Pinkpoint, Repeat; a problem's redpoint reads Send) has a 1.5px ink outline and ink text; an Attempt, Top-rope or Follow a 1px Outline Variant hairline and muted text. Used trailing a tick's row and an ascent's row.

### Place sign
*Signature component.* The board heading a place's page (`PlaceSignView` in Compose and SwiftUI, drawing Kotlin's `PlaceSign`): on a phone a free-standing board at the top of its map sheet, and edge to edge at the top of the side pane's column once one fits:
- **Look by what's underfoot:** a trail or segment that isn't paved takes the trail sign; one browse classes as paved (80% or more), or a road whose surface isn't known, takes the paved sign; a dive site takes the dive sign; a summit or pass takes the summit sign; a crag takes the crag sign; a surf or swim spot takes the water sign; an indoor venue takes the venue sign. Mixed and unknown trails stay trail signs.
- **Its lines:** the mark (the rating shapes on a cream tile on a trail sign, the drawn diver-down flag on a dive sign, the elevation tile on a summit sign), then the muted kicker ("Ride · Intermediate", "Road · Ride", "Dive site") over the name in a semibold headline (the page's heading, up to three lines), and the status badge at the trailing end in the sign's ink. Under the name, the page's own lines in the sign's colours: "originally" an old name, and "on" the trails a segment lies on, underlined.
- **The paved centre line** is a row of its own between the name and the figures, edge to edge, so a name that wraps never runs over it.
- **A lap track's sign** (segments/lap-tracks): the board is the track's surface: tartan for a running track, with three 2px white lane lines 5px apart in the centre line's row; asphalt for a velodrome or circuit, with the kerb band in that row (alternating 16px red and white blocks, 8px tall); the trail sign for a pump or BMX track. Its mark is the lap tile, the summit's tile inverted on the board: the sign's ink, 8px corners, at least 56px square and growing with large text, holding the lap oval over the lap length and its unit in the board's colour ("400" over "m"; metres under a kilometre in metric, as the Lap figure says), read as one phrase ("Lap 400 m"). The kicker is the kind then the sport group ("Running track · Run", "Velodrome · Ride", "Circuit · Motor", "Pump track · Ride"), and its figures are Lap and, where it climbs, the gain.
- **Figures:** up to four Stat Blocks with muted labels, each with its detail under it (a segment's loss under its gain).
- **The summit and pass sign:** the granite board with faint contour rings engraved in it, concentric around a point past its bottom right corner as a map's contours ring a summit, as the trail sign has its groove. Its mark is the elevation tile, like a summit benchmark: the sign's near-white ink, 8px corners, at least 56px square and growing with large text rather than clipping, holding the peak glyph (a pass's saddle) over the figure in the athlete's units and its unit under it ("4,123" over "m"), all in the granite. Without a known elevation the tile holds the larger glyph alone, which no screen reader reads (the kicker names the kind); with one, the tile reads as one phrase, "Elevation 4,123 m". The kicker is the kind alone ("Summit", "Pass"), and an active summit shows no badge. Its figures are Visits, This year and Athletes, each left out when it is zero, and none on a site that isn't active. Light and dark draw it alike.
- **The crag sign** (sites/crags): the rust sandstone board (`#7A3B1E`, cream ink `#F7EADB`, muted `#E2C6AA`) with faint cross-bedding behind it, lines sloping gently across in sets that alternately lean the other way, as the trail sign has its groove. Its mark is the grade tile, like a topo's grade box: the cream ink, 8px corners, at least 56px square, holding the carabiner (a boulder field's boulder) over the grade range in the system OSM gives it, as written ("5.10a–" over "5.13d", "V0–" over "V9"), all in the rust, read as one phrase ("Grades 5.10a to 5.13d"); with no grades the larger glyph alone, unread. The kicker names up to two styles then the kind ("Sport · Trad · Crag"), or "Bouldering" for a boulder field, and the area ("Red River Gorge") is one muted line under the name, in its column. Its figures are Routes (Problems at a boulder field), Visits and Climbers, each left out when unknown or zero. Under an official or steward closure the status badge reads Closed in the sign's ink; the closure's own words and red are the Conditions card's band, never the sign's.
- **The route sign** (climbing/route-records): a route is a place on its crag, so it takes the crag sign whole. The tile holds the carabiner (a problem's boulder) over the route's one grade ("5.11c"), read as "Grade 5.11c"; without a grade, the glyph alone. The line above the name is its style and length ("Sport route · 25 m", "Boulder problem"), the line under it the crag and area ("Left Flank · Red River Gorge"), which opens the crag. Its figures are Ascents and Climbers, each left out when zero. An athlete-added route not yet ticked by two climbers carries the Proposed badge, as a proposed site does.
- **The water sign** (sites/water-spots): the sea-glass board (`#0B5563`, foam ink `#EAF6F4`, muted `#A9D2CD`) with faint swell arcs behind it, wide ellipses around a point below the board's middle, as swell lines roll toward a beach. Its mark is the glyph tile, the crag's grade tile in foam: the wave (a surf spot), the kite (a spot whose sports are kite or windsurf alone) or the swimmer (a swim spot), over the break or water word ("Reef", "Lake") in the sea glass, read as one phrase ("Reef break"); with no word the larger glyph alone. The kicker names up to two sports then Spot ("Surf · Kite · Spot"), or "Swim spot". Its figures are Visits, This year and Surfers (Riders for a kite or windsurf spot, Swimmers at a swim spot), each left out when zero. Under an agency advisory the status badge reads Advisory in the sign's ink; the advisory's own words and red are the Conditions band's.
- **The river sign** (segments/whitewater-sections): a whitewater section (a path of kind `river`, shown as "Section") takes the water sign's sea-glass board with long current lines in place of swell arcs, faint white lines (about 10%) running across the board in gentle waves, alternate rows offset by half a wave (`PlaceSignLook.River`; iOS `PlaceSignStyle.river`), so water places share one board and a section still reads apart from a spot. Its mark is the class tile, the crag's grade tile in foam: the class in Roman numerals over the hardest rapid's in parentheses ("III" over "(IV)"), the class alone when nothing is harder, the river glyph alone, unread, when no class is known; it reads as one phrase ("Class III, hardest rapid IV"). The class is the sign's ink and never takes a trail rating's green, blue or black. The kicker is "Whitewater · Paddle"; its figures are Length, Gradient (descent less climb over the length from the profile, ft/mi or m/km, left out without one) and Rapids (left out at none), in place of segments.
- **The venue sign** (sites/venues): the steel board (`PlaceSignLook.Venue`, `PlaceSignColors.Venue`; iOS `PlaceSignStyle.venue`) with faint horizontal lines behind it, a 1px line every 16px down the board, as ribbed steel cladding reads. One board for every venue: its mark is the roof tile, the same on each, the pale ink, 8px corners, at least 56px square, holding the roof glyph 22px over "Venue" (labelMedium, bold) in the steel, unread (the kicker names it). The kicker is "Indoor venue". Under the name, one chip per known facility (`SignChip`, from `VenueTexts.chips`), in the tile's colours: 5px corners, 8px by 4px inside, its glyph 14px then its word in semibold labelMedium (iOS footnote), 6px apart and wrapping, 10px under the name: "Climbing walls", "Bouldering", "Pool" (or "Pool 50 m", or "Pool 25 yd" when OSM's length is whole yards), "Ice rink", "Indoor track"; no chips when none is known. Its figures are Visits, This year and Athletes, each left out when zero or unknown, as a summit's. The glyphs are the `ic_venue_*` vectors (roof, hold, pool, skate, track), shared by both platforms. No facility takes a colour of its own: the glyph and word tell them apart.
- **The overhead band** (a dive site typed cave or cavern, sites/cave-dive-sites): the kicker names the type ("Cave · Dive site", "Cavern · Dive site"), and under the figures, edge to edge, a band in the deeper overhead navy under a hairline holds the warning triangle (20px, the sign's ink) beside the title "Overhead environment" in semibold over its line in the band's lighter ink ("Cave training required. Without it, stay at the entrance."; a cavern's, "…Stay within sight of daylight."), 12px inside, the sides lined up with the sign's. It reads as one phrase, the title then the line. The Warning Stays In The Sign Rule keeps it there.
- **As a board** (the phone's sheet): 16px corners, set 16px in from the sheet's sides as the text under it is, 20px below the sheet's top edge under the sheet's own grabber, and 16px above the first group. The sheet's corners never touch it, so the trail sign's groove stays concentric with the board's own (10px corners, 6px in); a dark theme's edge on the paved and dive signs goes all the way round it.
- **Margins:** 16px sides, top and bottom on a board; edge to edge, 24px on top.

### Place page
A single place's page (a segment, a trail, a dive site) is a map with a sheet over it (`MapSheetLayout`, iOS's moved to `Design/`), as Map browse and Live capture are:
- **The map** fills the page, interactive, and frames the place between the bars and the sheet where it opens.
- **The sheet** is headed by the place sign, which stays at its top at every height while the list scrolls under it; at its lowest it shows the sign alone, and it opens showing the sign and the first card (`mapSheetLead()`: a dive site's Conditions, a segment's boards or first effort, a trail's Conditions or profile) with the top of the next, leaving the map at least a quarter of the page; halfway until that card is laid out. On Android its heights stay clear of the floating Add, but its ground runs on behind Add to the shell's bar, and the list ends with the same room so its last row scrolls clear.
- **The list** is open groups on the sheet or pane (Card pages), the first one 16px under the sign. It follows the page's own order: a segment's choices, boards, efforts, Conditions, profile, Trail details, names and footer; a trail's steward, Conditions, photo and description, details, filters and groups, with its data credit last; a dive site's Conditions card (water, visibility and typical depth as Stat Blocks over the months, and how many dives they come from with the latest one's date), photos from the dives there (eight, the last saying how many more), Top regular and your dives, then Names and About as strips and the dives; a summit's or pass's in place of Conditions leads with the viewer's own log, "Your summits" ("Your crossings" at a pass): three Stat Blocks in thirds, Times, First (month and year, "Jul 2019") and Latest (its year left out when it is this year's), and under them a muted "Your first this year: Jun 22" when there is one. A viewer with no visits, or signed out, has no such group, and the boards lead.
- **Boards in brief** (`LeaderCard`; Leaderboard, Mayor, Top regular, Your dives, a venue's Regulars): no box. A section heading with a small chevron, then the leader's avatar beside their value over their name, and the viewer's own line muted. The whole block is one control with the rounded highlight; two stand side by side, 24px apart, while each has 148px, else one under the other.
- **Trail details** (segments/trail-attributes): one section heading, or the strip on a trail's page, over a compact table per group: a `titleSmall` subheading (Difficulty, Surface & width, Access & season), then label beside value with no hairlines, since the label column already lines them up.
- **Amenities** (places/amenities) are a group on the page, never on the place's sign, which keeps every figure: "Along the way" on a trail page after Conditions and the official photo and description, before Trail details, and on a segment page after the profile, measured along the segment in its direction (its boards, efforts and the sheet's lead unchanged); "Nearby" on a site's page, before the Names and About strips. The page's map draws the amenity discs from street zoom and the selected one always; selecting a row or a disc frames the disc and opens the row, raising the sheet to bring it into view.
- **A section's flow** (segments/whitewater-sections) leads its one Conditions group, under an official status band when there is one, above paddlers' reports (`RiverFlowBlock`; iOS `RiverFlowView`): the verdict word (Low, Runnable or High, semibold ink), the figure bold (cfs, or m³/s in metric) and the trend muted at the trailing end (Rising, Falling or Steady); then the range bar, a neutral track with the runnable range in a deeper neutral and the reading as an ink marker ringed in the page's ground, with "Low", the range and "High" under it; then the muted gauge line, "USGS gauge · <name> · 25 min ago", its age never broken across lines, which opens the gauge's USGS page. Stale (no reading in three hours): the figure muted and "Last reading 7 hours ago · USGS gauge · <name>", no word, trend or bar; no runnable range: figure and trend alone; no gauge: the muted line "No flow gauge for this section.". The flow is words, never red, amber, green or violet (The Status Is Ink Rule).
- **Downstream chevrons:** a section's line on its page's map, a river segment's, and a selected section's on browse carries small chevrons in the surface colour edged in ink, spaced along it and pointing downstream, from about zoom 12 (iOS: drawn along the polyline in the region shown). The line itself is drawn as any trail's.
- **Efforts that aren't ranked:** a lift's and a snowmobile segment's efforts part is headed "Your rides" and lists them with no rank or fastest mark; a snowmobile segment's ends with the muted line "Snowmobile rides aren't ranked.", which stands alone when there are no rides. A sled run, which no activity type matches yet, has no boards and no efforts part.
- **A lap track's efforts** (segments/lap-tracks): a ranked track (a running or cycling track at least 800 m round) titles its board card "Best laps", and each effort row puts the best lap to the tenth ("5:09.9") over a muted "best lap", with "10 laps · 54:00 on track" under its date. Any other track has no boards row: its part is headed "Your sessions", each row trailing its time on the track over a muted "on track" with its laps under the date (never a lap time on a short track), and it ends with one muted line saying why ("Laps on tracks under 800 m aren't ranked: GPS can't time them fairly.", "Circuit laps aren't ranked.", "Pump track sessions aren't ranked."), which stands alone when there are no sessions. A circuit's sessions keep their best lap, unranked. The Best laps board ranks best laps to the tenth with "of N laps" muted under each, and the viewer's gap under a minute in seconds ("8.1 s behind 1st").
- **An activity's tracks:** a "Tracks" card after Segments (and Lifts), one row per track it went round: the track swatch, the name over the kind and what it did ("Cycle circuit · 10 laps · 54:00 on track"; a pump track's kind alone), its marks under that as effort rows show them (Small badges, "Record"), and the best lap or the time on the track trailing over its muted label. A row opens the track.
- **A crag's Conditions** (sites/crags) is the trail page's Conditions with climbers' tags (Dry, Damp, Wet, Seeping), as the sheet's lead group: an official or steward closure's band at its head, then climbers' word, whose lead steps down to a title under a closed band so the band stays the group's headline (The One Authority Rule), then the other tags, the latest note and photos; with nothing in 14 days, "No recent reports" and the last one. Report conditions sits at its foot for a climber just there, and Change status for whoever may post for its steward. Its title opens the crag's reports, drawn as a trail's reports list with the crag's own tags (a spot's add its water temperature), and is a plain heading until someone reports; a photo opens the trail photo viewer without See segment. About adds the rock and the styles.
- **A crag's Routes** (climbing/route-records), after Top regular and Your visits, only at a crag with route records: style chips (`AppFilterChip`) at its head when the crag has two styles or more, then route rows easiest first, split by hairlines, under a muted label per grade band ("5.10", "V3", "6a"), the first eight, then "All 64 routes" opening Crag routes: the same bands as a list under a name search, a page at a time.
- **A venue's page** (sites/venues) leads with the viewer's own log as a summit's does, "Your sessions here": Sessions, First and Latest as Stat Blocks in thirds, the first-this-year line under them, absent for a viewer with none. Then Sports here, a row per sport the venue's visible visits come in, most visits first: the sport's icon 24px muted, the sport over the facility it is done on ("Pool 50 m") muted, and the visits trailing ("3,880 visits"). Under it the sport choice narrowing Regulars and Activities: All and each sport as segments (`BoardSegments`) for two to four sports, a menu chip reading "Sport: All" for more, and nothing for one. Then one Regulars block for the chosen sport ("Regulars · Swim"), its top regular and the viewer's place, opening the whole board, and the activities under "Sessions here". On iOS these are `SitePage` and `VenueSportsSection`.
- **A route's page** (climbing/route-ticks) leads with Grade (`mapSheetLead()`; `GradeBars`, iOS `GradeBarsView`): titled Grade, a row per grade climbers said in the system's order, the grade in labelLarge (bold for the given grade), a 12px bar with 3px corners in the chart's violet for the most said and outline grey for the rest, its count muted, then the line naming it ("Most say 5.11c, as given"). Under three climbers it shows only "Given 5.11c", so no one's felt grade is singled out. Then Ascents under a heading: the boards' rank rows without ranks, the viewer's own first in the "you" tint, then newest first, each the athlete, the date and note, and the result chip trailing, opening its activity.
- **A spot's Conditions** (sites/water-spots) is the same group, with a strip of cells for its lead: one cell per group, equal shares parted by hairlines under a hairline, each the group's label (labelSmall, muted) over its lead answer (titleSmall, semibold; a dash when nobody gave one) and how many named it, read as one element ("Size, Waist–chest, from 3"). A surf spot's cells are Size, Surface, Wind and Water; a swim spot's Water, Surface and Hazards; the water temperature in the viewer's units. Hazards are chips under it, the reporters line ("From 3 surfers · latest 7:40 AM") under that. An advisory's band heads the group in the error container. The report sheet holds every group on one sheet, each under its heading (one answer each, Hazards any), then the water stepper (− and + in whole degrees of the viewer's units, "optional" until a first step, Clear), the note and photos. About adds the break or water and the sports.
- **An activity's places:** a board session's or swim's spot is a "Spot" card, its one place row trailing the time inside ("1 h 48 min in"); the owner of a session at a break no spot covers sees a "Not at a spot yet" card with Add spot in its place; an indoor session's venue is a "Venue" card in the same place, after the Crag and Routes cards, its one place row with the steel swatch, the facilities as its line ("Pool · Ice rink") and for its owner which of their sessions there it is trailing ("14th" over "your session"), shown only where the viewer may see the visit; a climb's crag is a "Crag" card above Summits and passes, its one place row opening the crag, shown only to viewers who may see the activity's map, and its ticks a "Routes" card under it (Stat Blocks Routes, Hardest send and New, then a route row per tick, hardest first, its felt grade and note as the line and the result chip trailing, with the Ticks audience mark for the owner when narrower); the summits and passes it reached are a "Summits and passes" card on its page, place rows in the order reached ("Summit · 1 h 52 min in", the elevation trailing as value over unit), each opening the place's page; on Android, desktop and web the rows sit in the card's 16px side padding and their Fill highlight reaches the card's edges.
- **The bar** has back and the page's actions (Star) but no title: the sign names the page. The name stays the bar's accessible title, for screen readers, the back menu and the app switcher.
- **Wide** (Expanded; iOS `SidePane`), the sign and the list are a 380px column beside the map.

**The Headline Names The Page Rule.** A page whose own headline names it (a place sign) leaves the bar's visible title empty rather than say the name twice (`AppTopBar(titleShown = false)`; iOS `pageTitle(titleShown: false)`, an empty principal item), and keeps the name as the bar's title for assistive technology. A headline that scrolls (not a place sign, which stays at its sheet's head) hands the name to the bar once it is wholly out of view and takes it back when it returns: `rememberHeadlineGone(listState)` in Compose, `headlineTitle(_:headlineBottom:)` on iOS.

### Activity header
*Signature component.* The violet band that opens an activity's page (`ActivityHeader` in Compose; iOS `ActivityPage`'s header, both drawing Kotlin's `ActivityLogbook`), one of the two pages that open on a band of colour (a club's is the other, Club header). Its ground is dusk, or the web's sky with no ranges drawn on it (`HeaderColors`); its text is white, its muted text white held at 4.5:1, its marks light violet. A map or photo in it keeps the page's own colours.
- **The bar is part of it:** the app bar and status bar take the header's colour until it scrolls away, and the bar takes the title (with the sport's icon) once the header's own has scrolled under it (The Headline Names The Page Rule).
- **The picture:** on a phone the mosaic is edge to edge under the bar with the words below it. From Medium the words lead and the mosaic stands beside them in one frame (12px corners), violet all round it, over the page's trailing column (its content's 368px, or less in a narrower window) and as tall as the words, 270 to 360px. A lone upright photo keeps its own shape (`HeaderFrame`): beside a map the map takes the rest, at least two fifths; alone it stands at the trailing edge with nothing beside it. An effort picture takes the same place, drawn on the band itself.
- **On the web** the icon and title are the page's heading, on one line with its actions, and the band under it starts at the author.
- **The words:** the sport's icon and the title in a bold headline (headlineMedium; headlineLarge with room), which no figure outranks, with the start's narrower visibility and the activity's badge; the author's avatar and name, opening their profile, over when it was and the device muted; then the club event, the dive site and the description.
- **The figures:** the hero's Stat Blocks in even columns with no rules between them, as many as `FigureTexts.heroColumns` says, two from 150% text (iOS the accessibility sizes), always a step under the title; four stand in one row where they fit (480px).
- **The story** along its foot, in caption size: what was special about the effort, each item an icon and its words and a button to its section with a full touch target ("1 segment PR" with a trophy, "2nd on Rattler" with a medal in amber for a top 3 place, "5 segments" to Segments, "with Bob" to Together with). An indoor session's venue leads it, its 16px steel swatch and name with no button, only where the viewer may see the visit. With nothing to tell there is no foot.
- **After it** come the other recordings, members, the combine banner and what an action reported, on the page.

### Live capture
*Signature component.* A screen used mid-effort (recording) is a map with a figures sheet, not a form.
- **The map** fills the screen and follows the athlete's position until they pan; Recenter follows again.
- **Over the map:** back, the sport chip and the status pill (`AppStatusPill`; iOS `StatusPillButton`) float at the top; map actions (Recenter, camera) sit on its trailing edge, 48px round. The pill holds the GPS glyph, then the heart rate status, and is one button that opens the Sensors sheet, read as one sentence ("GPS is good, heart rate 142. Sensors"). It carries the rate at every sheet height.
- **Sensors:** the Sensors sheet (a modal bottom sheet; iOS a `.sheet` at medium and large) lists each kind's paired sensor with its state and Forget, then Look for nearby sensors, nearest first. The same content is Settings' Sensors page.
- **The sheet** has three heights, and the controls stay at its bottom at every height:
  - down: time, distance and the main control;
  - middle: a 60px time (the recording's time with pauses left out, labelled Time; moving time is a tile) over three figures and the controls;
  - up: figure tiles, laps and more.
- **Live segments** (only while segment matching is on; nothing here is written or posted):
  - On a segment, the middle height's time drops to 44px over "Time · 26.1 km", and the live segment takes the figures' place on a grey tile. It holds the name, "1.2 of 2.0 km", a progress bar in the progress colour, and two Stat Blocks: elapsed, and vs your best ("−0:12"), or to go when there's no best.
  - The segment's line is drawn amber over the route on the map: a highlighted stretch, per The Amber Is Kudos Rule.
  - For a few seconds after the end, a Segment done tile leads the sheet over the 44px time, with no figures: the segment's time leads, its name beside it, and how it compares with the athlete's best is muted under them. It doesn't show for a segment found while catching up after the screen was off.
  - Up, a Segments heading sits over the live segment, then a row per done segment of this ride, newest first: each is its name over "Done · 18 s faster than your best", with the time trailing.
- **Controls** are 64px pills: the main action filled violet, the other outlined. Anything to describe the activity waits for the Save step.
- **The sheet** looks and drags like the platform's own, never a hand-built panel: SwiftUI detents on iOS, and on Android, desktop and web the shared `MapSheetLayout` in Material's sheet look, since Material's bottom sheet has only two heights.

### GPS status
The platform's own location icon with signal bars after it (`AppGpsStatus`, Material's target; iOS `GpsStatus`, SF Symbols' arrow), never a drawing of ours:
- **Searching:** ink muted, an empty target or an outlined arrow, no bars lit.
- **Weak:** ink muted, one bar.
- **Good:** ink, every bar (Material has three, SF Symbols four).
- **Lost:** error, the target or arrow crossed out, no bars lit. Its bars stay neutral.

It sits in the status pill with any sensor beside it. A change to Weak or Lost is also said once in words in the sheet. See The Status Is Ink Rule.

### Heart rate status
The platform's own heart icon beside the GPS status, in ink (`AppHeartStatus`; iOS `HeartStatus`):
- **Not paired:** an outlined heart, the way into pairing.
- **Connecting:** an outlined heart with three muted dots.
- **Connected:** a filled heart and the rate in tabular figures, so the pill keeps its width.
- **Lost:** an outlined heart crossed out (Material has none, so ours cuts its heart with its own "off" slash), ink muted, never the error colour: the recording goes on without it. The sheet says so once in words, beside the same glyph, never in an error banner.

With the sheet up, a paired sensor adds Heart rate figures to the tiles' choices (a sport still on its default tiles shows Heart rate in Max speed's place while connected) and a Heart rate zones group under the tiles: its heading, the current zone and its time with a dot in the zone's palette colour, over the zone strip of time so far. Without zones it says why and links to Training zones.

### Month grid
A list of dated items that can run to months (an import batch, an imported batch) shows a month grid over it.
- **Marks:** one per item on its day, shaped by kind: a dot for an ordinary item, a diamond for one that needs a decision. The shapes are shown in a legend under the grid.
- **Filtering:** the grid filters, it never hides by default. Every item is listed until the athlete taps two days. The range's ends are filled violet, the days between Dusk Slate Container, and a chip naming the range (with its clear control) says how many are shown, beside Show all.
- **Wide windows:** the grid moves into the side pane.

Built once from Kotlin's `MonthGrid` (`:app-common-api`): `MonthGridUi` in Compose, `MonthGridView` natively.

### Decisions lead
When some items in a list need the athlete to choose (duplicates in an import, refused uploads), they lead:
- a banner saying how many, whose action filters to them;
- their own mark on any grid;
- under that filter, each one as a decision row: the item beside what it repeats (in the log, or earlier in the same import), why it needs a look, and its choices in a row with the default chosen, stacked at the largest text sizes (iOS a menu).

The list's main action then says what it will do in counts ("13 to save · 11 new · 2 combined · 1 ignored").

### Read and edit
A read view and its edit form use the same anatomy, so a detail is in the same place in both. The read view's rows are the edit strips' title and summary without the fold: About on the profile mirrors Edit profile's strips, and Training zones mirrors the zone pages. On their own page, an owner whose detail or sports are empty sees an "Add…" row that opens the edit form; other viewers see nothing there. A read view's value wraps to the same two lines as the strip's summary.

### Activity form
One form for every way an activity comes in: the Save step after a recording, Manual activity and a single-file import. Edit activity uses the same strips, arranged by what they change (below). In order:
1. The map and figures (figures only when there's no route).
2. A group of Sport (the sport's icon trailing, ink muted) with the strips it brings under it: Crag, Routes, Venue, Dive site, Sets. A sport that brings none has the group to itself.
3. Photos, with Add up to the activity's limit.
4. A group of Title and description, Gear, and Who sees it.

Each strip summarises its value on one line, and one is open at a time across both groups. Crag, Routes and Venue are Add activity's (record/manual-entry) and Edit's; the Save step and an import don't offer them, but an imported dive's site is its strip there. Changing the sport hides a strip without forgetting its pick, and only what shows is saved.

A climb adds a Crag strip, under Sport in Add activity and after Title in Edit (sites/crags): closed, it names the crag and where it came from ("Left Flank · from your track", "Left Flank · your pick", "None"); open, the crags near the track, nearest first with the track's pick marked ("Your track · 0.04 km"), or with no crag near a track, or no track, the athlete's own under "Your crags", most visited first ("12 visits"), then None, as described choices, then a search over every crag by name with its answers under it; on iOS a disclosure row with an inline picker. The pick is a Map category field, so Save names it ("Crag") and it saves under the Map tier.

A sport some venue facility admits (a pool swim, a climb, skating, an indoor run) adds a Venue strip after a climb's crag and routes in Add activity, and after Title and a climb's crag in Edit (sites/venues; `ActivityFormVenueStrip`, iOS the same name): closed, "Northwest Aquatics · your pick" or "None", with Map's audience mark trailing as every detail row's (the pick is a Map category field), and "· Counts once segment matching is on" while matching is off. Open, inline as the Crag strip's: under "Your venues", where the track starts first ("Your track starts here", a suggestion only, never a visit until picked) then the athlete's venues fitting the sport, most sessions first ("Pool · 14 sessions"); then the Nearby row; then None; then "Search venues" with its answers, each line its facilities and sessions or distance. **The one-time location ask:** the Nearby row is our words first, "Find pools near you" (pools, climbing gyms, rinks or tracks, by the sport) over the muted "Uses your location once to list venues. It isn't saved or shared.", with Use my location as a secondary button; only that tap asks the platform's permission, never opening the strip. While finding, "Finding pools near you…" with a small spinner; the results replace the row under "Near you", nearest first with the distance in the viewer's units. Refused or no fix: "Location is off. Search by name below." over "Turn it on in Settings to see nearby venues.", never asked again while the editor is open; nothing within reach: "No pools mapped near you. Search by name below." The web has no location and no row. Closing the strip drops the fix. Save names it ("Venue").

An outdoor Climb or Bouldering adds a Routes strip under Crag (climbing/route-ticks; `ActivityFormTicksStrip`, iOS the same name): closed, "3 routes · hardest 5.11c" or "None"; open, a route row per tick (its result and felt grade as the line) opening its tick sheet, then Add route, which lists the crag's routes under their grade bands below a search over every crag's routes, ending in "Add a missing route" (Add route, a create form of strips with the publish bar). Save names it ("Routes"). **The tick sheet** commits from its header (Sheet header: Cancel, the route's name, Add or Done): the route's grade, style and crag muted under it; Result as a described choice list (Onsight, Flash, Redpoint, then More… for Pinkpoint, Repeat, Attempt, Top-rope, Follow); Felt like as − the grade + in titleMedium, one grade of the route's system a step, "Given 5.11c" under it; the note; Remove for a tick already there. On iOS a sheet with an inline `Picker` and a `Stepper`.

Who sees it ends with "Show in club feeds", a switch row offered only to an athlete in a club (clubs/club-feed): it changes where the activity is listed, never who may see it, so it's never locked with the audience, and the strip's summary adds "Not in clubs" when it's off. A detail is in the same place in every one of them. Anything that only one entry needs, such as a file's From group or a duplicate notice, sits above the form, never inside it. Join activity uses it narrowed to what a copy holds: the map and figures, Title (alone, no description) and Who sees it, with no Photos, Sport or Gear, under the inviter's person row and a one-line explanation with More.

Built once in `:app-common-ui` (`ActivityForm`, which takes no details for a title-only form) and once natively (`ActivityFormSections`, `iosApp/iosApp/Screens/ActivityForm.swift`), over the summaries `ActivityFormTexts` chooses.

### Edit activity
Changing a saved activity is three headed groups of folded strips and rows, by what each changes, never a wall of open fields:
- **About it:** the activity form's Sport, Title and description and Gear strips, with Photos as a strip (thumbnails trailing, "3 of 10") and a dive's Dive site, in the order the activity page shows them.
- **Who sees it:** the activity's audience, then a row per detail category with its audience mark, each opening to its choices; the cap's note under the group.
- **The recording:** rows that open Trim, Combine and People, each with its state on one line, and the leaderboards switch. While anything is unsaved the three rows wait under "Save your changes first", since they rebuild the activity from what's stored.

No map and figures: the page already shows them. In a wide window the side pane shows the activity as its audience will see it ("As followers see it").

### Save bar
Every full-screen form commits from one bar at thumb height: at the bottom on a phone or narrow window, or at the top of the side pane when the page has one (Edit activity, a one-file import). The top bar keeps only the way out (Back; Cancel on iOS). Save is never in the top bar and never after the form's last field. The bar is `AppSaveBar` (`ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`), drawn from a state through `SaveBar` or `PublishBar` (`:app-common-ui`), or given its lines directly (Trim, Create club and Edit club profile, Create dive site and Create segment); on iOS it's `SaveBar(changes:)` or `SaveBar(publishes:)` in a bottom `safeAreaInset`. It shows its progress inside the button while it commits.

**Editing something saved** (`SavesChanges`): Save sits beside what changed, "2 changes" over "Title, Who sees it". The line names at most three, then "and 1 more", and undoing a change takes it off the count. With nothing changed, Save is unavailable and the line says so. While a field holds a value it can't take, Save is unavailable too, the line names the field to fix ("Fix Threshold pace to save"), and the field says under it what it takes ("Enter minutes and seconds, like 4:30"). Back asks before dropping changes. Used by Edit activity, Edit gear, Edit collection, Trim, Edit profile, the default zones and a sport's zones.

**Making something new** (`PublishesNew`): what it makes over its parts, beside one filled action named for what it does. While the form can't commit yet, the action is unavailable and the line gives the reason in its place.

| Form | Title over line | Action | Held, for example |
|---|---|---|---|
| Record's Save step, Add activity, a one-file import | "Saves to your log" over "Ride · Followers · 2 photos" | Save | "Enter a duration to save" |
| A batch import | "13 to save" over "11 new · 2 combined · 1 ignored" | Save 13 | nothing selected |
| Join activity | "Adds your copy" over "Gravel loop · Public" | Join | |
| An event | "Posts the event" over its parts | Save | "Add a title to post" |
| A stewardship application | "Sends your application" over its trails and area | Submit | "Sign in as the club to submit" |
| Create dive site, Create segment, Create club | "Publishes the site" over "Ring, centre, name · for anyone to reuse" | Publish | "Name the site to publish" |

A batch's failure sits in a row just above its bar. Join activity's Decline is a quiet action beside the inviter, not a second action in the bar.

### Sheet header
A sheet that sends or saves something (Report, Propose a name, a quote, a trail report, a thread's post, a trail's status, an appeal) commits from its header, not a bar. Cancel sits at the leading end, the title in the middle, and the one confirm action at the trailing end, unavailable until it can act (`AppSheetHeader`). On iOS these are the toolbar's `.cancellationAction` and `.confirmationAction`.

### Gear item row
Every list of gear (the gear list, a collection, Edit collection) draws an item one way (`GearItemRow` in `:app-common-ui`; `GearItemRow` in `iosApp/iosApp/Design`): a 44px thumbnail (the type's icon on a tonal tile without a photo), the name, its kind with the owner's audience mark, and its main total trailing, value over unit. Retired items carry the small Retired badge.

### Year bars
A total built up over years (an item's usage) is drawn as one bar per year in the chart's violet, each sized against the busiest year, with the year and its value under it in ink muted, on a chart panel; at most six, earlier years folded into "Earlier". Shown only with two or more years. Tapping a bar names that year's share under the figure it belongs to, until it is tapped again.

### Goal bar
A goal's progress in a row or tile is a goal bar (`GoalBar` in `:app-common-ui` and `iosApp/iosApp/Design`): an 8px rounded track in grey, the share done in the chart's violet, and a 2px by 14px ink tick where even pace stands today (none outside the period), so ahead or behind reads without a number. Skipped or paused, the fill fades to ink muted and the tick goes. It is decorative: its row reads the figure ("22 of 40 km") and is the one thing a screen reader hears.

### Period bars
A repeating goal's history is period bars (`PeriodBars` in `:app-common-ui` and `iosApp/iosApp/Design`), drawn from Kotlin's `PeriodBarChart` (`:app-common-api`, `app.chart`; `GoalCharts.bars` chooses it), oldest first against a dashed ink target line:
- **One mark per outcome:** met in the chart's violet, missed in the outline grey, skipped hatched grey, paused a flat stub, the current period violet at 60%. Missed, current and the panel each stay apart at 3:1 at night too. Never amber, and never a red for a miss.
- **Heights:** each period's value against the larger of the target and the best period, with room above, so the target line sits below the top. A skipped period is never shorter than 12% of the chart, so its hatching shows and never reads as a paused stub.
- **Reading:** the chart is one sentence (`PeriodBarChart.description`), each bar its dates and figure; on a goal's page a legend names the marks, and the headline counts only the periods that counted ("Met 7 of 9 counted") over a muted line of the rest ("2 skipped · 1 paused · 3 in a row"), so a skip visibly keeps the run going and neither wraps into the other. The set-aside periods are listed under it with what was done in them ("Skipped · Nov 30–Dec 6 · 14 km"). The two ends are labelled under it in short dates, the year only outside this one; the Goals page's Last 8 weeks tile, on the tile tone, leaves them out.
- **Before a period finishes:** no bars; one muted line says when the first one ends ("Your first week ends Sun, Dec 13").
- **Figures:** a goal's page ends its history with up to three stat blocks, value over label ("41 km / Weekly average", "47 km / Best week", "Sep 14 / Started").

### Pyramid chart
An athlete's sends by grade (`PyramidBars` in `:app-common-ui`, `PyramidChartView` in `iosApp/iosApp/Design`, drawn from Kotlin's `PyramidChart`): centred bars, hardest on top, each as wide as its count of distinct routes first sent at that grade against the widest, 20px tall with 3px corners, 6px apart, in the chart's violet alone. The grade sits before each bar (labelLarge, right-aligned) and the count after it (muted), each column as wide as its widest text, so every bar lines up at any text size. Up to eight grades, the rest folded into "Easier". Never a stacked tint per result.
- **The page** (`ClimbingPyramidScreen`): Routes and Boulders chips (each only with sends) and the period's menu chip (12 months, All time), a chip per system when a kind has several, Stat Blocks Hardest, Sends and Most at, then the chart in a card with its muted caption. Tapping a grade bolds it, dims the other bars to 45% and lists its routes in a card under it ("5.11c · 5 routes"); tapped again, it closes. Without a tap the chart reads as one sentence.
- **The profile's Climbing group**, after Goals: the hardest route and boulder as Stat Blocks beside a still 96px mini-pyramid (8px bars, no labels) of the system with the most sends, then "47 sends in 12 months" with a chevron; the whole group opens the page.

### Charts on a page
A full chart stands on a soft grey panel (`AppChartPanel`; iOS the same in `Design`): the tile grey, 8px corners, 12px padding, its axis labels inside and its title and figures on the page above. The line keeps the chart's violet. A sparkline, zone bars, a table, a chart in a tile and one on the activity header take no panel.

### Pace chart
A goal over one span (a month, a year, two dates) is a pace chart (`PaceChart` in `:app-common-ui`; `LineChartView` natively), a `LineChart` `GoalCharts.pace` builds: the running total by day as the violet line filled beneath, a dashed ink line at even pace from nothing at the start to the target at the end, and a Today rule. It reads as one sentence ("248 of 600 km, 3 days ahead"), each day as its date and total. The Goals page's small chart is still, on a chart panel too; a goal's page scrubs its days. It shows once two days have a total, the goal's bar until then; on the Goals page the row keeps the panel's height while it loads, so the page doesn't jump.

### Goal tiles
The athlete's own Following feed opens with Your goals (`FeedGoalTiles`; `GoalGlanceViews.swift` natively), drawn from Kotlin's `GoalGlance`, while they have a goal in progress: a section heading with All goals, then a 168px tile per goal in a row that scrolls sideways (on iOS two and a half to the row's width, so the next one's edge shows), this week's goals first. A tile is an `AppTile` button: the goal's name as a muted label ("Run 40 km a week"), so two goals of one sport and period never read alike, its figure in title size, then its goal bar, or for a sessions goal one dot per session (violet filled once done, outlined until); a mark goal (a segment time, FTP, a distance's time) shows its best alone ("Now 248 W") over what's left in ink muted ("12 W to go", "Met"), since its best isn't a share of its target. "Of" is only for totals that add up. That last line is one text line high whatever it holds, so every tile is the same height. The feed's grey band (`AppItemBand`; iOS `ItemBand`) splits the tiles from what follows, 16px under them.

A met goal's tile has a full bar or every dot, no pace tick, and an ink check beside its figure. Its one moment plays the first time the athlete sees it met in its period: the bar fills over 700ms, then the check rises 4px into place over 250ms with one confirming haptic. After that, and with reduced motion, the tile is still. No amber, sound or pop-up. Each reads as its goal, value and target, and opens the goal. The profile's Goals group shows the same goals as rows under this week's line, at most three, with All goals.

### Media mosaic
An activity's route and photos as one picture (`MediaMosaicUi` in `:app-common-ui`; iOS `MediaMosaicView`): the route map as the large tile, two thirds wide, with up to two photos stacked beside it, the last saying how many more over a dark scrim (with no route, the first photo takes the large tile and the effort picture, when there is one, the last small one, under the "+2"); one tile alone fills the width. Two forms, the same tiles:
- **In the activity header:** square tiles 2px apart, edge to edge and 300px tall on a phone, clipped together by the header's frame from Medium.
- **In a list's item** (Feed item): square tiles 4px apart, edge to edge on a phone; in a wider column the whole picture takes the highlight's rounded shape.
- **One shape:** a tile's corner comes from one place per platform (`MOSAIC_TILE_SHAPE`, `RectangleShape` in the header and an item; iOS `MediaMosaicLayout.tile(corner:)`), never a rounded rectangle drawn again beside it.

### A page's views
A page holding two views of one thing (a profile's Activities and Posts, a club's Feed and About) switches them with tabs (`AppTabs`): their names in one row over a hairline, each as wide as its name at every window width, starting on the gutter, the chosen one bold with a 3px violet mark on the line. On iOS they are the system's segmented control (`segmentedChoice()`), 420pt at most. **Which control:** what swaps the page's content is a tab; what sets something the app keeps, sends or measures by is a radio (Choices in a strip); what only narrows the list under it is a filter chip.
- **Under a header** (a club's) the control follows the header, and a member's week when there is one, on every view alike. It pins under the bar once scrolled away, on the page's background (iOS: a copy in the bar material over the list's top, so nothing moves).
- **In a wide window** the header runs across the page and the control heads the leading column, over its view.
- A viewer who can see only one view gets no control: a club's non-member sees About alone.
- **More views than fit** (a club's Feed, Events, Discussions, Stats and About on a phone): the row scrolls sideways, keeps the chosen tab in view and fades at an edge with more past it. iOS puts the system's control at its natural width in a sideways `ScrollView` (`ClubViewRow`). Either way it pins under the bar.
- **Under the control** every view under a page's tabs (a club, the profile, Clubs home, club settings) starts at one height, 16px to what is seen first (`PageRhythm.UnderTabs`): a picture, button, chip or heading. A control with a touch target taller than it is drawn takes the difference off (`underTabs`, which follows the text size for a chip, button or heading), so switching views never makes the page jump.
- **A totals view** (a club's Stats) is a list view too: the header, then the board's choice chips (sport, period, rank by), then the period's totals, then the board. The totals are a group whose heading names the period's span ("This week · Dec 1 – 7"); its figures are Stat Blocks in equal thirds, and one muted line under them counts what they sum ("48 activities · 17 members"). It opens nothing, so it takes no highlight. The board follows under a "Leaderboard" heading as rank rows (podium accent on 1–3, the "you" tint on the viewer's own, no crowns), the viewer's place after them or why they aren't listed with a text button, and a section footer saying what counts. A period with nothing reads as zeros and one muted line, never a blank page; changing a chip keeps the old figures under the refresh status until the new ones arrive.

#### Section bar
`SectionBar` (`feature/detail/ui`; iOS `SectionBar`): jumps between the sections of one long page (the activity page, All data) are never chips, which scroll off the edge and read as filters. A bar on the page's background (iOS the bar material) names where the reader is, the place muted over the section's name ("Section 3 of 4" over "Laps"), with Sections and a chevron in the primary colour at its trailing end opening the platform's menu of every section, the one in view checked; choosing one scrolls there, opening the strip it names. A hairline parts it from content scrolled under it. On the activity page it pins under the bar once the activity header's title has gone; on All data it stays from the top. Under it, All data names each section in its card's own title (as the activity page's table cards are titled), never in a heading over the card, which would say the bar's name again; its stats groups keep their own headings, and its bar names the activity under "All data".

### Feed card
Every list of activities or posts (the feed, a profile, an import batch, a post's quotes) draws one item per platform (`ActivityCard`, `PostCard`; iOS `ActivityCardView`, `PostCardView`), over the lines `ActivityCardContent` and `PostCardContent` choose. An item sits on the page with no container (`AppPageItem`), and the whole of it opens its page. An activity's is its page in brief:
- **Who, then what:** a 32px avatar, the name and "Today at 7:12 AM · with Carol" in ink muted (never the device; the time alone under a feed day heading that names its day), and the visibility badge when it isn't public; any warning; the sport icon and title, then a dive's site or an indoor session's venue (its 16px steel swatch and name in muted labelLarge, `VenueLine`, only where the viewer may see the visit); two lines of the description.
- **Then the picture:** the activity page's mosaic, edge to edge on a phone (`pageBleed`), never beside a pane, and as wide as its column otherwise (200dp tall, 280dp once it is 480dp wide), or, with no visible route or photos, its effort picture on the page (below). With none of these a lone figure is set larger.
- **Then three figures**, value over label, in equal thirds.
- **One quiet action row** at its foot, its first icon in line with the text, as "Action row" below draws it. The comment count opens the Comments screen.
- **A grey band between items** (`AppItemBand`; 10px, Surface Container Highest on light, Surface Container High on dark), across the page on a phone and as wide as the items otherwise. A day heading takes it above itself, never under.
- **Its title** is set as a group's heading (20/26 semibold), the largest thing in the item.
- **A post** has no picture: its author line gives when it was posted, with the badge as an activity's. What it carries sits in one filled tile (`AppTile`): a name proposal led by the place's sport icon, with Vote for outlined and Against as text, or a quoted post. "Reposted by" leads it in a muted line.
- **One column:** items list in one readable column (720dp) at every width, under day headings. Never side by side.
- **Beside it,** the feed's side column is groups under headings (Your clubs, Coming up, Find athletes).

### Effort picture
What an activity with no visible route is pictured by, in a list and in its page's header: a picture drawn from its own data, in the form that says most about its sport (`EffortPictureUi` in `:app-common-ui`; iOS `EffortPictureView`), chosen and measured once in Kotlin (`CardPreviews`, `EffortPictures`). Never an empty head, a stand-in or an illustration.
- **Its ground:** in a list its drawing stands on a chart's grey panel (Charts on a page) and a workout's rows on the page; in the activity header both stand on the violet. Its words are outside the panel, the kind leading ("Sets") and what it came to trailing in ink muted ("8 sets · 4,900 kg"). Drawings are 120px tall in a list, 200px from 480px wide and on the page, and fill the text's width: a gap at an end would read as nothing recorded.
- **Sets** are rows by exercise, a hairline between rows: the name, then a violet block per set as long as its weight (or its reps, with no weights) on the scale all rows share, 12px after the longest name so a block is never far from the name it belongs to, then "3 × 10 · 90 kg". A set with no weight among weighted ones is an outline. Four exercises on a card, eight on the page, then "and 2 more". At large text the blocks go under the name.
- **Lengths and runs** are bars, a tinted fill under a 2px violet edge, since solid bars this size outweigh the maps around them; a wider gap is a rest.
- **Routes** are lines rising to their grade in the order climbed: a send solid with a filled mark, an attempt dashed with a hollow one, so neither rests on colour. Grades stand over the marks while each has room, else over the hardest alone.
- **Heart rate, power, splits and depth** are a violet line over its tint with no axis; a break in it is where nothing was recorded.
- **Beside photos** it takes the mosaic's small tile with its title and drawing alone, sets as solid bars since names don't fit.
- **Once:** a chart in the head isn't drawn again under the figures. On the page its chart starts as a strip, a table stays open, and a tap scrolls to the section it's drawn from.
- **Hidden stays hidden:** a category the viewer may not see falls through to the next picture and leaves no trace. "None" is the card's choice alone; the page still opens with its picture.
- **Read as one image:** its kind and what it came to.

### Action row
Every place people act on an activity, a post, a comment or a club thread draws one row (`CardActionRow` and `CardAction` in `:app-common-ui`; iOS `CardActionRow` and `CardAction` in `Screens/`): the feed cards, a subject page's social group, quotes, comments and replies, and a thread.
- **One order:** Like, Comment (Reply on a comment), Repost, Quote, then ⋯ at the far end. A surface leaves out what it doesn't offer and never reorders the rest; the row takes them as slots, so it can't.
- **One colour rule:** a given like or repost is filled and amber, icon and number. Everything else is ink muted. Never violet: a count is not a link.
- **Zero is the icon alone:** an action with nothing yet shows no number (`CardCount.of` gives none).
- **Never a filled button:** each action is an icon and its number on a quiet highlight. Reply carries its word beside its icon, since an arrow alone doesn't say it.
- **On a page, split taps:** the icon acts (like, repost, quote) and the number opens its list (who liked it, who reposted it, the quotes, the comments). The page shows each action once, at the head of its social group; the post itself draws none there.
- **Read as one:** each action reads as its name and count ("Like, 3 likes"), selected once given; a number that opens a list reads as its count and says what a tap shows.
- **Where actions don't apply** (a dive site's dives, a report's subject, an import preview) the card draws no row, rather than controls that do nothing.

### Badges and audience
- **`VisibilityBadge`:** a small tonal pill on a content item (an activity, a card) that isn't public. Viewers see it. A moderator's subject names Public too (`includePublic`), so every tier is said.
- **`AudienceMark`:** an icon and a word beside one of the owner's own details, the icon one per tier so its shape says who before the word does (`VisibilityTexts.markIcon`): a globe for Public, two people for Followers, two people trading arrows for Mutuals (iOS has no such SF Symbol and links the two people instead) and a lock for Only me. The words sit in a box as wide as the widest, so the icons line up down a card. Only the owner sees it.

#### Small badges … never amber or violet
Small badges come in a few kinds, one shape per platform (a 4px corner with 6px by 2px padding and `labelMedium` text in Compose, a 6pt continuous corner on iOS), never amber, violet or a trail-sign colour:
- **Role and label** (`MarkBadge`: Owner, Admin, Moderator, Mutual, "Follows you", a count, the viewer's own answer): the quiet neutral fill (Surface Container Highest; iOS the secondary system fill) in ink muted.
- **Record** (segments/personal-marks, segments/segment-efforts): the one solid small badge, a filled trophy and "PR" in the card's colour on ink, so it is dark on a light card and light on a dark one. It leads an effort row's marks line, under the name, then the time gained ("12 s faster") in ink muted and the leaderboard place ("2nd overall") in ink, with an amber medal for a top 3 place. "2nd best", "3rd best" and "First time" are plain ink muted text with no fill, so a row with a PR stands out. On a segment's or ranked track's own page "Best" takes the solid badge and a past PR the quiet neutral one: only one kind of mark is solid in a list. A feed card's **highlight line** (feed/activity-highlights) leads with the same solid badge under the figures, over goals met: "PR" then "5 km in 21:40", a segment's name or "3 segments", or "New hardest send" alone, then "3 more" in ink muted. A first visit to a summit or pass is no record, so it takes the peak glyph and words with no badge. One line at most, nothing on it amber, a long name whole under its badge, and one spoken phrase. On the Routes card the hardest send's row carries the badge under its line, and a first visit's row on Summits and passes "First time" in ink muted.
- **Identity** (`IdentityMarkBadges`, both platforms, over Kotlin's `IdentityMarks` and `VerificationTexts`; identity/outside-verifications, identity/reserved-names): `MarkBadge`s in a profile's, organization's or club's badge row, after the domain badge and before Follows you. "✓ Verified by Bluesky" (the first counted verifier, the check icon the domain badge uses); in its place, on the subject's own page while nothing counts, "Bluesky's verification paused", with no icon; then "Name reserved", with no icon, on a page whose reserved name is withheld (its title is the handle) or whose handle looks like one. Each is a button opening a short sheet: the verifiers with the name and date each verified, then what a verification is; how the pause ends; why the page shows its handle and that nothing else changes. Never naming a reservation's owner, and never a `StatusBadge`: a verification is a fact about the name, not a state of the account. Lists show nothing: a withheld name is simply the handle there. A vouch from a governing body is one more source behind the same one chip, never a second check or a chip per source (clubs/delegated-verification): in the operator's order, a delegated vouch in its root's place, "✓ Verified by Utah League · NICA"; its sheet row says how and since when ("Team in Utah League, verified May 2, 2026"), who verifies the voucher ("NICA verifies Utah League") and a link to the voucher's page ("Open Utah League"), the link's text lined up with the lines above. A paused vouch is the same paused chip on the subject's own page alone ("Utah League's verification paused"); the voucher's own list flags it in ink with Verify again, never in the error colour. Vouches name organizations only: a league's page lists the organizations it verifies as plain rows in one card under its commonest relation's tab ("Teams · 48"), a heading per relation when they're mixed, and never an athlete.
- **Brand** (add-brand-accounts): a counted brand's kind is a role-and-label `MarkBadge` reading "Brand", followed by the plain `DomainBadge` with no class and then the identity chips; a brand waiting for review, declined or off its approved domain shows none of them, since it reads as an ordinary account.
- **State** (`StatusBadge`: Pending, Cancelled, Time changed, Full, Retired, Banned, Proposed, Duplicate, Archived, a trail's Open and Closed): a tinted fill with a leading 14px icon, so a state reads as one. The Notice tone is the secondary container; the Alert tone, the error container, is for a closure or a failure alone (a trail's Closed, as its page's band). Which tone and icon a state takes is Kotlin's (`StatusMark`, `:app-common-api`), so the two UIs agree. A visibility badge shares the Notice fill but sits only on content items and has no icon.

### Person row
Every list of people (search, recent searches, followers, following, the Inbox's requests and invites, Join activity's inviter, blocks and mutes, a club's members, invites and Invite people) draws a person one way (`PersonRow` in `:app-common-ui`; `PersonRow` in `iosApp/iosApp/Design`), over the rules in `:app-common-api`'s `app.people` (`Relationship`, `PeopleSections`, `PeopleTexts`):
- **Identity:** a 44px avatar, then the name in semibold (up to two lines) and the handle under it. A small badge for the relationship (Mutual, Follows you, You follow) sits beside the name where the list doesn't already say it: in search results (whose You follow and Others don't tell a mutual or a follower apart), on the Inbox's requests and on Join activity's inviter. Follow lists, sectioned by it, and recent searches and the block lists show none. It goes under a long name rather than squeezing it.
- **What they do:** a line of their sports as icons (at most four), then their latest activity the viewer may see ("Ride · 2 days ago · 42 km", in the viewer's units, whole from 10 km or mi and to one decimal below; without how long ago when the start isn't served), in ink muted. A number keeps its unit and each " ·" its part on one line, so the line wraps only between parts. The line is left out when there's nothing the viewer may see. Recent searches and the block lists show the sports without the latest activity; a block made on Bluesky says so there ("Blocked on Bluesky") in its place.
- **The action:** at the trailing edge, one action for this list: Follow (an outlined pill with a violet label), Following and Requested (the same outline, the label in ink muted), with progress while it's written; Remove (a close icon) beside it on the athlete's own removable followers; Unblock / Unmute on the block lists (none on a block made on Bluesky); a recent search's remove (a close icon); a club member's ⋯ menu of role changes; Invite people's Invite (outlined) or, in its place in ink muted, why not (Invited, Member, No inbox); none on Join activity's inviter, whose row opens nothing and whose line says "Added you to this activity". Never a filled pill on every row.
- **In a card:** rows share a card, split by hairlines, each filling it to its edges (Card rows).

### Bluesky suggestions
People the athlete follows on Bluesky who use this app (graph/bluesky-suggestions) show in two places, drawn alike (`BlueskyGlimpseCard`; `BlueskyGlimpseSection` on iOS): under the empty Following feed's message (up to three) and in Search before anything is typed, after Recent (up to five). A section headed "People you follow on Bluesky" with See all at the header's trailing end, Person rows with Follow, and Dismiss (a text button) at its foot. One Dismiss hides both places on this device. A failure or no one shows nothing: the section is an offer, never an error. See all opens the full list, a page at a time, each row with the latest activity line.

### Share menu and Bluesky composer
Share is one icon button wherever there is only a link to share. On the owner's Public activity (feed/bluesky-cross-post) the same icon opens a menu: the share row first, then one Bluesky row, "Post to Bluesky", "Posting to Bluesky…" while it's on its way (does nothing), or "Posted to Bluesky", which opens the post (`ShareLinkAction` with `more`; iOS `ShareLinkMenu`).
- **Composer** (`BlueskyComposeUi`, a bottom sheet; iOS `BlueskyComposeSheet`): Cancel and Post in the header, the text seeded with the title alone (the card carries the link), the count under it ("12 / 300", the error colour once over, when Post is held back), the link card as Bluesky draws it, and one muted line, "Replies and likes stay on Bluesky." A session that can't post shows the sign-in-again Notice and keeps the text.
- **Taking it down:** the narrowing question and the delete confirmation gain one more choice on a posted activity, last and destructive ("Change and delete post", "Delete with Bluesky post"); the plain choice keeps the post. A posted activity that's no longer Public shows its owner a Notice, "Still posted to Bluesky", with Delete post and Open, never in the error colour.

### Onboarding
A new athlete with a Bluesky profile and no app profile sees a full-screen flow over the feed, once per account on this device (profile/onboarding). Welcome: a Notice saying the profile started from Bluesky and that Bluesky's stays as it is, then the photo, name and bio (Edit profile's fields and limits), then who sees new activities (the shared audience choice, before the first one is recorded), in a centred readable column on wide windows; Skip in the bar writes nothing, Continue in the save bar saves through the outbox. People you know follows only when someone is in it: an intro line, Person rows with Follow (no Follow all), and Done. The step count ("1 of 2") shows only when there are two pages.

### Week strip
A week of dated things at a glance (a club's This week) is a week strip (`WeekStrip` in `:app-common-ui`; `WeekStrip` in `iosApp/iosApp/Design`), over Kotlin's `WeekDay`s (`app.calendar`):
- **Seven equal columns, Monday to Sunday:** each day's initial over a 28px mark. Today's initial is bold ink, past days' muted, the rest ink muted.
- **Marks:** a day that holds something is ringed in ink (2px) round a dot, muted once past; any other day is a small grey dot, lighter once past and in ink for today. Never violet or amber, and never a count.
- **What it marks:** only what the page is about and the viewer may see (a club's events). A club's strip never marks the days its members rode.
- **One sentence, then buttons:** the strip reads as one sentence ("This week: events on Tuesday, Saturday, today is Monday"), and each marked day is a button of its own named by what it holds ("Saturday: Saturday canyon ride"), opening it; unmarked days are not focusable.

### Club header
*Signature component.* The band that opens a club's page (`ClubHeader` in Compose, `ClubHeaderView` on iOS, over Kotlin's `ClubHeaderLook` and `ClubPageTexts`), the same for every viewer on every view. Its ground is the club's own colour (Club grounds), its type white, its muted type white held at 4.5:1. The avatar keeps its light tone in both themes.
- **The bar is part of it:** the app bar, status bar and desktop's toolbar take the club's colour until the header has scrolled away, and the bar takes the club's name once the header's own has scrolled under it. On the web there is no heading strip: the header starts under the site's bar, its words on the content width and its ground and ridge to the window's edges.
- **The words:** a 64px avatar (Club row's rounded square) beside the name in a bold headline, over one muted line ("Ride, Run · Draper, Utah · 37 members"); then the visibility, steward, domain and identity badges.
- **A member's figures:** a small "This week" over members, activities and distance as Stat Blocks in even columns, left out when nothing counted. Anyone else gets the main action in their place, a white button (Join, Request to join) or its note.
- **The Member menu** is in the bar, and beside the name on the web.
- **The ridge:** with no cover photo, three ranges close the header, a skyline drawn from the club's DID (`ClubRidge`), so it is the same on every device and like no other club's. It is decoration, not data, and says nothing to a screen reader. 156px tall on a phone, 120px from Medium, 64px in a short window or at large text.
- **The sun** rises behind the ridge over 600ms, once a visit, on a day the club has an event a member can see; Reduce Motion shows it in place. The ranges never move. The event's row or marked day says the same in words.
- **The cover photo** replaces the ridge and sun entirely. On a phone it runs from the screen's top under the bar, 252px tall (160px in a short window), the words under its flat edge, a shade over its top and dark backings behind the bar's buttons. From Medium it stands beside the words in the activity header's frame (12px corners, 270 to 360px tall), over the trailing column from Expanded. Loading, its place is the far range's colour; failed, the ground's. No ridge ever steps in for a photo.
- **Under it,** the club's week (the next event, the week strip, the goals) or a visitor's goals, then the views. From Expanded the week or goals stand in a 400px trailing column on every view; with neither, the view keeps one readable column.
- **Home area** is a map on About, between Rules and Members, outlined dashed in ink as a privacy zone's ring, never violet, marking no start or end.

### Trail stewards
A trail organization keeps its trails from **Our trails**, one more view on its club page (`ClubTrailsUi`; iOS `ClubTrails.swift`), and riders read the result on the Trail and Segment pages.
- **The board:** trails grouped under outside headings, Closed (n) first, then Open (n), each a group of rows split by hairlines: the name over a muted line (the reopening date, without its year in this one, the notice's first words or the tags, then "updated 2 days ago") and a trailing status badge (`StatusBadge`), Closed in the Alert tone with the closed icon as the trail page's band, Open in the Notice tone with the check, never in sign colours, violet or amber. The badge says only Closed or Open. A row opens the trail; for those who may post the pill opens the status sheet on that trail, and Post to several is the heading's trailing text button.
- **The status sheet:** Cancel, the trail and Post in its header; Open / Closed in a row; Reopens; Notice; the trail report's condition tags less Closed, since the control above is the status; photos; and the muted posted-as line.
- **Schedule** (add-race-course-grants): the status sheet adds a Schedule switch after the status control for any steward (Our trails only, not crags), its line "The status applies only from Starts to Ends"; on, a Starts row and an Ends row follow, each the label once with its date and time trailing (15-minute steps), and a held Post says why under Ends ("Ends must be after Starts"). Ahead of its start a scheduled closure reads "Closes Thu 6:00 AM – 1:00 PM" beside the trail's current badge; in effect it leads as Closed with its span.
- **Races on Our trails** (add-race-course-grants): a race organizer's club with a course grant lists each race as its own section under the board, the race's name with Post for the course (members who may post), its window on a full-width muted line under them, then its course segments as the board's rows. Post for the course opens the status sheet on the whole course, scheduled for the race window.
- **On the trail:** a steward line under the name (the club's 24px rounded-square avatar, "Looked after by …" and the domain badge, a check icon before the domain), one element opening the club; then the steward's status leads the one Conditions group as the status band (closed in the error tint with the closed symbol, open on the quiet fill), its source muted under it, then the notice with its byline, the tags, and the next work day as a strip on its own clock with Help out outlined. The riders' word follows, its lead tag stepped down to a title so the band stays the card's headline. A land manager who disagrees gets its own band, the stricter first.
- **The race organizer's line** (add-race-course-grants): on a segment a counting course grant covers, a third line sits between the land manager's ("Managed by …") and the steward's ("Looked after by …"), the same anatomy: the race organizer's club avatar, "Closed for a race until 3:00 PM, per Wasatch Trail Series" (or "On a race course, per …" once its closure ends) and its domain badge. Its status leads the Conditions card only inside the grant window; the race's name goes only to viewers who may see the event.
- **The club:** an approved steward's domain badge and "Steward of 14 trails" sit in its header.

**The One Authority Rule.** Conditions say who said so: a steward's word is a band with its source, never mixed into riders' reports or a second conditions card, and a status is set by the Open / Closed control alone.

### Organization page
An organization account (clubs/organization-accounts) draws the profile screen in its own layout (`OrganizationHeader`, `OrganizationHeaderUi.kt`; iOS `OrganizationHeader.swift`), never the athlete header with a badge:
- **Identity:** the 80px avatar beside the name over the handle, then the kind as a `MarkBadge` and the verified domain as a `DomainBadge` in one wrapping row, then one muted grant line ("Manages trails in Salt Lake County · 212 trails", or "Trail steward · 14 trails").
- **The club it posts through:** a single row, the club's 36px avatar, "Posts trail updates through …" and a chevron, opening the club.
- **Then:** About, the contact as an inline link (a `mailto:` for an email, the address for a web link, plain muted text otherwise, flush with About), the follower counts, and Follow, or Edit profile and Edit organization for the owner.
- **Tabs by kind:** `ProfileTexts.tabs(kind)` picks them, so a new kind adds its lead tab there and no layout changes. Trail organizations and land managers show Updates and Posts, opening on Updates, whose rows are the Trail stewards board's (name over a muted line, the status badge, a chevron) and whose empty state says "No trail updates yet".
- **Left off:** the activity count, the Activities tab, sports, starred segments, goals and the athlete details card.
- **Brands** (add-brand-accounts): the kind `MarkBadge` reads "Brand", then the plain `DomainBadge` ("✓ trek.com", never a class, since a brand gets none), then the identity chips. No grant line and no club strip, since a brand holds neither. The page is Posts alone, listed directly under the header with no tab row (`ProfileState.showsTabRow`). Until an operator approves it for the domain it verifies, a brand is an ordinary account to everyone, its own page included; only Settings → Organization says where its review stands, as an Info `AppBanner` under the kind (waiting for a domain, waiting for review, declined), with the club strip and its notes hidden.
- **The owner's notice:** while the club it names doesn't list it back, an Info banner under the identity names the club ("SLCo Parks Trails doesn't list this organization yet", the help line under it) with Open settings, which opens Settings → Organization.
- **Its club:** the club page's "Staff of …" line and Manage club's Organization row both open the organization.
- **Race organizers** (add-race-organizers): the kind `MarkBadge` reads "Race organizer" and the club strip says "Holds its races in …". `ProfileTexts.tabs(raceOrganizer)` leads with Races (Members while it vouches for any, then Posts), opening on Races: the club's races as event rows, upcoming and live first, then a Past heading over the races that have ended, muted and with no answer badge; "No races yet" when none is shown, including to a non-member of a members-only club.

### Club row
Every list of clubs (Your clubs, Discover and club search, the Inbox's club invites) draws a club one way (`ClubRow` in `:app-common-ui`; `ClubRow` in `iosApp/iosApp/Design`), over `ClubRowTexts` (`rowLine`, `rowBadge`, `rowLabel`) in `:app-common-api`:
- **Identity:** a 40px avatar in a rounded square (12px corners), so a club never reads as a person's round avatar; its picture over the club's initial on a quiet tone picked from its DID (sage, sand, slate or clay, never violet or amber). Then the name in semibold, up to two lines.
- **One muted line,** chosen by the list (`ClubRowKind`): a member's club says where it is and how many ("Draper, Utah · 37 members"); a request "Waiting for approval"; a search result its sports, its distance when ranked Near me, its members and how to join when it isn't open ("Ask to join", "Invite only"); an invite its sports and members.
- **The badge:** the athlete's role (Owner, Admin, Moderator) as a role badge, or Pending as a status badge; none for a plain member or a result. No Join button on a row: joining is the club page's.
- **One element:** the whole row opens the club and reads as name, badge, line. A list with its own control on the row (a declined invite's Accept) puts it in the badge's place, reachable on its own.
- **In a list:** rows sit on the page under a heading with their count ("Your clubs (4)", "Near you (8)"), split by hairlines.

### Event date block
A club event's date is a 56px tonal tile, never a plain line (`EventDateBlock` in `:app-common-ui`; iOS `EventDateBlock`): the weekday in small caps, the day number largest, the month in small caps, in ink on the secondary container (lilac) for an upcoming event, never accent on accent, and a quiet grey for a past or cancelled one. It reads aloud as one phrase ("Tuesday, June 2"). A series' dates sheet uses a 44px one.

### Event row
Every list of club events (a club's Events, Clubs home's Coming up) draws one row per platform, open on the page and split from the next by a hairline (`ClubEventCard`; iOS `ClubEventCardView`), over `ClubEventTexts`:
- **Leading,** the date block; at the largest text sizes it stacks above the rest instead of shrinking.
- **Then the words:** the name in semibold (two lines at most, muted when cancelled), its status badges (Cancelled, Time changed, Full), the time on the event's own clock and, muted, "Your time …" when the viewer's zone differs, its range never broken across lines; the meeting place with its pin, or on Coming up the club with its avatar in its place; a series' "Every Tuesday" with "7 more dates" as a text link, which wraps under it whole rather than word by word.
- **Trailing,** the Going count as a Stat Block and the viewer's own answer as a role badge, end-aligned whether or not the badge shows; at the largest text sizes the two sit start-aligned in one row under the rest. The row opens the event; the dates link is its only other action.
- **Grouping:** a weekly series shows once, at its next date; Past follows Upcoming once Upcoming has ended, its rows muted and without the answer badge. Headings sit a heading's gap above the first row.
- **Races** (add-race-organizers): a race adds a Race `MarkBadge` before its status badges and, while its window is open, a Live `StatusBadge` led by a small dot (`AppIcon.Live`; iOS `circle.fill`), the rule in `ClubEventTexts` (`raceMark`, `liveMark`) so both UIs ask it.

### RSVP bar
An event page keeps the member's answer at thumb height (`ClubEventUi`'s bar; iOS a bottom `safeAreaInset`): Going, Maybe and Not going as radios spread over the bar (`AppChoiceRow(even = true)`, 48px tall; iOS the system's segmented control at its large size), none chosen until the member answers, and under it the pace group as a menu chip naming the chosen group, never filled, so the answer stays the bar's one strong mark. Its ground spans the window and its controls keep to the page's readable column. Choosing Going or Maybe on an event with groups and none chosen asks for a group first; a full event says "Full · you'll be on the waitlist" over the control, then the waitlist place. A refused answer is undone with the sign-in note over the control. A cancelled event shows its muted line in the bar's place; a past one, and a non-member, get no bar. On a race that isn't cancelled, a member's bar adds "Show me on this race's results" as a switch row under the answers (kept after the event ends, without the answers), off by default for everyone whatever they answered; a session that can't write the choice shows the sign-in note over it and the switch disabled. The page's Pace groups card gives each group a card row: its name with its pace muted under it and its Going count trailing; the viewer's own is on the secondary container.

### Event title block and form
- **Title block:** the date line names the event's zone after its time ("Sat, Dec 6 · 6:30 – 8:30 AM MST"), the platform's short name at the event's start (`AppText.Zone`), so "Your time" under it has a clock to differ from. The kind and sport follow as one muted line led by the sport's image ("Workout · Ride", a race's sport alone beside its Race mark); a race's date line is led by "Meet-up:", since its band gives the course's hours; the states are `StatusBadge`s under it.
- **New and Edit event** are summary strips on the page, as Create club is (`AppGroup`; iOS a grouped `Form`): Title (with the description), Kind and sport (chips), When, Meeting point, Route, Pace groups and Cap, one open at a time, the title's open first, and Repeats weekly as a switch row under them for a new event. Each strip's summary says what's chosen ("Sat, Dec 6 · 6:30 AM · 2 h", "Not chosen", "None"). The zone sits muted under the meeting point by its full name ("Time zone Mountain Standard Time"), with Change opening its picker; it's never a field of its own.

### Race page
A race is the event page it already is (add-race-organizers, `RaceParts.kt`; iOS `RaceParts.swift`), nothing else on the page moving as its state changes:
- **The map** draws the course segments' lines in order, green start, red finish, in the header map's place.
- **The state band** sits under the title, a tonal strip the page's width: "Starts in 3 days" over "Course open 7:00 AM – 2:00 PM MDT" (both days when the window isn't on the event's day); "● Live · 3 h 12 min left" over "18 racers listed" on the secondary container; "Results" over the count; a muted "Cancelled" over the window. Its words come from `RaceTexts` through the presenter's clock and change at the window's boundaries without a reload; it never animates.
- **Course** right after the title block: a group of numbered rows, each segment's name and length trailing, opening the segment, dividers inset.
- **Results** after the description: "Results open when the race starts" while upcoming; then the top three as the leaderboard's rank rows, the viewer's own place under them when lower (tinted, "You"), and All results opening the race board.
- **Race board:** the segment leaderboard screen reused (`RankBoardScreen`; iOS like `SegmentLeaderboardView`): its rows, its chips (type, Following, age, weight, gender), the viewer's place pinned with the gap to first ("+16:12"), and a muted footnote that only racers who chose it, and only what you may see, are listed. A viewer with a finish who isn't shown gets an `AppNotice` first, "You're not on the results" with their time and Show me. No splits.
- **On the racer's activity:** a "Race" heading and, per race the activity finished, a strip card of the race's name with "Finished in 1:58:30" opening the race, a divider, and the same switch. Only the athlete sees it.
- **Edit event:** "This is a race", offered only to a race organizer's club on a workout with a sport, opens the Race strips under it: Course (numbered rows with move up, move down and remove, iOS in a row menu with the same labels as accessibility actions, then a search adding segments of the event's sport) and Window (opening and closing day and time, defaulting to the event's, summarised "Sat, May 16 · 7:00 AM – 2:00 PM" on one day), saved from the save bar, which holds Save back for no course or a window that doesn't close after it opens or runs over 31 days.
- **Course closures** (add-race-course-grants): the Race strips' last row, after Window, opens one sheet. The row says "Course closures" with the grant's state as a `StatusBadge` trailing it: Not asked (neutral, no icon), then Waiting (pending tone, a clock), Approved, Declined, Revoked, or "Changed · waiting" once the course or window moves after a decision. Its chevron is a forward one (the row opens a sheet; iOS the grey disclosure chevron). A club that isn't a verified race organizer reads "Verify your organization first" in its place. The sheet has Done in its bar, then the intro for its state (what asking gives, or what the answer means and what comes next) beside the badge (or the verify-first `AppNotice`), the closure window ("Sat, May 16 · 7:00 AM – 8:00 PM", both days when it spans two) with "The race window and 6 hours after it" under it, "Who the course crosses" as rows of each organization's name over its role and the course segments it covers, its `DomainBadge` trailing (a spinner, an error row with Retry, or "crosses no one"), Contact and About as fields over their help lines, and Ask to close the course or Withdraw, "Saved with the event" under it until the save bar saves. `CourseGrantTexts` chooses every word, which say course closures and Activity Tracker, never grant or operators.
- **Race efforts on boards** (add-race-course-grants): a segment's leaderboard that a granted race has crossed (`raced`) adds a race efforts chip as its last `BoardChoice` ("Race efforts shown" / "Race efforts hidden", saved with the other choices), which leads the chip row while it hides them, the row scrolled back to its start, so a phone always shows why rows are missing. A race effort the viewer may know as one carries a neutral Race `MarkBadge` after its date in `RankRow` (`badge`), the same mark the race's event card uses; it never names the race.

### Relationship sections
A list of people the athlete is connected to is sectioned by how: Followers and Following by Mutual, Follows you, You follow, then Others (no relation, and the athlete's own row); search results by You follow (mutuals too), then Others. Each section has a heading with its count of what's loaded ("Mutual (2)"), and an empty section is left out; the list's own total stays under the title. A person moves sections on the next load, never while the athlete is looking: following from a row changes its button only.

### Inbox
Everything someone asks of the athlete (follow requests, activity and club invites, a moderator's club reports, and any later kind) waits in one Inbox (`InboxScreen`, `feature/inbox`), and what was said to them is listed under it. It is reached from one entry on their own profile showing what waits and what's new as one count ("Inbox (4)", "Inbox (100+)"; no number once all is seen, or while nothing waits and they approve followers), which You's mark follows (App shells). It asks first and tells second: what waits is a card with buttons, what was said is a plain row. The page follows Decisions lead:
- a quiet lilac banner (a low-chroma primary tint, so a card's filled action stays the loudest violet) leading with what's waiting and what was new as it opened: each numeral at title size, then "waiting" or "new" in body, side by side and one under the other where they don't fit (`WaitingBanner`, `WaitingFigure`; iOS `WaitingBannerRow`), either left out at zero, read aloud as one phrase ("1 waiting, 3 new"), or "Nothing waiting";
- a heading per kind over what waits, each on the page and split from the next by a hairline (`DecisionCard`): the person row, what they ask ("Wants to follow you", or the activity's title over its distance and time), then Decline (outlined) and the one filled action (Approve, View); each kind loads and fails on its own, and one of more than three shows three, then "Show all 8" in place (`InboxFold`), while the lead still counts them all;
- one Declined fold after them, a strip with its count, holding every kind's declined ones under their notes;
- **Your clubs** before the fold, while there is something in it (`InboxClubs`, `InboxClubTexts`): an item for each club that approved a request to join (the club's row, "Approved your request to join", and Open as its one filled action; it counts as waiting), then rows for events the athlete plans to go to that changed. A row is the club's square picture, "**Lone Peak Riders** cancelled an event" (or "changed an event's time", or ": you're off the waitlist"), "Saturday dawn patrol · Sat, 6:30 AM" muted under it on the event's own clock, and the event page's own badge (Cancelled, Time changed, You're going), never a color of its own. A series is one row, the soonest date "and 4 more dates". A row stays until the event is over, its dot only while new. Cards and rows fold together past three. It loads with Latest, which says so if it fails;
- **Latest** last, since it has no end: rows on the page with hairlines between, newest first, a page at a time (`InboxCommentRow`). A row is a 40px avatar, then the writer's name in semibold and why it's here ("mentioned you", "replied to you", "commented"), up to two lines of their words in ink with mentions coloured and none a link, then where and when, muted ("On your Ridge loop · 5 minutes ago"). In a club's discussion that line names the thread and the club ("In Saturday dawn patrol? · Lone Peak Riders · 1 hour ago"): too long, the thread's title alone is cut, and where little of it would be left the club and the time go under it. A club's description is the club's own words, with its square picture and its name as the writer ("Lone Peak Riders mentioned you", "In the club's description · 3 hours ago"). The whole row opens the comment, lit where it was made (Interactive highlight, "Landing"), and nothing on it answers. One not seen yet has a 6px ink dot before the name (`AppUnreadDot`, iOS `UnreadDot`, a club discussion's mark too), by the sentence's first line when a long name or large text wraps it, kept until the athlete leaves the page, and is read aloud "New." first. With nothing yet, one muted line says what will show, in line with the cards' text, as Follow requests says it has none, so neither pushes what follows down the page. What others did are rows of the same list: likes and reposts of one thing are one row, the latest person's avatar and "**Bob** and 6 others liked your activity" over "Ridge loop · 5 minutes ago", never a stack of avatars, back at the top when another comes; a follow, an approval, a join and a quote are each their own ("**Fay** followed you"). Likes and reposts have the dot while new but count nowhere, so they never call for attention, and the amber of a given Like isn't used. When every section fails the page says so once, for the Inbox rather than any one section.

A session that can't decline, or can't list or save what was said, says so once at the top, with Sign in again; its requests offer the filled action alone, and a list it may not read isn't shown at all. A new kind of request joins the Inbox rather than getting its own page.

A club moderator's open reports join it the same way: a Club reports section after Club invites, one item per club with open reports (the club's row, "3 reports to review", Review as its one action), counted in the banner's number. One item per club, not per report, so a busy club adds one.

The banner and the cards are built once (`WaitingBanner` and `DecisionCard` in `:app-common-ui`; `WaitingBannerRow` and `DecisionAnswers` in `iosApp/iosApp/Screens/Decisions.swift`), and Manage club's People draws join requests with them unchanged: "2 waiting to join", then a card per request with the requester's row, their message or "Wants to join", Decline and Approve.

### Manage club
Manage club (`ClubSettingsScreen`) splits what changes the club from who is in it. Owners and admins choose between **People** (where it opens) and **Club** with the page's tabs; a moderator sees People alone, with no tabs. Every choice saves at once; a failed save puts the earlier value back and says why under its area.
- **People:** the requests as in the Inbox; "Invites waiting (n)" with Revoke on each and Invite people as the heading's trailing link; "Members (n)" as person rows split by hairlines, the viewer first ("You · Owner"), then owners, admins and moderators. A member's role is a neutral small badge, and the trailing action is a ⋯ icon opening a menu of only the role changes the viewer may make (none on rows they can't change), Remove in the error colour. A filter field leads the list from 20 members. Open reports lead People as a second waiting banner, "3 reports to review" with Review as its trailing outlined action, over "2 waiting to join". A banned account's request carries a "Banned" status badge beside the name, with a no-entry sign.
- **Club:** strips: Profile (one row naming the club over its sports and home, opening Edit club profile), Access (owners: who can find it, who can join, show members, app access), Rules (a strip with the count, opening to the rules, each opening a sheet to edit, ⋯ to move or delete), Features (Discussions, which only turns on), Ownership (owners: Hand over, opening a picker of members, and Delete club as a row in the error colour).

### Club moderation
Moderating is a pass through the queue, one report at a time (`ClubReviewScreen`; iOS `ClubReviewView`), never a dashboard of tables and filters.
- **The review:** "1 of 4" and Skip in the top bar; a muted line ("Reported in Lone Peak Riders · first 40 min ago"); then, on the page, the subject as the club draws it (a post under its author's small avatar and name; a member as a person row), the reasons as label-and-count rows with the rule reporters cite, and "Earlier: …" opening the subject's past answers in place, split by hairlines; then the notes from reporters as a row quoting the first.
- **The answer bar** sits at thumb height on Surface Variant: Keep, Hide and Take down sharing the width as outlined pills, Take down outlined in the error colour, and ⋯ with Remove and Ban for someone in the club. Nothing in it is filled, so Keep reads as the quiet answer. Answering moves straight to the next report; after the last, "All reviewed" with how many were answered and skipped, and Done.
- **Confirmations** name the subject. Take down asks which rule it breaks, as an `AppChoiceList` with "No rule in particular", in a sheet whose confirm is the destructive outlined pill; Remove and Ban are confirm dialogs.
- **Wide windows:** the open reports stand in the 400dp side pane, the current one marked; the answer bar stays under the review's column.
- **In the club:** a taken-down post is a dashed placeholder ("Taken down by Lone Peak Riders") for everyone but its author; a hidden one collapses to "Hidden by the club's moderators" with Show. The author sees their post whole under a notice in ink ("Your thread was taken down", one line, Appeal as its one outlined action), and after appealing, where the appeal stands. A club with rules shows them, numbered, before Join, with Agree and join.

**The Quiet Answer Rule.** A moderation answer is never filled: Keep is the quiet default and only Take down carries the error colour, as an outline, so a moderator clearing a queue between rides can't take something down by habit.

### Notices
When the athlete is on a page for a reason (their session expired, the app needs new permissions, they just left, they must sign in again for something), the page says so in a notice: a filled tile with no outline (12px corners, 16px padding, 8px between its parts) with a semibold title (titleMedium; iOS headline) and one line in ink at body size (iOS subheadline), with More for anything longer, and at most one action under it, outlined (Sign in again).
- It takes the place of the page's intro, so the field and the main action never move. Where the page's own filled action already does what the notice asks (sign-in's Sign in again), the notice carries no action.
- One notice at a time; the most specific wins.
- A notice is ink. Only a failure takes the error colour, and a failure shows under what failed.
- A fact about what's on the page is a notice under it too: Moderation's says who may see the subject and, for one that isn't public, that this look was recorded, or that the subject isn't under review.

- A name the athlete's account or club will lose to a reservation is said before it's saved: under the name field (Create club, Edit club, Edit profile) as the field's supporting text in the warning tone, the warning glyph and muted text, never the error colour, and Create or Save stay enabled; and once saved, on Organization settings as the notice "Your name is reserved" in the intro's place, with Edit profile.

**The Notice Is Ink Rule.** A notice (why the athlete is here, what a page's subject is) is a filled tile in ink with at most one outlined action. Only a failure takes the error colour, and it shows under what failed. A notice replaces the page's intro and never moves the field or the main action.

Built once per platform: `AppNotice` (`ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`) and `NoticeCard` (`iosApp/iosApp/Design`; `framed: false` in a grouped form's row, which is the card already). Signing in again is the shared one (`SignInAgainCard`, which a list places with `signInAgainItem`; iOS `SignInAgainNoticeRow`): "New permissions needed", its line, the error's own words under More, and Sign in again. A list's other failures stay `ErrorText` / `ErrorMessage`.

### Banners
A tonal banner (`AppBanner`, `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`) says something about the work right under or around it that the athlete should know or decide while they're there: a file's time zone to choose, duplicates found, thresholds a save will update, a save that stopped, a lost GPS fix.
- **Style:** full width, the theme's medium corners, 16px by 12px padding, the text in body size. Info is the secondary container with its ink; Error is the error container with its ink. No border, no shadow.
- **Parts:** an optional leading glyph (the lost fix's), the text (and a field, when the banner asks for a choice), and at most one text button at the trailing edge (Review, Retry, Dismiss).
- A banner is about the work in front of the athlete; why they're on the page at all is a notice (Notices), and a failure of one field shows under that field.

### Sign-in
The first screen says what's different in three numbered promises (your activities live in your account, you choose who sees each part, leave any time), then the handle field and the filled Sign in, then "No account yet? Create an account" as a text link. A notice replaces the promises, and under an expiry or a sign-in-again notice the filled button reads "Sign in again". Every promise, like everything a sent report says happens next, states only what the specs guarantee.
- **The page:** on Android and iOS the app's name and the headline stand large and white in the sky over the default ranges (Phone sky; displaySmall, iOS largeTitle), the rest in the column under them, and while handles are suggested the sky shortens. On desktop, a column at most 420px wide with 24px sides: the wordmark in ink (titleMedium semibold), a semibold headline (headlineSmall; at a phone's width its two sentences take a line each, as on the web: under 600dp, iOS's compact width), then one group of numbered rows split by hairlines: a numeral disc, a semibold title (titleSmall) and a muted line at body size, More where one line can't say it all.
- **Numerals** (`AppNumeral`; iOS `NumeralDisc` and `NumberedRow`): a 28px disc on the surface's highest tone (iOS tertiary system fill, growing with the text), the number semibold in ink, never the brand colour, 12px before its row's content. A list of one is a sentence, with no numeral.
- **At thumb height only where there's a thumb:** in a Compact window (and always on iOS) the promises scroll above a bottom part pinned over the keyboard: the field, a failure under it in the error colour, Sign in (or the waiting line with Cancel, or progress) and the link. A wider window has no thumb, so the whole column is centred, the controls under the promises. Either way the link keeps its space while it's withdrawn, so waiting for the browser doesn't move the field.
- **On the web** (under `LocalWebChrome`, which only the signed-out web frame provides here): no wordmark; the headline is the page's heading in the sky (under 600dp its two sentences take a line each, "Track every sport." over "Keep your data."), with one muted line 6px under it saying what the app is ("Your activities live in an account you own, and you choose who sees each part."), wrapping once on a phone. Under the sky, from 840dp, the promises (or the notice) sit beside a sign-in group at 1.25 to 1, 40px apart: the group headed Sign in, then the field, Sign in and the link as on a phone. From 600dp narrower, the promises sit above the sign-in group; under 600dp it has no heading, and the field, Sign in and the link sit bare under the promises (or the notice), as on a phone. The page scrolls in the readable column and ends with the site footer. Back from the account's server, while sign-in finishes, the page is "Signing you in…" in the sky over a spinner, under a bar showing only the mark, so the front page never flashes.
- **A shared link waiting** for sign-in (`LoginNotice.Shared`, last in the notice order) takes the promises' place on every platform: "Someone shared an activity with you" (or a profile, club, place, post or page) over "It opens once you've signed in. What you can see depends on who it's shared with." On the web the sky's heading then names it ("Sign in to see this activity"), with no line under it. Over a shared page that asked (Shared pages, under Web shell) the heading names what the visitor tried instead ("Sign in to like this activity", "Sign in to comment", "Sign in to repost", "Sign in to see more from alice", and "Sign in to see more" for anything else on the page), and the notice's line says Back returns to the page, which opens again once signed in. A link the app opened itself (a recording's notification) names nothing.
- **Create an account** opens as a sheet over sign-in: a semibold title with Cancel, an intro saying the account is made at a host, the sign-up's status under it (in the error colour only when it failed), then a section heading over the hosts as one group of rows (name, what its live check found, how sign-up works there, Sign up outlined), then Another host by address with Check outlined.
- **A sent report** says thanks (titleLarge semibold), then under a section heading what happens next as numbered rows. When blocking is offered, a group headed "Stop seeing <name>?" says what blocking does, with Done outlined beside the destructive "Block <name>" at its trailing edge; with no offer, Done is the filled, full-width action.

### Navigation
- **Style:** platform shells (`AppShell`), built from the shared pieces (App shells, below). Android's attached dusk bar under 600dp and its attached dusk rail above, desktop's inset dusk panel and unified toolbar at every width, the website shell on the web at every width (Web shell, below), on iOS the system tab bar with the feed's dusk accessory, and a sidebar on iPad. On the web, where the bar is the brand colour, the active destination is underlined in white. Full-screen flows hide every shell.
- **Android phones** (under 600dp): Material 3 Expressive's short navigation bar (`ShellBar`), attached at the foot on dusk (the deeper attached dusk in dark mode), no shadow and no week mark, its dusk running under the gesture or button bar. Feed, Explore, Clubs and You (the avatar, ringed white when chosen), each labelled; the selected one a violet pill with its icon and label white, the others white at reduced emphasis, the pill moving as Material's own (the old fades as the new grows in place). Add (`ShellAddFab`, the violet toggle FAB) floats 16dp above the bar at the trailing edge on every page with the bar; it slides away once a page scrolls down 8dp and returns on any scroll up, at the content's end, and on a new page. Pages leave 88dp under their content for it (`LocalShellFabInset`, which `AppScaffold` adds to its padding), and a page with a bottom bar of its own (a Save bar, a comment field) covers Add, which steps aside. The on-screen keyboard hides the bar and Add.
- **Android tablets** (from 600dp): Expressive's wide navigation rail collapsed to 96dp (`ShellRail`), full height on the same attached dusk, no shadow, inside the display cutout and system bars. Add heads it as a 56dp violet toggle (`ShellAddRailFab`) whose choices open beside it as the FAB menu's pills, over a scrim on the page; then the destinations with their labels, the selected one a violet pill. No week on the rail: the feed's sky is the week.
- **Desktop panel** (`DesktopPanel`, `NavigationStyle.Panel`; ui/app-shell): a floating dusk panel inset 10dp from the window's edges, 14dp corners (in dark mode with the floating hairline), at every width. From 840dp it is 220dp wide: Feed, Explore, Clubs and You in 32dp rows (19dp icons in the near-range violet, names in white at 82%, the selected row the violet pill in white), then "Your clubs" (13px bold, white at 55%) and the athlete's clubs, logo and name, each with a count of discussion threads moved (a chip of white at 18%: violet stays the selected row's and Add's) since they last looked, opening the club's page on Clubs. Under 840dp it collapses to a 64dp column of the same icons, then the clubs' logos with a dot for unread, each named by a tooltip beside it. Rows lighten on hover and show the hand cursor. Hiding the sidebar (⌃⌘S, Ctrl+Alt+S elsewhere, or its toolbar button) removes it at any width. On macOS its top leaves the traffic lights their row.
- **Desktop toolbar** (`DesktopToolbar`; ui/desktop-window): one 52dp row across the content's top over a light hairline (`outlineVariant` at 35%), the page's ground, holding every page's bar (`LocalDesktopChrome`): the sidebar button, Back and Forward (each tab keeps the pages Back left until another is opened), the page's title in semibold `titleMedium` once its large title has scrolled away (or its own headline has gone), the page's actions, a 290dp search field (8dp corners on ink at 5%, "Search athletes, clubs, segments" and its shortcut; Return opens Search with the query), and Add activity, the split button as a 30dp toolbar control (8dp corners, 13px semibold, 15dp icons). Each button's tooltip names its shortcut ("Back (⌘[)"). Pages draw only their large title inline at their top (30px bold, its start on the edge of the cards in the page's readable column; `DesktopTopBar`), which scrolls away under the toolbar. Full-screen flows keep their own bars. Over Settings' split the toolbar reads "Settings" from the start, with no large title over the panes (`LocalShowLargeTitle`), and only the page heads its pane (App shells, Settings split). On macOS the toolbar is the title bar's row, its empty space dragging and zooming the window; on Windows and Linux it sits under the system's title bar and the menu bar.
- **Desktop menu bar** (`AppMenuBar` in `desktopApp`): File, Edit, View, Go, Window and Help, the system menu bar on macOS, each item showing its shortcut and disabled while it can't run (a full-screen flow, Back at a tab's first page). The window reopens at its size, place and sidebar.
- **iPhone** (ui/ios-native-shell): Apple's tab bar on its own Liquid Glass, Feed, Explore, Clubs and You (the avatar) as four tabs, no Search button drawn apart; nothing custom behind the bar or the navigation bars, and the bar never minimizes on scroll. From iOS 26.1 the bar's bottom accessory (`FeedAccessory`, `Shell/`) is a dusk pill on Feed only: "Your week" over this week's time, the seven mini bars (today white) and a white Add disc opening Add's system menu, and the feed's own bar then has no Add. While a recording runs it is the recording on every tab instead, Music's mini player's pattern: a red dot (muted while paused), the time, the distance and sport muted, and a white Pause or Resume disc; a tap elsewhere opens Record. Both are drawn on dusk with the dark appearance's hairline, never on glass. Before 26.1 there is no pill: Add stays in the feed's bar and the week is the sky's alone.
- **iPad:** sidebar-adaptable tabs, the system's sidebar opening with an Add activity row (Add's system menu), then Feed, Explore, Clubs and You, then Your clubs: each club's logo (its initial on its colour until loaded), name and unread discussion count as the row's badge, hidden with no clubs; a club opens its page on Clubs. The athlete can collapse the sidebar to the top tab bar. Settings' split follows the width its column gets beside the sidebar (`settingsSplitFits`).

### Phone sky
On Android and iOS the first page of Feed, Clubs and You, and sign-in, open in the web's sky (ui/phone-sky; `TabSky` and `SkyMemory` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`; `Design/TabSky.swift`, `Design/SkyRanges.swift` and `Screens/WeekSky.swift` on iOS). A page asks for it; Explore, pushed pages and full-screen flows keep plain bars.
- **Colour** (`SkyPalette` in `:core-model`, which the web's sky reads too): sky, far range and near range as on the web, #5B3FC4, #7C63DC and #B9A8FF (dark #33267A, #4A3A9E, #6E5AC8), white type, muted type white at 80%, today white. The weekdays' initials on the near range are dusk in light and white in dark. Status bar icons are light.
- **Shape:** the ranges end flat on the page's ground. The feed's are 148dp tall over a 24dp foot for the initials, Clubs' and You's 88dp, sign-in's 112 to 120dp, on the default ranges. A wide iPad's feed keeps one sky with 76pt ranges above both columns, its title in the bar. Sign-in's headline and ranges shrink in a short window or at large text, so a notice shows whole.
- **The feed's week** (`SkyWeekHead`; `WeekSkyHead`): the dates in one muted line, then Time, Distance and Activities large in white over muted labels, with nothing in a card. "Nothing recorded this week" takes the figures' place at the same height.
- **Reading a day:** a tap or a sideways slide shows the day's white pill over its summit, a haptic tick at each day, gone 1.5 s after the finger lifts. A slide up or down is the page's scroll.
- **Motion:** the ranges rise over 600ms the first time the week shows. Back from saving an activity, today's peak grows from its last height with one haptic and shows its label for 2.5 s. Reduce Motion draws both at once.
- **Scrolling:** the scene leaves with the page and the title stays on a violet bar (on iOS a large heading in the scene until it has gone, then the bar's inline title). iOS's bar buttons sit on the violet with no glass, which turns lilac under white icons. In a window too short for the scene Android starts with the bar alone.
- **You:** in one column the photo stands on the sky's edge, ringed in the page's ground, with the name under it; the bar's title waits until the name has gone. A window with a side pane keeps the photo beside the name.

### App shells
The pieces every platform's shell shares (ui/app-shell; `.impeccable/surfaces/app-shells-dusk-dock.md`), so each platform's navigation is built from them rather than drawn again.
- **Palette** (`ShellPalette` in `:core-model`, the one source; `ShellColors` and `shellColors()` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`; iOS's `ShellColors.swift` over the catalog's `ShellDusk`, `ShellDuskAttached`, `ShellBarPast` and `ShellHairline`, which a Swift test holds to the palette): dusk #2B2140 (dark #2A2140, attached navigation #1E1830) is navigation's ground and the Your week card's; Ridgeline Violet #5B3FC4 the selected destination's pill and Add in both modes; white and white at 72% (70% in dark) on dusk; past days' bars #9C86F0 (dark #8E78E0), today's white, an empty day white at 20% and a later one at 10%. In dark mode floating dusk takes a 1px #CABEFF hairline at 15%. The web chrome's light dusk and near range are the same constants; its dark dusk stays its own deeper #1F1830.
- **Your week card** (`YourWeekCard` in `:app-common-ui`; `YourWeekCard.swift` in `Screens/`; its words and bars `YourWeekTexts`): the first item of the athlete's own feed on desktop (the web keeps its week for its side column, and Android and iOS hold it in the feed's sky; the views stay for a feed that isn't a tab's first page), a 20dp-rounded dusk card. "Your week" in semibold white with the dates muted at its end, then Time, Distance and Activities, each value semibold over its muted label, then seven 48dp bars Monday first, each over its initial: a day's height its moving time against the longest day of this week or last, past days violet, today white with its initial bold, later days faint, a day with nothing a 4dp stub. Under 560dp wide the figures sit over the bars; from it, beside them (the bars at most 360dp). With no activities yet it folds to one 56dp row, "Your week" over "No activities yet" with a violet Add pill at its end, and the first activity opens it on `StripMotion`. A screen reader reads it as one sentence ("Your week, Jun 1 to 7: 6 hours 12 minutes, 31.4 miles, 4 activities. Active Monday, Wednesday and Thursday.").
- **Add** (`ShellAddChoices` in `:app-common-api`, the one rule: Record where the device records, then Manual activity, then Import a file; a choice opens on the current tab's stack, `SessionHost.add` on iOS): Android's Material 3 Expressive FAB menu (`ShellAddFab`, a violet toggle over a scrim, its items in a column above it, Back closing it), desktop's split button (`ShellAddSplitButton`, a violet pill whose main part opens Manual activity and whose arrow lists the choices) and iOS's system menu (`ShellAddMenu`, from whatever label the shell places, the folded card's included). While a shell offers Add (`LocalShellAdd`, which the web header provides too) the feed hides its own Add and Android's Record button.
- **You** (`YouAvatar` in `:app-common-ui`; `YouTabImage` in `Shell/`): the athlete's photo, round, in place of the person glyph in the bar, rail, sidebar and iOS tab bar, from `SessionRunner.ownAvatar` (the profile at start, read again after each save). Chosen, it shrinks inside a 2dp ring with a 1dp gap, white on dusk and violet on a light bar or iOS's glass; with no photo, or while it loads or fails, the person glyph stays, filled when chosen. On iOS it is drawn into an image kept in its own colours, since a tab bar tints its icons. While the Inbox holds anything, waiting or new, You is marked (`InboxMark`): a small near-white dot at the avatar's top corner in a ring of the bar's own dusk, never red, amber or violet, on Android's bar and rail, desktop's narrow panel and the web header's You, and on the web's menu button in a window too narrow for that. Desktop's wide panel shows the number in the clubs' chip, and iPhone and iPad the system's own badge with it ("100+" past 100). It is read with its name: "You, 4 in Inbox".
- **Settings split** (`SettingsListDetailDecoration`, `PaneHeader` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`; ui/settings-layout): on Android, desktop and web one heading spans the list and its page, never a bar per pane: on an Android tablet one top bar, "Settings" with back; on desktop the toolbar's title; on the web the sky (Web shell). The list draws no bar of its own (`PaneHeader.Hidden`), its title and back handed to that heading. The page heads its pane with a small header (`PaneHeader.Compact`): a 48dp row on the pane's own background with no container or elevation, the back arrow when deeper than the pane's first page (none on the web), the title in semibold `titleMedium` on the edge of the page's readable column, the page's actions trailing, and a 1dp Outline Variant hairline under it once content has scrolled beneath. iOS keeps its own column headers (`PageBar`).

### Web shell
The web (wasmJs) app frames its screens as a website, not an app (`NavigationStyle.Website` in `AppShell`; ui/web-shell). Web only: Android keeps its bar and rail, desktop its panel and toolbar, and iOS its tab bar. The shell provides `LocalWebChrome` to the screens; the shared screens draw no differently except where a wrapper reads it.
- **A full-screen flow** (a form, a map, a photo) opens over the page as it was: the page keeps its own frame (`PageFrame`) until it has gone, and the header fades with the page change.
- **No back button**, in a heading, a pane or a full-screen form: Back is the browser's, which runs the page's own back, so a form with unsaved changes asks first (ui/web-history). Escape does the same.
- **The bar** (`WebHeader`, `composeApp/src/commonMain/kotlin/io/github/solcott/activitytracker/app/nav/WebHeader.kt`): pinned at the top over every page, 60dp tall under the browser's top inset, on the sky, its row capped at 1104dp and centred with 32dp side margins (16dp under 600dp). From the start: the peak mark (a two-summit glyph, 26 by 18dp) and the app's name in bold `titleMedium`, one target that opens Feed; 28dp on, the Feed, Explore and Clubs links in `labelLarge`, muted white until hovered, focused or current, the current one in white with a 3dp white underline as wide as its text (focus adds a 2dp white ring); then the shown page's title (below); then, 14dp apart at the end, Add activity, a white pill with the add icon and a semibold violet label opening a menu of Add manual activity and Import activity file, and You, a 36dp ring (white at 16% fill, a 2dp white outline at 50%, solid while the profile shows) round the person glyph, which fills while current. The mark, Add activity and You take the same 2dp white focus ring, 3dp outside their shape, so focus shows on the sky and round the white pill. Rings and the focused look show only for keyboard focus, as a browser's `:focus-visible` (`ProvideFocusVisibility`, `collectIsFocusVisibleAsState` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive`): a click leaves no ring, and the next key press shows it. Feed's own Add menu steps aside for the bar's.
- **Compact** (under 600dp): the mark and name, then a round Add (the icon alone) and Menu, an icon button opening every destination with the current one checked.
- **The page's heading in the sky** (`SkyTopBar` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive/WebChrome.kt`, drawn by `AppTopBar` while `LocalWebChrome` is set): the sky continues under the bar, holding back, the title as a heading (40px on a 48px line, tracked −0.6px, from `displaySmall` at its weight, in white; `headlineMedium` under 600dp; up to two lines before it ends in an ellipsis; a picker when it has a title menu) with its muted subtitle under it, and the page's actions at the end, on the same 1104dp row and margins, 28dp from the bar (12dp compact). Under it the two ranges (`RidgeRanges`, or `WeekRanges` from the week): 120dp tall (72dp compact), the far range behind the near, closing on a 6dp strip of the page's own background. A page named by a place sign keeps only its actions, in a 52dp violet strip with no title and no ranges, so its map has the room; the activity page's sky holds its title and sport icon (28dp), and its activity header leaves the title out.
- **The default ranges** are a fixed drawing, not data: straight slopes between set points, each peak and valley eased over 0.16 of the slopes either side (`EASE`), laid out at a fixed 1440dp span that is centred and repeated across a wider window and cropped in a narrower one, so a narrow window shows fewer peaks rather than steeper ones. Every page draws them except the two below, and so do those for another athlete, signed out, or with no activity in either week.
- **The ranges from the week** (`WeekRanges` in `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive/SkyWeek.kt`, from the `SkyWeek` that `skyWeekOf` builds in `:app-common-ui` and `AppTopBar(skyWeek)` takes): on the feed and the athlete's own profile the near range is this week, Monday first, and the far range last week, a peak per day at the middle of its seventh, ground at each day's edge, eased as the default ranges are. From 600dp the seven days span the content's 1040dp, lined up with the cards, and low foothills carry both ranges to the window's edges: a summit every 56dp (near) or 80dp (far), the first slope starting at the week's edge, at most 24% (near) or 30% (far) of the height and half that by the window's edge (`FoothillStyle`); under 600dp the week spans the window, with no foothills. A day's height is its moving time over the busiest day of either week, never over less than an hour: a full near peak reaches 82% of the height, a full far one 78%, from the ground at 89% down. A day with nothing, and a day still to come, are ground. No figures, axis or other athlete's week are drawn in the sky.
- **A peak's label:** pointing at one of this week's days up to today, or focusing the ranges, shows a white pill over its summit in the sky's ink (`labelMedium`, 10dp by 4dp padding, "Fri · 1 h 35 m"), 8dp over a 4dp white dot on the summit as drawn (`summitY`, where the eased round actually peaks), kept inside the week's width and the page's margins (16dp on a phone); a summit too near the sky's top for it (a tall day on a phone) puts it beside the dot instead, on the side with room, so it never covers the heading or its actions. The ranges are one focus stop: focus starts on today, the left and right arrows move along the days up to today, and leaving or blurring hides the label. A day to come shows none.
- **In words:** the week's ranges are described to screen readers ("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h"), the shown day as their state; nothing of it shows on screen, since the Your week card holds the figures. The default ranges stay decorative.
- **The grow-in:** the first time a page shows the week in a visit (kept in the page's saved state, above the choice of ranges), both ranges rise from the ground over 600ms, easing out from the first frame (Material's emphasized decelerate, `CubicBezierEasing(0.05, 0.7, 0.1, 1)`), each day on its own animation. While the week is still loading the page draws flat ground with the foothills (`SkyWeek.Pending`), so the week rises from what is already there rather than replacing the default peaks. A later change to the week moves each day from its height to the new one on a no-bounce spring, carrying its speed if it interrupts the rise, never from the ground. With reduced motion (`reducesMotion()`: the browser's `prefers-reduced-motion`, Android's animator scale at 0) they show at their heights, and a change shows at once.
- **Scrolling** (`exitUntilCollapsedScrollBehavior`, which `rememberAppTopBarScrollBehavior` gives in the web shell): the heading and ranges scroll away with the page unsquashed (the sky's height shrinks by what's scrolled and its content moves up by the same) and come back only at the top. Past 70% gone, the page's title fades into the bar after the links, beyond a 1dp by 24dp divider of white at 28%, in `titleMedium` white, keeping its title menu and ellipsizing only when it must. Once the sky is wholly gone the bar takes a 6dp shadow, since content now passes under it.
- **The footer** (`WebChromeFooter`, with the shell's `WebFooter` as its words): closes every `ListScreen` list and `ReadableScrollColumn`, spanning the window even under a padded column. The ranges again, mirrored so the peaks don't repeat the header's, 96dp tall over the page's background, the near range in the dusk so they rise straight into a dusk band; in it, on the 1104dp row (20dp top, 40dp bottom): the app's name in bold `titleMedium` white with its tagline muted under it (at most 320dp wide), then Explore (Feed, Explore, Clubs) and You (Profile, Settings, Export your data) as columns with a semibold `labelLarge` white heading over muted `bodyMedium` links that turn white and underlined on hover or focus. The about block takes two shares to each column's one, 32dp apart; under 600dp it sits over the two columns. A fourth column, About, holds Privacy (the AppView's public `/privacy` page, linked once its text is approved, and always in debug builds), Source code (debug builds only) and "Signed in as @handle", the handle an underlined link to the profile, on one line where it fits (a longer handle wraps whole under "Signed in as", still underlined); under 600dp About folds into one muted `bodySmall` line under the columns, its parts joined by " · ", each a 48dp-tall target. A list in the shell has no bottom padding of its own; the footer brings it.
- **Where the footer goes** (`FooterAtFoot`, `webFooterItem`, `PanesThenFooter`): it ends every web page. A page shorter than the window puts it at the window's foot, never mid-window; a loading, failed or empty page keeps it there under the state; a paned page (the activity page, a profile, a club) shows it full width after both columns, once the longer one ends, its panes taking the window and scrolling first; a full-window map (map browse, a map sheet, a place, an enlarged route or segment map) has none (`LocalShowsFooter`).
- **The filter button:** once the page's title has faded into the bar, a page may add one control after it (`WebHeaderExtra`, 16dp after the title): the feed's is one `AppMenuChip` naming both filters ("All types · Any time"), opening the same choices as the sky's chips, from the same sub-screen state.
- **Content inside** keeps its measures: cards cap at 1040dp and a reading list at 720dp (Wide windows), starting under the heading from 840dp, on the page's own ground, in the calm system of every other section. The sky never reaches into the content.
- **Settings' split** (`SettingsListDetailDecoration`, `SplitScroll`; ui/web-shell): one sky over both panes, never over one, its heading "Settings" with Settings' own back (handed up from the list's bar, which draws nothing in its pane). The list (360dp) and the page sit under it within the shell's 1104dp row and margins, the list's edge on the wordmark's. Scrolling either pane lifts the sky first and the bar takes "Settings"; it comes back only once both panes are at their tops. The panes take the window's height less the sky's, growing as it goes, and the footer runs full width under both, reached by scrolling on once both panes have ended (a pane that fits counts as ended; a fling that ends a pane stops there). The page heads its pane with the small pane header (App shells, Settings split).
- **Signed out** (`WebSignedOutShell`, `WebHeaderMode.SignedOut`; ui/web-shell): sign-in is the site's front page, in the same frame. The bar keeps its measures and holds the mark and name (back to the page's top), then at the end Sign in, a `labelLarge` link in on-sky muted at rest, white and underlined on hover or focus, and Create an account, the white pill with its semibold violet label where Add activity goes; no Feed, Explore or Clubs, since only a shared Public activity or post is browsed signed out (Shared pages, below). Compact, it is the mark and a white Sign in pill, and Create an account sits on the page under Sign in. The header's Sign in moves focus to the handle field and scrolls it into view; Create an account opens sign-in's own. The sky draws the default ranges, never a week. The footer holds the name and tagline and About (Privacy, Source code in debug builds), with no Explore, You or "Signed in as"; under 600dp About folds into its muted line as signed in.
- **Shared pages** (`SharedActivityScreen`, `SharedPostScreen`; feed/signed-out-pages): a link to a Public activity or post opens that page in the signed-out frame, the same page a follower sees less everything that isn't Public, never a teaser. The sky holds the title and, under it, the author and handle; a post's title is the author's name. Other people show only as counts and the comments written for everyone; likers, reposters, quotes and Together with stay behind sign-in. One card follows the social card (`SignInCard`, `:app-common-ui`): "See more from <author>" in `titleMedium` semibold, one line saying what signing in adds and what the app is, then Sign in filled beside Create an account outlined, or, in a Compact window, Sign in full width with Create an account as a text link under it. In a wide window with cards it ends the side pane; with none the page is one centred column. Every act and link on the page goes to the front page, which names it (Sign-in, above); browser Back returns. A link the page can't show (not Public, opted out, taken down, gone) meets the front page with the shared-link notice, exactly as any waiting link, so a visitor can't tell them apart. Signed-out pages say `noindex`.
- **Showing signed out is the athlete's choice:** Settings' Privacy & sharing has a switch row after Privacy zones, "Show to people who aren't signed in", on by default, its one line saying Public activities and posts open from a link without an account, with More for the rest (an explanation, as Explanations says); the switch follows the athlete's own choice, and while Bluesky's own setting hides them from people who aren't signed in a note under it says so, since that hides them here too. iOS draws it as a `SettingSwitchRow` in the same place.
- **Not in the shell:** full-screen flows, and the insides of Settings' two panes (`LocalWebChrome` is null there), whose sky and footer the split draws once over both.

### Trail Rating Line
*Signature component.* A map line or swatch drawn in trail-sign colours on a contrasting casing: white on dark for Easiest, a white casing for the rest, and a double black line with a white centre for Extreme. The same drawing appears on maps and as a short swatch beside a rating's name in lists (`RatingSwatch`), so the legend and the map always match. On a trail sign the ratings are shapes instead, as trailhead boards draw them, on a cream tile: a circle (white for Easiest, green for Easy), a blue square, a black diamond, two black diamonds.

### Stat Block
*Signature component.* A large, semibold value with a small muted label and unit, laid out in rows or grids on activity cards and detail pages. It's the most repeated pattern in the app and the main place the type hierarchy shows.
- **Order:** the value over its label, everywhere: the activity header's figures (the activity's hero), an open card's headline, profile counts, segment figures, a feed card's stats, overview tiles. A strip's single line reads value then label.
- **Drawing:** one component per platform (`AppStat`; iOS `StatBlock`), with tabular figures so columns of numbers line up.
- **A totals card** (a club's Stats) holds two or three Stat Blocks in equal thirds under a muted title line, never a figure strip: it doesn't open.
- **Tables are the exception:** in a label-and-value table (a card's other figures, threshold rows), the label leads on the left and the value sits on the right, at body size and medium weight.

## Do's and Don'ts

### Do:
- **Do** build every Compose screen from the `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive` wrappers and every iOS screen from `iosApp/iosApp/Design`.
- **Do** keep the brand colour on actions, selection and focus, and amber on likes and highlights.
- **Do** put a group on the page under a heading, and split only its rows with hairlines.
- **Do** lay out by window width (Compact, Medium, Expanded), never by platform.
- **Do** check every new colour in both light and dark schemes; the bright amber is for dark only.
- **Do** let numbers lead: values larger and heavier than their labels and units.
- **Do** give icon-only buttons a content description.
- **Do** fold a group of details into strips that open in place, from the shared strip, never a new one per screen.
- **Do** put the value over its label in every stat, from `AppStat` / `StatBlock`.
- **Do** keep the open page's rhythm: a 16px gutter, 40px above a heading, 10px below it, 24px before a group with none.
- **Do** draw zones in the training-zone palette, wherever they appear.
- **Do** add a new repeated piece to `ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive` or `iosApp/iosApp/Design` (and the iOS design gallery) the second time it's drawn, not the fourth.
- **Do** build Save, Manual activity and a single import from the one activity form, and Edit activity from its strips grouped by what they change.
- **Do** put Save for an edit of something saved in the save bar, naming what changed.
- **Do** draw every listed activity or post with the feed item: on the page with no container, author and title over the picture, one quiet action row, grey bands between, one column.
- **Do** draw every like, comment, repost and quote control through the action row; **don't** colour a count violet or print a zero.
- **Do** put items that need a decision first, with a count and a filter to them.
- **Do** draw a status as an ink icon, and say it in words when it changes.
- **Do** list three or more choices as rows in their strip, each with a line saying what it means.
- **Do** fold a long explanation under More, after one line of its own, and never a destructive action's consequences.
- **Do** draw every listed person with the person row, and section lists of connections by relationship.
- **Do** draw every listed place with the place row, and pin a selected place's card over the list beside its map.
- **Do** send anything someone asks of the athlete to the Inbox.
- **Do** replace a page's intro with a notice when the athlete is there for a reason, and keep the field and action where they were.
- **Do** state on sign-in, and after a report, only what the app guarantees.
- **Do** number steps with the grey numeral disc only when there are two or more.
- **Do** keep the violet sky, ranges and dusk outside the page, on the web and on phones: its bar, headings and footer, never a card, row or control.

### Don't:
- **Don't** colour static text violet or amber: sport labels, ranks, notes, change figures, warnings.
- **Don't** hand-build a strip, a stat, a toggle row or a page-link row.
- **Don't** use colour literals in iOS screens.
- **Don't** use orange as the brand primary, now or in any replacement palette.
- **Don't** use trail-sign green, blue or black for anything but difficulty ratings.
- **Don't** add custom drop shadows to cards or rows.
- **Don't** make iOS look like Material, or Android look like iOS. Each platform keeps its own controls.
- **Don't** let the violet drift toward blue, or use a purple for a chart's other lines: either would read as the brand or as a trail rating.
- **Don't** tint the light neutrals violet; they're plain grey by design.
- **Don't** put form fields on a live capture screen; they wait for the Save step.
- **Don't** let a filter hide items by default; list everything until the athlete narrows it.
- **Don't** outline or box a group, or put a tile inside a tile.
- **Don't** use tabs for a setting, radios for a filter, or chips for a page's views.
- **Don't** draw a privacy zone in the brand colour or show where the athlete chose it: only the stored circle, dashed in ink.
- **Don't** put a filled button on every row of a list; one filled action per card or region.
- **Don't** fill a destructive action, or colour a notice that isn't a failure in the error colour.
- **Don't** put Save in a top bar or after a form's last field: a form commits from its save bar, and a sheet from its header.
- **Don't** colour a tick's result: a send and an attempt differ by the weight of an ink outline, and a pyramid stays one violet.
- **Don't** draw a sky on desktop, on a page pushed over a tab's first page, or over one pane of a split: over Settings' split on the web one sky spans both panes, and on the apps one plain bar does.
