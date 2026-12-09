# Proposal

## Why

The activity page is where an athlete looks back on an effort. It was redesigned on 2026-10-19 and given its mosaic on 2026-11-29, yet the 2026-12-08 UI critique found it still reads as a card stack.
- **Repeated title:** the title shows in the bar and again as the headline.
- **Header:** the author link is violet.
- **Likes:** the social card sits above the figures.
- **All data:** the page uses filter chips, which scroll off the edge, as jumps between its sections, so the chips act as navigation rather than filters.

The user chose a bolder "trailhead board" identity for the pages people look at, and this page is the athlete's own effort, so it should carry that identity too.

## What Changes

**A decision round** with mockups for the activity page's opening, informed by the direction `trailhead-place-pages` locks:
- how the mosaic, the hero figures, the sport and the effort's story (PRs, segments, the group) lead;
- where the social row sits.

Planning keeps what works: the mosaic and metric cards' strips.

**The chosen direction is built on Compose and SwiftUI:**
- `ActivityDetailScreen` (iOS `ActivityPage`, `ActivityPageCards`) with the collapsing title from `trailhead-place-pages`.
- `ActivityDataScreen` (iOS `ActivityDataView`): its section jumps become a pattern DESIGN.md defines, such as a jump menu or the view row, never filter chips.

**Docs:** DESIGN.md's activity page sections and the activity page's surface brief are updated to the result.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `feed/activity-page-layout`: the page's opening (the logbook panel), the bar's title, and how the page and All data jump between sections.

## Impact

- **Compose:** `feature/detail` UIs and `:app-common-ui` activity parts.
- **iOS:** the matching views.
- **Also:** fixtures, screenshot references, snapshots, DESIGN.md and `.impeccable/surfaces/itytracker-app-detail-activitydetailui-kt-c2523e45.md`.

Data and behaviour are unchanged. Planned after `trailhead-place-pages`.
