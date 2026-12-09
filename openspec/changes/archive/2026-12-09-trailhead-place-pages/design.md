# Design

## Context

See proposal.md for why. What the approach builds on:

- **The Trail page already has the sheet.**
  - Compose: `MapSheetLayout` in `:app-common-ui`, used by `PathUi` and Record, with `MapSheetDetent` Peek, Middle and Full.
  - iOS: `MapSheetLayout` in `PathPage.swift` and `MapBrowse.swift`.
- **The Segment and Dive site pages scroll instead.** Each is a scrolling column with the map at the top: `SegmentUi`/`SegmentPage`, `DiveSiteUi`/`DiveSitePage`.
- **The sign's choice of look needs no new data.**
  - Browse's surface filter already classes a line as paved, mixed or unpaved: `SurfaceClass.of(TrailAttributes)` in `:app-common-api`, paved at 80% or more of the known length.
  - Paths carry `kind` (trail or road).
  - Ratings come from `TrailRating`.
- **Each page's state already holds its content.**
  - Conditions: the dive site's `conditions`, and the segment's and path's reports.
  - Dives with their media: `DiveSiteState.dives`.
  - Boards: the segment's.
- **The work comes in after the earlier UI changes.** It follows `align-actions-and-badges`: status badges (`StatusMark`, `StatusBadge`) are what the sign's status uses.

## Goals / Non-Goals

**Goals:**
- One sign component per platform, used by all three pages, whose look follows from one shared rule.
- The Segment and Dive site pages move onto the same sheet layout the Trail page uses, on both UIs.
- The title rule holds on every page with a headline, not just place pages.

**Non-Goals:**
- No new queries or presenter loading. The one new field is the dive site conditions' `latestOn`, the newest dive's date, which the AppView already read when it summarised them; it is served as the Regulars board serves each regular's latest visit date.
- The dive site's photo strip uses the dives it has already loaded; it doesn't add a media query.
- Map browse, the place rows and their swatches are unchanged.
- The activity page's look waits for `trailhead-activity-page`.
- Route numbers on the paved sign are out of scope: we don't store them.

## Decisions

### The look is decided in Kotlin, once
- **The rule:** `PlaceSign` in `:app-common-api` (`app.segment` beside `SurfaceClass`) gives the sign's `look` (`Trail`, `Paved`, `Dive`), its kicker `AppText`, its mark (the `TrailRating`s, or the flag), its name, its `StatusMark` and its figures as `StatText`s.
  - Pages build one from their state: `SegmentState.sign`, `PathState.sign`, `DiveSiteState.sign`.
  - Both UIs draw it, and Swift never repeats the rule.
- **Which look:**
  - `Paved` when `SurfaceClass.of` is `PAVED`, or for a path whose `kind` is road and whose surface is unknown.
  - `Dive` for a dive site.
  - `Trail` otherwise.
- **Alternative rejected:** a new "mostly paved" (over 50%) threshold. Rejected because browse already names 80% paved as Paved and the user grouped mixed with dirt; one threshold keeps the browse filter and the sign in agreement.

### The sign is a design-system component on each platform
- **Components:** `PlaceSign` composable in `:app-common-ui`; `PlaceSignView` in `iosApp/iosApp/Design`.
  - Each draws the panel, the kicker, the mark, the name, the badge and the figures as Stat Blocks in white or cream.
- **The paved sign's centre line is a layout row,** not an overlay. It's a full-bleed dashed stroke between the name block and the figures, so a wrapped name or a large text size moves it down. The edge lines are thin strokes at the panel's top and bottom edges, inset from the corner radius.
- **The trail sign's routed border** is an inset stroke pair: a 5 px band at 33% over a 2 px line, in the panel's own brown, lighter. The rating shape sits on a cream tile.
- **The flag** is drawn: a red field with a white diagonal, edged white, about 64×46 points. No raster asset is needed.
- **Colours are a fixed palette,** like the trail ratings: `PlaceSignColors` in `:ui-designsystem` (beside `TrailRatingColors`), mirrored by `PlaceSignStyle.swift`.
  - Light and dark use the same values.
  - The paved and dive signs add a hairline in `outline-variant` against a dark page.
  - Values: park brown `#5A3E2B`, cream `#F3E6C8`, asphalt `#2B2B2B`, centre yellow `#F2C200`, navy `#1A3A8F`, flag red `#D21F26`.
