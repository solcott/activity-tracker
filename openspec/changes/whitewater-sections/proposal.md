# Proposal

## Why

The importer already turns `route=canoe` into paddle segments, but whitewater paddlers think in river sections: a named stretch from put-in to take-out, with a class (I-VI), named rapids and a flow that decides whether it runs today. OpenStreetMap's whitewater scheme maps much of this, and USGS publishes public-domain flow gauges for US rivers.

## What Changes

- **Sections as segments.** The importer reads `whitewater=section` ways and relations (with `whitewater:section_grade`, name and gauge references) as paddle segment candidates. They run downstream only, from put-in to egress.
- **A class attribute.** Segments gain a whitewater class from `whitewater:section_grade` (and `whitewater:rapid_grade` for the hardest rapid), as a trail attribute alongside difficulty.
- **Rapids and access.** `whitewater=rapid` points become named points along the section, shown on its page with their class. `whitewater=put_in`, `egress`, `put_in;egress` and `portage` points are shown as access, using `nearby-amenities` if that has shipped, otherwise kept with the section.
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

## Impact

- **Importer:** whitewater rules, rapid and access extraction, and a gauge mapping.
- **Lexicons:** a whitewater class in `feed.defs`'s trail attributes.
- **AppView:** a gauge reading worker (USGS Water Services, cached, rate-limited) and its view.
- **Clients:** class badges, the rapids list, and a flow card.
- **Optional dependency** on `nearby-amenities`.
- **Open questions:**
  1. Should the AppView fetch live gauge data at all, or should clients fetch it directly from USGS?
  2. Who sets runnable ranges: a mapping file, stewards (`clubs/trail-stewards`) or paddlers' reports?
  3. Should American Whitewater's data be used? Its licence must be checked first.
