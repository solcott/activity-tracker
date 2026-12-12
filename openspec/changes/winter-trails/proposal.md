# Proposal

## Why

The importer reads ski pistes (alpine, nordic, skitour) but drops the other winter trails OpenStreetMap maps: snowmobile trails, sled runs and snowshoe routes. Snowmobile and Snowshoe are tracked sports with no segments, and sledding happens on mapped runs at most ski areas.

## What Changes

- **Snowmobile trails.** `route=snowmobile` relations, and named ways with `snowmobile=designated`, become candidates in a new `snowmobile` segment sport group, along the tracks and unplowed roads they're designated on. Snowmobile activities map to it. Where a corridor runs on a summer trail it is its own snowmobile segment, marked winter only on its own attributes, in the same segment group as the summer segments (open question 1).
- **Snowmobile rides are never ranked.** They are efforts, as lift rides are, with no rank, fastest mark, leaderboard or Mayor (open question 3).
- **Sled runs.** `piste:type=sled` ways and sled piste relations become candidates in a `sled` group, downhill only, like alpine pistes. No activity type maps to it yet: sled runs are segments with no efforts until a sledding type exists, in a later change.
- **Snowshoe routes.** `piste:type=hike` and `snowshoe=designated` ways become candidates for the `hike` group, which snowshoe activities already match, carrying a new `snowshoe` trail attribute so the Trail page says "Snowshoe route" (open question 2).
- **Winter only.** Snowmobile and sled candidates, and snowshoe routes that aren't also summer trails, carry the existing `seasons: [winter]`, and a browse row whose lines are all winter-only says so. No season control: winter-only lines are snowmobile, sled, nordic or snowshoe lines, so they already leave Ride and Run.
- **Browse.** "Ski & snowboard" becomes "Snow", and its kinds gain Sled; Snowmobile becomes a sport of its own in the Sport chip.
- **Grooming and difficulty** come from `piste:grooming` and `piste:difficulty`, which the importer already reads for pistes.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/winter-trails-*.html`; they're working material and aren't committed.

- **Surfaces:** the new sport groups' labels and icons, the Sport and Snow chips and winter-only rows in map browse, the snowshoe line on a Trail page, and the unranked snowmobile segment page, on Compose and iOS.
- **Builds on** map browse (`SegmentBrowseUi.kt`, iOS `SegmentBrowseView`) and the trail page (`PathUi.kt`, iOS `PathPage`). A small round: nothing joins browse but choices in its existing chips.
- **Chosen 2026-12-12:** the recommended option of all six choices in `winter-trails-details.html`, recorded in the map browse surface brief's Winter round.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SegmentBrowseUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `segments/trail-candidates`: snowmobile, sled and snowshoe extraction.
- `segments/segment-records`: the `snowmobile` and `sled` groups, and which activity types map to them.
- `segments/trail-attributes`: the snowshoe flag, and the winter season the importer gives winter-only candidates.
- `segments/segment-leaderboards`: snowmobile efforts are never ranked.
- `segments/segment-page`: no boards row on snowmobile and sled segments, and a snowmobile segment says its rides aren't ranked.
- `segments/trail-ratings`: sled runs are rated by their piste difficulty.
- `segments/segment-browse`: the Snow and Snowmobile sport choices, Sled among the snow kinds, and winter-only rows.
- `segments/path-page`: a snowshoe route says so in its sign.

## Impact

- **Importer:** rules in `TrailTags` and `TrailRules`.
- **Lexicons:** `snowmobile` and `sled` in `feed.defs#segmentSport` and the search queries' sport lists (whose length cap grows to 9), and a `snowshoe` field in `feed.defs#trailAttributes`; implementation uses the `lexicon-change` skill.
- **AppView:** indexing and matching for the new groups, their speed caps, and no ranking for snowmobile efforts.
- **Clients:** group labels and icons, the browse chips, the Winter only row line, the snowshoe kicker and the unranked segment page.
- **Independent** of the site changes.
- **Open questions, settled in the design round (2026-12-12):**
  1. A snowmobile trail on a summer path is its own segment, winter only, in the summer segments' segment group.
  2. Snowshoe routes stay `hike`, with a `snowshoe` flag.
  3. Snowmobile segments have efforts but no leaderboards; sled runs have no efforts until a sledding type exists.
