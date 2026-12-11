# Proposal

## Why

Surf, Kiteboard, Windsurf and open-water Swim are tracked sports whose sessions happen at a named spot (a break, a beach, a lake), not along a line. Like dive sites, the questions are "what's it like today?" and "who goes there?". None of these sports has a place in the app yet.

## What Changes

- **Import.** `extract-sites` reads named elements tagged `sport=surfing` as `surf` sites, `sport=kitesurfing` / `sport=windsurfing` as `surf` sites with those sports (open question 1), and `leisure=swimming_area`, or `sport=swimming` on natural water, as `swim` sites. Pools and anything indoor are left to `indoor-venues`. OSM coverage is thin, so athlete-created spots matter more here than for other kinds.
- **Visits by time inside.** A Surf, Kiteboard, Windsurf or SUP activity visits the spot whose radius holds most of its track. An open-water Swim visits the swim spot holding its start. Radii are larger than for dive sites, because a kite session covers a whole bay.
- **Conditions.** Spot pages use the conditions card with kind-specific choices: surf size and shape, wind strength, water temperature, and swim hazards (current, algae, closure).
- **Privacy** as for dive sites: a visit at the narrowest of the activity's and its Map category's visibility.
- **Not in this change:** surf, wind or tide forecasts from outside services.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/water-spots-*.html`; they're working material and aren't committed.

- **Surfaces:** the surf and swim spot pages: their signs, and the conditions card's and conditions form's kind-specific choices (surf size and shape, wind, water temperature, swim hazards), on Compose and iOS.
- **Builds on** `SiteScreen` (`feature/site/ui/.../SiteUi.kt`, iOS `SitePage`) and its Conditions strip. The sign is one of the place-sign family the trailhead place pages started (park brown for a trail, navy with the diver-down flag for a dive site): the first site-kind round to run settles how a kind's sign differs, and later site-kind changes extend it rather than start again.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SiteUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `sites/water-spots`: surf/kite/windsurf and swim spots, their import, visit rule, radius bounds and conditions choices.

### Modified Capabilities
- `sites/site-import`: extraction gains the water-spot rules.
- `sites/site-conditions`: per-kind condition choices.

## Impact

- **Importer:** water-spot rules in `OsmData`.
- **AppView:** the time-inside visit rule.
- **Clients:** surf and swim sign looks, and conditions choices, on Compose and SwiftUI.
- **Depends on** `generic-sites`.
- **Open questions:**
  1. Should kite/windsurf spots be their own kind, or `surf` with a sports list?
  2. Should a beach that's both a surf break and a swim area be two sites or one?
