# Proposal

## Why

Surf, Kiteboard, Windsurf and open-water Swim are tracked sports whose sessions happen at a named spot (a break, a beach, a lake), not along a line. Like dive sites, the questions are "what's it like today?" and "who goes there?". None of these sports has a place in the app yet.

## What Changes

- **Import.** `extract-sites` reads named elements whose `sport` includes `surfing`, `kitesurfing` or `windsurfing` as `surf` spots with those sports, and named `leisure=swimming_area` or `bathing_place`, or `sport=swimming` on natural water, as `swim` spots. Pools and anything indoor are left to `indoor-venues`. OSM coverage is thin, so athletes add spots from their own sessions, as they add dive sites.
- **Visits.** A Surf, Kiteboard, Windsurf or SUP activity visits the surf spot whose radius held most of its track (crags' dwell rule). An open-water Swim visits the swim spot holding its start. Surf radii go up to 3 km, because a kite session covers a whole bay.
- **Conditions.** People who were in the water in the last 24 hours report size, surface, wind, water temperature and hazards (current, algae, jellyfish, closure posted) on crags' `feed.siteReport`. The spot page sums them in a Conditions strip, under any official advisory from an agency dataset.
- **Privacy** as for every site: a visit at the narrowest of the activity's and its Map category's tiers. A report is public and shows its author was there that day, which the sheet says.
- **Not in this change:** surf, wind or tide forecasts from outside services, device water temperatures, a spot pick on the activity, and a spot browse layer.

## Design round

Done (2026-12-12). The sketch is `.impeccable/mocks/decision/water-spots-details.html`; it's working material and isn't committed. Every pick was the recommended A:

1. **A sea-glass board with a glyph tile.** One teal board (`#0B5563`) for surf and swim, its tile a wave, kite or swimmer over the break or water ("Reef", "Lake"). Figures: Visits, This year, and Surfers, Riders or Swimmers.
2. **Two kinds.** `surf` with a sports list (surf, kite, windsurf, SUP) and `swim`. The kicker reads "Surf · Kite · Spot" or "Swim spot".
3. **A Conditions strip of cells.** One cell per group (Size, Surface, Wind, Water; a swim spot's Water, Surface, Hazards), each its lead answer over its count, with every hazard as a chip.
4. **Every group on one report sheet.** Chips per group, a water stepper, a note and photos.
5. **The advisory band heads Conditions,** as a crag's closure does.
6. **The sea-glass swatch in rows,** and a Spot card on the activity trailing the time inside.
7. **Add spot on the activity page,** the dive's prompt card worded for water.

The direction is recorded in the site page's surface brief (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`, "Water round"). The tasks open with it and close with the Impeccable finish review against it.

## Capabilities

### New Capabilities
- `sites/water-spots`: surf and swim spots, their water details, visit rules, reports, Conditions strip, advisories, sign, page, rows, Spot card and Add spot.

### Modified Capabilities
- `sites/site-import`: extraction gains the water-spot rules.
- `sites/site-kinds`: `surf` and `swim` become known kinds with the sea-glass look and their creation bounds.
- `sites/site-conditions`: a spot's Conditions card shows people's reports.
- `sites/site-creation`: sites are created from board sessions and open-water swims too, with a median centre for board sessions.
- `sites/crags`: a `feed.siteReport` may name a surf or swim spot.

## Impact

- **Importer:** water-spot rules in `OsmData`.
- **AppView:** the two kinds, DWELL for surf spots with the time inside, the spot report groups and summary, the `advisory` status, and a migration (`site_reports.water_temp`, `site_visits.inside_s`).
- **Lexicons:** `surf` and `swim` kinds, `feed.site#water`, new `siteCondition` values, `feed.siteReport#waterTemp`, `#spotConditions`, `advisory`, and `siteVisitView.inside`. Implementation uses the `lexicon-change` skill.
- **Clients:** the sea-glass sign and rows, the Conditions strip and report sheet, the Spot card and Add spot, on Compose and SwiftUI.
- **Depends on** `climbing-crags`, which brings the dwell rule, `feed.siteReport`, the shared Conditions card and report sheet, and site closures. The two edit the same files, so this starts once it's archived.
- **Settled in the design round (2026-12-12):**
  1. Kite and windsurf spots are `surf` spots with a sports list, not their own kind.
  2. A beach that's both a surf break and a swim area is two sites, one of each kind.
