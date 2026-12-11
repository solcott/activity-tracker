# Proposal

## Why

The importer reads ski pistes (alpine, nordic, skitour) but drops the other winter trails OpenStreetMap maps: snowmobile trails, sled runs and snowshoe routes. Snowmobile and Snowshoe are tracked sports with no segments, and sledding happens on mapped runs at most ski areas.

## What Changes

- **Snowmobile trails.** Ways and `route=snowmobile` relations, and ways with `snowmobile=designated`, become candidates in a new `snowmobile` segment sport group. Snowmobile trails often share forest roads that are summer trails; a winter-only flag keeps them from showing as closed or duplicate summer paths (open question 1).
- **Sled runs.** `piste:type=sled` ways become candidates in a `sled` group, downhill only, like alpine pistes.
- **Snowshoe routes.** `piste:type=hike` (and `snowshoe=designated`) ways become candidates for the `hike` group, with a snowshoe flag so the path page says so. Snowshoe activities already count as hike-group activities (open question 2).
- **Season.** These candidates carry a winter season, so map browse and path filters can hide them in summer and show them in winter.
- **Grooming and difficulty** come from `piste:grooming` and `piste:difficulty`, which the importer already reads for pistes.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/winter-trails-*.html`; they're working material and aren't committed.

- **Surfaces:** the new sport groups' labels and icons, the season filter in map browse and on path lists, and the snowshoe line on a path page, on Compose and iOS.
- **Builds on** map browse (`SegmentBrowseUi.kt`, iOS `SegmentBrowseView`) and the trail page (`PathUi.kt`, iOS `PathPage`). A small round: the filter joins map browse's existing filters rather than adding a new control.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SegmentBrowseUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `segments/trail-candidates`: snowmobile, sled and snowshoe extraction.
- `segments/segment-groups`: the `snowmobile` and `sled` groups, and which sports map to them.
- `segments/path-filters`: a winter-season filter.
- `segments/trail-attributes`: the winter-season and snowshoe flags.

## Impact

- **Importer:** rules in `TrailTags` and `TrailRules`.
- **Lexicons:** new `SegmentSportGroup` values and attribute flags.
- **AppView:** group matching for the new groups.
- **Clients:** group labels and icons, plus the season filter.
- **Independent** of the site changes.
- **Open questions:**
  1. When a snowmobile trail runs on a summer path, should it be its own segment or a winter attribute on the shared path?
  2. Do snowshoe routes need their own group, or is a `hike` flag enough?
  3. Should snowmobile leaderboards exist at all, or should snowmobile trails be paths only?
