# Design

## Context

- The direction was chosen from four sketches on 2026-12-23: **the sheet**. The sketches are `.impeccable/mocks/decision/explore-options.html` (working material, not committed).
- `MapSheetLayout` (`:app-common-ui`, iOS `Design/MapSheetLayout.swift`) already lays the Trail, dive site and Record pages out as a sheet over a map.
- `feed.searchSites` and `feed.searchSiteNames` take `kinds`; the client only ever asked for `dive`.

## Goals / Non-Goals

**Goals:** one place search over one full map; people search apart from it; the same rules in Kotlin for both UIs.

**Non-Goals:** no new server read, no cross-kind ranking on the AppView, no new filters beyond the kinds, no change to the place pages themselves.

## Decisions

**1. A new feature, `explore`.** `ExploreScreen` in `feature/explore/api` depends on `:feature-segment-api` (`BrowseRow`, `BrowseFilter`, `SegmentBrowseTexts`) and `:feature-site-api` (`SiteBrowseTexts`), which keep saying what a row of theirs reads. A place is `ExplorePlace`: `Trail(BrowseRow)` or `Site(SiteView)`. `ExploreTexts` asks the right one and holds the screen's own words. *Alternative:* embed both old screens and merge their lists in the UI: two presenters would each own a map.

**2. One read per kind asked for.** `ExploreKind` names the site kinds it covers (none for Trails & roads). All reads trails and sites side by side; a kind reads only its own. If either read fails the area has failed: the last places stay, with why and Retry, so a list never passes for complete when half is missing.

**3. Name results merge as they page.** Each page reads the next page of both searches (a cursor for each, joined) and merges them by the AppView's own order: how well the name matches (whole name, start, a word's start, anywhere), then nearest, keeping each search's order. *Alternative:* a combined AppView query: worth it only if paging both proves slow.

**4. The map's open part is what's browsed.** The sheet or panel covers part of the map. `MapInsets` says how much, and the shared `SegmentsMap` frames, centres and reports its area in what's left. A full sheet counts as a half one, so pulling the list up to read it doesn't change it.

**5. A chosen place is kept.** The presenter holds the chosen place itself, not only its URI, so its card and mark stay when the map moves away or the area reloads.

**6. Site marks.** A site draws its outline, grey until it is chosen so that violet only ever means chosen, and, at its centre, its kind's sign at 26dp (`BrowseMark`, the swatch its row leads with). Marks that would collide drop out, the chosen one never. Trails keep only their line.

**6a. A phone on its side has no sheet.** A sheet there leaves the map a strip. `sideListFits` (`:app-common-api`, asked by both platforms) puts the list and the card at the side instead. *Alternative:* a lower middle rest: it leaves too little of both.

**7. Name scope off iOS is a chip.** While a name is searched, a filter chip beside the kinds reads "This area" and switches it; iOS keeps the segmented control inside the sheet.

**8. Links.** `/explore` opens the tab. `/search` keeps meaning Find athletes and opens it on the tab shown, since shared links already use it.

## Risks / Trade-offs

- **[Two requests per area under All]** → both are capped and already debounced by the map stopping.
- **[A venue-dense town under All]** → nearest first and collision-dropped marks keep it readable; the kind chips narrow it.
- **[Merged pages can hold a better match later]** → only across the two searches, and only past the first page.
