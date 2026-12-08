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

**A decision round** with mockups, using the Impeccable surface flow, for one place-page skeleton shared by the segment, the trail (path) and the dive site.
- **Order:** map-led, then a trailhead-sign figures header (difficulty on its Trail Rating Line, the length or depth figures, status), then today's conditions, then the leader cards, then the rest as strips.
- **The brief** sets the open questions: what the sign looks like, how much it may borrow from real trailhead signage without breaking the Sign Colours rule, and how a lift or a dive site adapts it.

**The chosen direction is built on Compose and SwiftUI:**
- `SegmentScreen`, `PathScreen` and `DiveSiteScreen`.
- iOS `SegmentPage`, `PathPage` and `DiveSitePage`.
- Wide windows follow Map browse's split.

**Titles collapse into the bar:** the bar carries no title until the headline scrolls away, then takes it. No page shows its name twice. This rule goes into DESIGN.md for every page with a headline.

**Docs:** DESIGN.md's Place page, Trail Rating Line and North Star sections are updated to the result, and the surface brief is persisted.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `segments/segment-page`: the page's order and header.
- `segments/path-page`: the trail page's layout.
- `dive-sites/site-visits` and `dive-sites/site-conditions` (or the dive site page's owning spec, confirmed in planning): the dive site page's layout.
- `ui/card-pages`: the collapsing title.

## Impact

- **Compose:** `feature/segment` and `feature/divesite` UIs and `:app-common-ui` place parts.
- **iOS:** the matching pages, plus `iosApp/iosApp/Design` additions for the sign header.
- **Also:** fixtures, screenshot references, snapshots, DESIGN.md and `.impeccable/surfaces`.

Data and behaviour are unchanged.

Planned after the "patterns first" changes (`adopt-save-bar`, `unify-action-row` and `align-actions-and-badges`), so it builds on their rules. Its direction informs `trailhead-activity-page`.
