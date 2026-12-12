# Proposal

## Why

Climb, Bouldering and Mountaineering are tracked sports, but a climbing activity has nowhere to belong: no crag page, no regulars, no conditions. Crags have the same shape as dive sites (a named place people go, where conditions such as wet rock and seasonal closures matter), and OpenStreetMap's `climbing=*` scheme maps many of them.

## What Changes

- **Import.** `extract-sites` reads named elements tagged `climbing=area`, `climbing=crag` or `climbing=boulder` (or `sport=climbing` on a cliff or rock) as `crag` sites. A polygon is placed at its centroid with a radius from its extent; a node gets a default radius. The details keep what OSM says: route count (`climbing:routes`), grade range (`climbing:grade:*:min/max` as strings), styles (sport, trad, top-rope, boulder) and rock. An area that contains crags is kept as the crags' parent, not as a site of its own (open question 1).
- **Other sources.** OpenBeta was evaluated and is left out (see below). Mountain Project and theCrag are out: their data isn't openly licensed. Agency climbing-management layers can come through the existing dataset mapping files.
- **Visits.** A Climb, Bouldering or Mountaineering activity visits the crag whose radius holds most of its track, or its start when the track is short. When a track can't tell (no GPS, or two crags in range), the athlete can pick the crag on the activity. That pick is a detail at the activity's Map category tier, never in the public record.
- **Conditions and closures.** Crag pages show the site conditions card, and official seasonal closures (raptor nesting) when an agency dataset gives them, like `segments/official-trail-status`.
- **Not in this change:** individual routes and ticks (`climbing-route-ticks`) and climbing gyms (`indoor-venues`).

## Design round

Done (2026-12-12). The sketch is `.impeccable/mocks/decision/climbing-crags-details.html`; it's working material and isn't committed. Every pick was the recommended A:

1. **A sandstone board with a grade tile.** A rust board (`#7A3B1E`) with cross-bedding lines. Its tile shows a carabiner (or the boulder glyph) over the grade range. The figures are Routes, Visits and Climbers.
2. **Styles in the kicker, area under the name.** "Sport · Trad · Crag" or "Bouldering", with "Red River Gorge" as a muted line.
3. **The trail's Conditions card, with crag tags.** Climbers' reports (Dry, Damp, Wet, Seeping) lead the sheet.
4. **The official band leads Conditions.** An agency's or steward's closure is a band at the card's head, as on a trail.
5. **One site per boulder field.** Rows show the sandstone swatch and the grade range trailing.
6. **A Crag strip in Edit activity's About card.** It lists the crags on the track first, then None, then search.

The direction is recorded in the site page's surface brief (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`, "Crag round"). The tasks open with it and close with the Impeccable finish review against it.

## Capabilities

### New Capabilities
- `sites/crags`: crag sites and their climbing details, the dwell visit rule and the athlete's pick, the Crag strip, the sign, page, rows and activity card, climbers' condition reports, and agency and steward closures.

### Modified Capabilities
- `sites/site-import`: extraction gains the crag, boulder-field and area rules, and climbing data comes only from open sources.
- `sites/site-kinds`: `crag` becomes a known kind with its own page look.
- `sites/site-visits`: a crag visit may come from the athlete's pick.
- `sites/site-conditions`: a dive site's card stays as it is; a crag's shows climbers' reports instead.
- `segments/trail-updates`: a steward's update may name crags.

## Impact

- **Importer:** climbing rules in `OsmData`, boulder fields and area names; no OpenBeta reader.
- **AppView:** the dwell visit rule, the athlete's crag pick in detail visibility, crag reports, and dataset and steward closures (a migration).
- **Clients:** the crag sign look and rows, the shared Conditions card, the activity's Crag card, the Crag strip, and fixtures, on Compose and SwiftUI.
- **Depends on** `generic-sites`. `climbing-route-ticks` depends on this.
- **Lexicons:** `feed.site#climbing`, `crag` on `feed.activity` and `feed.activityDetails`, a new `feed.siteReport`, two queries, and crag subjects on `club.trailUpdate`. Implementation uses the `lexicon-change` skill.
- **Settled in the design round (2026-12-12):**
  1. Areas aren't sites: a crag keeps its area's name as text, and a boulder-only area is one boulder-field site.
  2. OpenBeta is left out. Its content is CC0, but its bulk files are "temporarily unavailable", its API publishes no terms, and its 2020 US route set came from Mountain Project.
  3. A boulder field collapses into one site with a problem count.
