# Proposal

## Why

PRODUCT.md names choosing where to go (a trail, a ski run, a dive site), how hard it is and what shape it's in now as a core job. DESIGN.md's North Star is "The Trailhead Board". Yet the 2026-12-08 UI critique found that the place pages read like the Settings page: cards of rows with one number.

**Segment page:**
- It opens with a single distance in its own card.
- "Leaderboard" sits in a card that doesn't look tappable.
- The title appears twice, in the bar and in the headline.

**Path (trail) page:** a sheet over the map, laid out differently again.

**Dive site page:**
- It follows Place page's figures and leader cards.
- It also repeats its title.

Difficulty, today's conditions and who rides a place sit below the fold or behind taps. Outside the maps, a screenshot of these pages could belong to any Material app.

The user chose a **bolder "trailhead board" identity** for these pages over refining the current look.

## What Changes

**The direction**, chosen in an Impeccable decision round (mockups in `.impeccable/mocks/decision/`, the final one `routed-final.html`): every place page is its map with a sheet over it, and the sheet's head is the place's sign.

**The sign** is a solid panel, edge to edge: a kicker line, the place's mark, its name, its status badge and its figures. It takes one of three looks by the kind of place:
- **Trail sign** (dirt, mixed or unknown surface): park brown with cream lettering, a routed inset border, and the rating shape on a cream tile.
- **Paved sign** (paved, or a road of unknown surface): asphalt with white edge lines and a dashed yellow centre line, laid out as its own row between the name and the figures so a long name never covers it.
- **Dive sign:** navy, led by a large red-and-white diver-down flag.

**Each page answers its first question right under the sign:**
- **Segment:** "How do I stack up?" The boards row and the viewer's efforts come first, then conditions.
- **Trail:** "Should I go today?" The Conditions card comes first, as it does now.
- **Dive site:** "Should I go today?" A Conditions card (no longer a strip), then photos from the dives the viewer may see, then the leader cards. It moves from a scrolling page to the map and sheet.

**Titles move into the bar only once the page's own name is off screen.** Place pages keep the name on the sign, so their bars stay untitled. The rule joins `ui/card-pages` and DESIGN.md for every page with a headline.

**Built on Compose and SwiftUI:**
- Compose: `SegmentScreen`, `PathScreen` and `DiveSiteScreen`, over the shared `MapSheetLayout`.
- iOS: `SegmentPage`, `PathPage` and `DiveSitePage`.
- Wide windows put the sheet's parts in a pane beside the map.

**Docs:** DESIGN.md's North Star, Colors (the sign palettes and their rule), Place page and Trail Rating Line sections are updated, and the surface brief is persisted.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/card-pages`: the place sign, its three looks and their colours, and the title rule.
- `segments/segment-page`: the sheet, its order, and the heading and figures on the sign.
- `segments/path-page`: the sign heading the sheet, and its figures.
- `dive-sites/site-records`: the dive site page as a sheet over its map, the dive sign, the strips, and photos from its dives.
- `dive-sites/site-conditions`: conditions as a card under the sign.

## Impact

- **Compose:** `feature/segment` and `feature/divesite` UIs and `:app-common-ui` place parts.
- **iOS:** the matching pages, plus `iosApp/iosApp/Design` additions for the sign header.
- **Also:** fixtures, screenshot references, snapshots, DESIGN.md and `.impeccable/surfaces`.

No lexicon, AppView or presenter data changes: the surface, rating, conditions and dives the pages need are already in their states.

Planned after the "patterns first" changes (`adopt-save-bar`, `unify-action-row` and `align-actions-and-badges`), so it builds on their rules. Its direction informs `trailhead-activity-page`.
