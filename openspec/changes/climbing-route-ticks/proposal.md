# Proposal

## Why

For climbers, the unit of a day out is the route: what they sent, at what grade, in what style. A crag visit (`climbing-crags`) says where they were, not what they climbed, and GPS can't tell routes on one cliff apart. Climbers need to log routes themselves ("ticks"), which is a new kind of interaction in this app.

## What Changes

- **Routes.** A climbing route is a public record under its crag: a name, a grade as a string with its system (YDS, French, UIAA, Ewbank, V-scale, Font), a style (sport, trad, top-rope, boulder, aid, ice, mixed), a length in whole metres and a pitch count when known. The importer publishes routes from OSM `climbing=route` / `route_bottom` (and OpenBeta, if `climbing-crags` clears its licence). Athletes can add a missing route, under the same proposed/active/duplicate rules sites use.
- **Ticks.** On an outdoor Climb or Bouldering activity, the athlete adds the routes they climbed, each with a result (onsight, flash, redpoint, pinkpoint, repeat, attempt, top-rope, follow), an optional felt grade and an optional note. Ticks are activity details in a new Ticks detail category, never wider than the activity: on the activity record when Ticks is at the activity's visibility, else only on that tier's details record in the athlete's space, and never on a route record.
- **Derived views.** A route page shows its grade, its consensus grade from ticks (counts only, at the narrowest tier), and ascents the viewer may see. An athlete gets a pyramid of their hardest sends per grade. A crag page lists its routes by grade.
- **Grades are strings.** Lexicons have no floats, so grades stay strings, with an integer sort index per system for ordering and conversion.
- **Not in this change:** grade conversion tables beyond a sort index, topos/photos of routes, and indoor gym routes.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/climbing-route-ticks-*.html`; they're working material and aren't committed.

- **Surfaces:** the route page (grade, consensus grade, ascents), the tick editor on a climbing activity, the athlete's pyramid, and the ticks on the activity page, on Compose and iOS.
- **Builds on** the crag page from `climbing-crags`, Edit activity (`EditActivityUi.kt`, iOS `EditActivityView`) and the boards (`SegmentLeaderboardScreen`). The route page and the pyramid are new screens, so this is a full round with options; it runs after `climbing-crags`' round.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting the route page and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `climbing/route-records`: route records, their import, athlete-added routes and their statuses, grades and sort indexes.
- `climbing/route-ticks`: ticks on an activity, their results, their visibility, and the derived route, crag and athlete views.

### Modified Capabilities
- `feed/detail-visibility`: Ticks joins the detail categories.
- `feed/activity-page-layout`: a climbing activity orders its Crag, Routes and Summits cards.
- `feed/feed-cards`: a climb's card shows its hardest send.
- `sites/crags`: the crag page gains a Routes card, and its sign counts route records.
- `profile/profile-page`: a Climbing card opens the athlete's pyramid.

## Impact

- **Lexicons:** a route record, a tick detail, route and ascent queries, and the mirror and overrides.
- **AppView:** route indexing, the tick detail through spaces at the activity's tier, and consensus grade counts.
- **Importer:** route extraction under crags.
- **Clients:** a tick editor on climbing activities, route and pyramid screens on Compose and SwiftUI, and fixtures.
- **Depends on** `climbing-crags`.
- **Decided in the design round** (Dec 13, 2026):
  1. Ticks get a new detail category, Ticks.
  2. An athlete-added route is proposed until 2 distinct climbers tick it, then active; archived after 180 days.
  3. No gym routes or indoor ticks in this change; `indoor-venues` may add free-text ticks later.
