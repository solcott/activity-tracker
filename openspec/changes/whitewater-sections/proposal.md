# Proposal

## Why

The importer already turns `route=canoe` into paddle segments, but whitewater paddlers think in river sections: a named stretch from put-in to take-out, with a class (I-VI), named rapids and a flow that decides whether it runs today. OpenStreetMap's whitewater scheme maps much of this, and USGS publishes public-domain flow gauges for US rivers.

## What Changes

- **Sections as segments.** The importer reads `whitewater=section` ways and relations (with `whitewater:section_grade`, name and gauge references) as paddle segment candidates. They run downstream only, from put-in to egress.
- **A class attribute.** Segments gain a whitewater class from `whitewater:section_grade` (and `whitewater:rapid_grade` for the hardest rapid), as a trail attribute alongside difficulty.
- **Rapids and access.** `whitewater=rapid` points become named points along the section, shown on its page with their class. `whitewater=put_in`, `egress`, `put_in;egress` and `portage` points are shown as access, as `nearby-amenities` amenity kinds (it has shipped).
- **Flow conditions.** A section linked to a USGS gauge (by OSM's gauge tag or a mapping file) shows the current flow and, when the mapping gives a runnable range, whether it's low, runnable or high. This is the first outside live data on a path page (open question 1).
- **Efforts as usual.** A Kayak, Canoe, Whitewater or SUP activity gets efforts on a section like any paddle segment.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/whitewater-sections-*.html`; they're working material and aren't committed.

- **Surfaces:** a section's page (class badges, the rapids list, put-ins and take-outs, and the flow card with low, runnable or high), and the class on map browse rows, on Compose and iOS.
- **Builds on** the trail page (`PathUi.kt`, iOS `PathPage`) and map browse (`SegmentBrowseUi.kt`, iOS `SegmentBrowseView`). The flow card sits with the trail page's one Conditions card, as official trail status does.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `PathUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `segments/whitewater-sections`: section import, class, rapids and access points, and gauge-linked flow.

### Modified Capabilities
- `segments/trail-candidates`: whitewater sections as candidates, downstream only.
- `segments/trail-attributes`: the whitewater class attribute.
- `segments/path-page`: rapids, access points and flow on a section's page.
- `places/amenities`: put-in, take-out, shared, portage and rapid kinds, kept and listed only near paddle lines, and a rapid's class.
- `segments/segment-browse`: a section's row with its class and today's flow, and rapid and access marks at street zoom.
- `segments/segment-direction`: a section's segments run downstream only, named "Downstream only".
- `segments/segment-page`: a river segment's Rapids card.

## Impact

- **Importer:** whitewater rules, rapid and access extraction, and a gauge mapping.
- **Lexicons:** the `river` path kind, a whitewater class in `feed.defs`'s trail attributes, the section's gauge on `feed.path`, its flow in the path view, and five amenity kinds.
- **AppView:** a gauge reading worker (USGS's Water Data API, cached, rate-limited; Flyway V130) and its view.
- **Clients:** class badges, the rapids list, and a flow card.
- **Builds on** `nearby-amenities` (shipped): its rule table, load procedures, along-line query, card and marks.
- **Open questions, settled in design.md:**
  1. The AppView fetches live gauge data from USGS's Water Data API on its own schedule and serves it; clients never call USGS.
  2. Runnable ranges come from the operator's gauge mapping file, each citing its public source; stewards and paddlers' reports may set them in a later change.
  3. American Whitewater's data isn't used.
