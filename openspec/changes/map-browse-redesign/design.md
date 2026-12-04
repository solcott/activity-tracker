# Design

## Context

- **Map browse today:**
  - **Segment and dive site browse** (`SegmentBrowseUi`, `DiveSiteBrowseUi`, both laid out by `MapBrowseLayout` and `MapBrowseLists` in `:app-common-ui`; iOS `SegmentBrowseView`, `DiveSiteBrowseView` over `MapBrowse.swift` and `SegmentsMapView`).
    - On a phone: the search field, two rows of filter chips (sport, then surface or snow), the map at 1.2 shares of the rest, then full-width rows split by dividers.
    - Wide: a 380dp column (search, chips, rows) beside the map.
    - The map carries a rating legend over its top-start corner.
    - A selected row is marked, and its second tap opens it; nothing says so.
  - **The enlarged maps** (`SegmentMapUi`, `RouteMapUi`; iOS `SegmentMapView`, `ActivityRouteMapView`): the line fills the page under a bar. The segment's data credit floats over the map's top-start corner, and the line is framed below it. They show no figures.
  - **Starred segments** (`StarredSegmentsUi`, `StarredSegmentsView`): a `ListScreen` of plain rows (name over a summary) with a filled star, no rating swatch.
- **Done pages these open, and their vocabulary:**
  - The Trail page (`PathUi`, `PathPage`): a map, a sheet on phones and a pane beside the map when wide, rows with the rating swatch, and menu chips that say their value (`segments/path-filters`).
  - The segment page: `SegmentPageTexts.figures`.
  - The feed card: three figures.
  - Gear: the 400dp pane and rows with a trailing stat.
- **Direction:**
  - Locked 2026-12-03: the selected trail leads. It was chosen over trail cards on the map and the Trail page's sheet.
  - The contract is in `.impeccable/surfaces/itytracker-app-segment-segmentbrowseui-kt-716b9a6c.md`.
  - The sketches are `.impeccable/mocks/decision/leads.html` and `leads-wide.html` (working material, not committed).

## Goals / Non-Goals

**Goals:**
- One map page pattern for both browse screens: the map over the list on a phone and beside it when wide, a heading with the count and the filters as menu chips on its line, and a selection that pins a card with its figures and one Open action.
- One place row for every list of places: browse rows, site rows and starred segments.
- The enlarged maps show what the line is (three figures) and its credit in a card under the map, not over it.
- Every rule both UIs follow chosen once in Kotlin.

**Non-Goals:**
- **Browse behaviour:**
  - the location start, scope, hover, the out-of-view move and paging keep their behaviour;
  - tap to select, then tap again (or click) to open, stays: the card's Open is a second way to open, not a replacement.
- **New filters:** no difficulty, direction or length filters in browse (they stay on the Trail page).
- **The Trail page and the segment page:** they're done and unchanged. Places (group 7) aligns the dive site page with the trail page.
- **New server reads:**
  - the card's figures come from the rows already loaded;
  - the enlarged segment map's figures come from the segment view it already reads;
  - the route map's come from the activity it already reads.

## Decisions

