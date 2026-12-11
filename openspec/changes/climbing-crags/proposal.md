# Proposal

## Why

Climb, Bouldering and Mountaineering are tracked sports, but a climbing activity has nowhere to belong: no crag page, no regulars, no conditions. Crags have the same shape as dive sites (a named place people go, where conditions such as wet rock and seasonal closures matter), and OpenStreetMap's `climbing=*` scheme maps many of them.

## What Changes

- **Import.** `extract-sites` reads named elements tagged `climbing=area`, `climbing=crag` or `climbing=boulder` (or `sport=climbing` on a cliff or rock) as `crag` sites. A polygon is placed at its centroid with a radius from its extent; a node gets a default radius. The details keep what OSM says: route count (`climbing:routes`), grade range (`climbing:grade:*:min/max` as strings), styles (sport, trad, top-rope, boulder) and rock. An area that contains crags is kept as the crags' parent, not as a site of its own (open question 1).
- **Other sources.** OpenBeta is evaluated for US coverage, and used only if its current licence allows it (open question 2). Mountain Project and theCrag are out: their data isn't openly licensed. Agency climbing-management layers can come through the existing dataset mapping files.
- **Visits.** A Climb, Bouldering or Mountaineering activity visits the crag whose radius holds most of its track, or its start when the track is short. When a track can't tell (no GPS, or two crags in range), the athlete can pick the crag on the activity. That pick is a detail at the activity's Map category tier, never in the public record.
- **Conditions and closures.** Crag pages show the site conditions card, and official seasonal closures (raptor nesting) when an agency dataset gives them, like `segments/official-trail-status`.
- **Not in this change:** individual routes and ticks (`climbing-route-ticks`) and climbing gyms (`indoor-venues`).

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/climbing-crags-*.html`; they're working material and aren't committed.

- **Surfaces:** the crag page (its sign, Regulars, conditions and seasonal closures) and the Crag picker on a climbing activity in Edit activity, on Compose and iOS.
- **Builds on** `SiteScreen` (`feature/site/ui/.../SiteUi.kt`, iOS `SitePage`), the trail page's official status for closures, and Edit activity's cards (`EditActivityUi.kt`, iOS `EditActivityView`). The sign is one of the place-sign family the trailhead place pages started (park brown for a trail, navy with the diver-down flag for a dive site): the first site-kind round to run settles how a kind's sign differs, and later site-kind changes extend it rather than start again.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SiteUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `sites/crags`: crag sites, their import and details, the visit rule (track or athlete's pick), and seasonal closures.

### Modified Capabilities
- `sites/site-import`: extraction gains the climbing rules.
- `sites/site-conditions`: conditions reports apply to crags, with climbing-specific choices (dry, damp, wet, seeping).

## Impact

- **Importer:** climbing rules in `OsmData`, area/crag parentage, and possibly an OpenBeta reader.
- **AppView:** crag visits, the athlete's crag pick in detail visibility, and closures.
- **Clients:** the crag sign look, a "Crag" picker on climbing activities, and fixtures.
- **Depends on** `generic-sites`. `climbing-route-ticks` depends on this.
- **Open questions:**
  1. Should areas be sites too (a big area like Red River Gorge), or only crags and boulders?
  2. OpenBeta's licence and terms for redistribution as public repo records.
  3. Should a boulder field with hundreds of `climbing=boulder` nodes collapse into one site?