- **Alternative rejected:** theme roles. Rejected because the sign means the same thing in either scheme, as the trail rating colours do.

### All three pages share one map-and-sheet layout
- **Compose:** `MapSheetLayout` gains a `head` slot. That's the sign, which stays at the sheet's top while the body scrolls under it.
  - **Phones:** the Segment and Dive site UIs move onto it: the map behind, the sheet over it.
  - **From Expanded:** the pane beside the map that `PathUi` already lays out, with the sign at the pane's head.
- **iOS:** the same `head` is added to its `MapSheetLayout`, which moves from `PathPage.swift` into `Design/`, since three pages now use it.
- **Resting heights:** the sheet opens at Middle, sized so the sign and the first lead card show.
  - Peek is the sign's own height.
  - The map frames the line or circle in what the resting sheet leaves open (the Trail page's existing rule).
- **Alternative rejected:** keeping the segment page scrolling with a sign under the map. Rejected because the user chose the sheet for segments and trails for map-first reading, and dive sites joined it in the last round.

### The bar title follows the headline
- **Compose:** `AppTopBar` takes an optional title-visibility state. A page with a headline passes whether the headline is still laid out on screen, from its list state; the bar shows the title only once it isn't.
  - Place pages pass no title at all.
  - Each title keeps its content description for screen readers through the page's `semantics { heading() }` on the sign's name.
- **iOS:** `.navigationTitle` stays set for accessibility and the back menu. The page hides it with `.toolbarTitleDisplayMode(.inline)` and a principal toolbar item that is empty until the headline scrolls away, tracked with `onScrollGeometryChange`.
- **Scope:** pages with a headline outside this change, such as the club page, adopt the rule in their own changes. This change applies it to the three place pages and writes it into DESIGN.md.

### Dive site photos come from its loaded dives
- **Source:** `DiveSiteState` gains a `photos` getter: the media of the dives already in `dives.items`, newest first, at most eight, plus the count beyond.
  - It opens the existing media gallery screen with those photos.
  - Visibility is already the dives': the AppView only serves dives the viewer may see.
- **Alternative rejected:** a site photo query. It would be new AppView work for a strip that the dives list already feeds.

### What leaves the pages
- **Segment page:**
  - Its separate heading block and figures card go into the sign.
  - The footer's status line goes too, since the status is now on the sign.
- **Dive site page:** the Conditions strip becomes a card.
- **Fixtures:**
  - `SegmentSamples`, `PathSamples` and `DiveSiteSamples` gain a paved road, a paved trail with a long name, and a dive site with photos.
  - Existing samples keep their names, so screenshot files are rewritten, not renamed.

## Risks / Trade-offs

- **[Risk] The sheet hides more of the map on a short phone.** → Middle is sized to the sign plus one card, and Peek leaves the map to the sign alone; the existing Trail page rule frames the line in what's left.
- **[Risk] Cream on brown and white on navy must stay readable at small sizes.** → Their contrast against the panel is above 7:1, and the muted kicker colours are chosen at 4.5:1 or above. The Compose UI tests check the token pairs with a contrast helper.
- **[Risk] Fixed sign colours in dark mode may glare.** → The panels are darker than the night ground's cards, apart from the dive navy, which is mid-dark; the hairline separates them. Check this in the dark screenshot references before committing them.
- **[Trade-off] The sign is loud on every place page.** → That's the chosen identity. The colours stay off every other surface (`ui/card-pages`' "Sign colours keep their meanings"), and DESIGN.md adds them as a named rule, so they don't spread.
- **[Risk] Many references change.** → Re-record Android references and iOS snapshots per page in their own commits, after looking at them.

## Migration Plan

UI only. It ships with the app and needs no data migration. Reverting the commits restores the old pages.

## Open Questions

- **Ski runs and lifts:** they take the trail sign under the surface rule, since snow isn't paved. Whether alpine pages should later get a piste-style sign can wait for a ski-specific change; it doesn't affect these specs.
