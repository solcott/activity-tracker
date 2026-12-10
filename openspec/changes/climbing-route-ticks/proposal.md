# Proposal

## Why

For climbers, the unit of a day out is the route: what they sent, at what grade, in what style. A crag visit (`climbing-crags`) says where they were, not what they climbed, and GPS can't tell routes on one cliff apart. Climbers need to log routes themselves ("ticks"), which is a new kind of interaction in this app.

## What Changes

- **Routes.** A climbing route is a public record under its crag: a name, a grade as a string with its system (YDS, French, UIAA, Ewbank, V-scale, Font), a style (sport, trad, top-rope, boulder, aid, ice, mixed), a length in whole metres and a pitch count when known. The importer publishes routes from OSM `climbing=route` / `route_bottom` (and OpenBeta, if `climbing-crags` clears its licence). Athletes can add a missing route, under the same proposed/active/duplicate rules sites use.
- **Ticks.** On a Climb or Bouldering activity, the athlete adds the routes they climbed, each with a result (onsight, flash, redpoint, pinkpoint, repeat, attempt, top-rope, follow) and an optional note. Ticks are activity details in their own detail category (open question 1), never wider than the activity, stored per that category's tier and never in a public record.
- **Derived views.** A route page shows its grade, its consensus grade from ticks (counts only, at the narrowest tier), and ascents the viewer may see. An athlete gets a pyramid of their hardest sends per grade. A crag page lists its routes by grade.
- **Grades are strings.** Lexicons have no floats, so grades stay strings, with an integer sort index per system for ordering and conversion.
- **Not in this change:** grade conversion tables beyond a sort index, topos/photos of routes, and indoor gym routes.

## Capabilities

### New Capabilities
- `climbing/route-records`: route records, their import, athlete-added routes and their statuses, grades and sort indexes.
- `climbing/route-ticks`: ticks on an activity, their results, their visibility, and the derived route, crag and athlete views.

### Modified Capabilities
- `feed/detail-visibility`: ticks join the detail categories (or ride on an existing one).
- `feed/activity-page-layout`: a climbing activity shows its ticks.

## Impact

- **Lexicons:** a route record, a tick detail, route and ascent queries, and the mirror and overrides.
- **AppView:** route indexing, the tick detail through spaces at the activity's tier, and consensus grade counts.
- **Importer:** route extraction under crags.
- **Clients:** a tick editor on climbing activities, route and pyramid screens on Compose and SwiftUI, and fixtures.
- **Depends on** `climbing-crags`.
- **Open questions:**
  1. Should ticks get a new detail category, or share Map or Notes?
  2. Should athlete-added routes need activation by distinct climbers, as sites do?
  3. Should gym routes (resetting every few weeks) ever be routes, or only free-text ticks on an `indoor-venues` venue?