**1. The phone's split and the heading.**
- **Layout:** `MapBrowseLayout` keeps the header (the Search tab's mode control and the search field, with the scope control while a name is searched) on top. Under it:
  - the map, edge to edge, at about 40% of the window's height (`MAP_FRACTION`, replacing the 1.2 weight), with Recenter on its trailing edge;
  - then a heading line, then the pinned card when there is one, then the rows.
- **The heading:** "In this area · 12" while browsing an area, or "Results" while a name is searched (`MapBrowseTexts.heading`). A capped area keeps its notice under the heading. The count is the rows shown after the filters.
- **Chips:** the filters sit on the heading's line, trailing, and wrap under the heading when they don't fit (large text, a narrow window).
- **Legend:** the rating legend leaves the map. Each row's swatch and the pinned card's swatch carry the level, and Recenter is the map's only control.
- *Alternative:* keep the legend over the map. Rejected: it covered the lines nearest the corner and repeated what the swatches say.

- **Selection on the map:** a selected or hovered line keeps its rating colour on its casing over a wide violet halo (`selectionHalo` on `SegmentsMap` and `SegmentsMapView`), replacing the amber line, so the row's swatch and the line agree without a legend. The Trail page keeps its amber highlight.
- **Recenter:** `MapBrowseEvent.Recenter`, offered while the location may be read (`MapBrowseState.offersRecenter`), moves the map to the locator's answer once per tap (`MapBrowse.recenter`). The zoom buttons stay for anyone who can't pinch.

**2. Filters as menu chips.**
- **Segment browse:** two `AppMenuChip`s (iOS `AppMenuChip`), the Trail page's kind.
  - **Sport:** All, Ride, Run, Hike, Ski & snowboard, Paddle.
  - **The second chip:** Surface (Any surface, Paved, Mixed, Unpaved) under All, Ride, Run and Hike; Snow (All snow, Resort, Backcountry, Nordic) under Ski & snowboard; none under Paddle.
- **Labels:** each chip reads its filter's name while it's at its first choice ("Sport", "Surface", "Snow") and the choice otherwise ("Ride", "Paved"), and is read aloud as "Sport: Ride".
- **Fill:** a chip is filled while it narrows the list, as `secondRowNarrows` already says on iOS.
- **The rule:** `SegmentBrowseState.sportChipLabel`, `secondChipLabel` and `secondChipNarrows` (`:feature-segment-api`), next to the existing `sportChips` and `secondChips`, which give the menus' items.
- **Dive site browse** has no filters, so its heading stands alone.
- *Alternative:* keep the two scrolling chip rows. Rejected: two rows cost 112dp above the map on a phone, and the second row's meaning changed with the first.

**3. The pinned card.**
- **The rule:** `BrowseSelection` (`:app-common-api`, `app.browse`), one per screen's state (`SegmentBrowseState.selection`, `DiveSiteBrowseState.selection`, null without a selection or when the selected row isn't loaded). It holds:
  - `mark` (a `TrailRating?` for a trail, road or segment group; a site mark for a dive site);
  - `name`, and `line` (an `AppText`);
  - `figures` (at most three value-and-label pairs);
  - `openLabel`.
