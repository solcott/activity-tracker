# Proposal

## Why

Surf, Kiteboard, Windsurf and open-water Swim are tracked sports whose sessions happen at a named spot (a break, a beach, a lake), not along a line. Like dive sites, the questions are "what's it like today?" and "who goes there?". None of these sports has a place in the app yet.

## What Changes

- **Import.** `extract-sites` reads named elements tagged `sport=surfing` as `surf` sites, `sport=kitesurfing` / `sport=windsurfing` as `surf` sites with those sports (open question 1), and `leisure=swimming_area`, or `sport=swimming` on natural water, as `swim` sites. Pools and anything indoor are left to `indoor-venues`. OSM coverage is thin, so athlete-created spots matter more here than for other kinds.
- **Visits by time inside.** A Surf, Kiteboard, Windsurf or SUP activity visits the spot whose radius holds most of its track. An open-water Swim visits the swim spot holding its start. Radii are larger than for dive sites, because a kite session covers a whole bay.
- **Conditions.** Spot pages use the conditions card with kind-specific choices: surf size and shape, wind strength, water temperature, and swim hazards (current, algae, closure).
- **Privacy** as for dive sites: a visit at the narrowest of the activity's and its Map category's visibility.
- **Not in this change:** surf, wind or tide forecasts from outside services.

## Capabilities

### New Capabilities
- `sites/water-spots`: surf/kite/windsurf and swim spots, their import, visit rule, radius bounds and conditions choices.

### Modified Capabilities
- `dive-sites/site-import`: extraction gains the water-spot rules.
- `dive-sites/site-conditions`: per-kind condition choices.

## Impact

- **Importer:** water-spot rules in `OsmData`.
- **AppView:** the time-inside visit rule.
- **Clients:** surf and swim sign looks, and conditions choices, on Compose and SwiftUI.
- **Depends on** `generic-sites`.
- **Open questions:**
  1. Should kite/windsurf spots be their own kind, or `surf` with a sports list?
  2. Should a beach that's both a surf break and a swim area be two sites or one?