- **What it says:**
  - **A trail or road:** the line reads "Trail · Ride" or "Road · Ride, Run", with the one-way wording rows use. Its figures are Length, Segments (the count of its groups' segments the list knows) and Away.
  - **A segment group on no path:** its sport groups and direction. Its figures are Length, Segments and Away.
  - **A dive site:** "Within 150 m of its centre". Its figures are Away.
  - **A name result** has no distance, so Away is left out.
  - **Open:** "Open trail", "Open road", "Open segment" or "Open dive site".
- **The texts** are `SegmentBrowseTexts.selection(row, metersAway, units)` and `DiveSiteBrowseTexts.selection(site, metersAway, units)`, from the same pieces `details` joins today.
- **Drawing:**
  - an `AppCard` with the swatch (or the site's violet ring) and the name in `titleMedium`, and a close icon button trailing ("Clear selection") that sends `MapBrowseEvent.Select(null)`;
  - the muted line, then the figures as `AppStat`s in thirds, then one filled `AppButton` full width sending the screen's `Open`;
  - on iOS a `Section` holding the same, with `StatBlock`s and `AppButton`.
- **Placement:** the card sits between the heading and the rows, outside the scrolling list, so it stays while the rows scroll. The selected row stays in the list, marked, so positions and the scroll to a selection don't change.
- **Motion:** it enters and leaves with `StripMotion` (iOS `stripMotion`).
- *Alternative:* remove the selected row from the list while it's pinned, as the sketch drew it. Rejected: the list would jump on every selection and the map-to-list scroll would land on a neighbour.

**4. The place row.**
- **The component:** `PlaceRow` in `:app-common-ui` and `PlaceRow` in `iosApp/iosApp/Design`. It has:
  - a leading mark: the rating swatch (`RatingSwatch`) or a site ring, or none;
  - the name in `bodyLarge`, and the muted line under it, up to two lines;
  - an optional trailing value over unit through `AppStat`'s small form;
  - an optional trailing control (a star).
- **Highlight:** rows fill a card (Card rows), selected in Dusk Slate Container and hovered in Surface Container High, as `SelectableRow` does today. `SelectableRow`'s selection, hover and open handling wrap it.
- **Browse rows:** the line is the details without the distance ("Trail · 1.00 km · Ride · 1 segment"), with the distance trailing as "0.12 / km away" (`SegmentBrowseTexts.awayParts`, value and unit apart). A name result has nothing trailing.
- **Site rows:** "Within 150 m of its centre", the distance trailing.
- **Starred rows:** the segment's swatch, its current name, "Ride, Run · Active" (`StarredSegmentsTexts.line`), its length trailing, then the filled star. A gone segment keeps its wording with no mark and no length.
- *Alternative:* Gear's `GearItemRow`. Rejected: places lead with a line mark, not a thumbnail, and trail by distance, not a total.

**5. Wide windows.**
- **The pane:** from Expanded the header, heading, chips, pinned card and rows sit in a 400dp pane (400pt on iOS, from a regular width of 840) beside the map, the shared pane measure (`LIST_PANE_WIDTH` 380 → 400).
- **Medium:** a phone on its side, or a mid-width window, keeps the pane at Medium too, as today.
- **Web:** has no map, so the pane's content is one readable column. Clicking a row opens it, as today, so the card never shows there.

**6. The enlarged maps show what the line is.**
- **The page:** bar with back and the name (the segment's current name; the activity's title or type), the map edge to edge with Recenter, then a card under the map, not over it.
- **The card:** three figures in thirds, then (segment) the data credit lines, tappable as today.
- **Segment map:**
  - `SegmentMapContent.figures` comes from `SegmentPageTexts.figures(segment, null, units)`, its first three: Length, Climb with descent under it, and Grade.
  - The credit moves from the map's corner into the card, so framing no longer has to keep the line below it.
  - An athlete's segment has no credit, only figures.
- **Route map:** `RouteMapContent.figures` is the activity's three headline figures as the feed card chooses them (`ActivityCardContent.stats`). An activity whose figures the viewer may not see shows none, and the card shows nothing then.
- **Lists to Swift:** typed getters returning copies (`SegmentMapState.figures`, `RouteMapState.figures`).
- **Sizes:** the map takes the page above the card. On a window under 500dp tall the card is one line of figures.
- *Alternative:* keep the credit over the map. Rejected: the card under the map holds it without covering the line, and the overlay offset is the only map code that has to know about it.

**7. Starred segments.**
- **The page:** a `ListScreen` of one card of `PlaceRow`s, newest star first.
- **Kept:** the sign-in-again notice, the empty wording, paging and the unstar in flight.
- **Wide:** one readable column, as a list page.

## Risks / Trade-offs

- **[A smaller map on the phone than either sheet direction]** → The map stays edge to edge, the out-of-view move still frames a selected line, and the pinned card brings the figures that used to need opening the page.
- **[Two ways to open a selected row (second tap and Open)]** → Intended: the second tap stays for those who know it, and the card makes the step visible to those who don't.
- **[Removing the map legend]** → Ratings stay readable through the swatches on every row and on the card. Places (group 7) can bring a legend back on the dive site and trail pages if it's missed.
- **[`SegmentMapContent` and `RouteMapContent` gain fields]** → They're read from views the presenters already load. `ContentLoadingConformanceTest` and the samples cover them.
- **[Screenshots and snapshots]** → Every Segment browse, Dive site browse, Segment map, Route map and Starred segments reference changes, plus the new `PlaceRow` component preview and the iOS design gallery. They're regenerated in the change's last tasks and checked by eye. The known failing club references are untouched.
