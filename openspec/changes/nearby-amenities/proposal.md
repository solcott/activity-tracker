# Proposal

## Why

"Is there water on this trail?", "Where do I park?", "Is there a hut at the top?" and "Which dive shop runs boats here?" are questions people answer before they go, and OpenStreetMap already has the answers. The importer reads the same extracts and throws these features away.

## What Changes

- **Import.** The importer extracts named or useful amenities near imported paths, segments and sites:
  - trailheads (`highway=trailhead`), parking, drinking water, toilets, shelters
  - huts (`tourism=alpine_hut` / `wilderness_hut`), viewpoints, waterfalls
  - bike repair stations, slipways and boat launches, dive centres
  
  Each keeps its position, kind, name and a few useful tags (opening hours, seasonal, fee, drinking water quality).
- **Informational only.** Amenities have no visits, regulars, leaderboards or names voting, and athletes can't create them. They're reference data shown alongside places.
- **On pages.**
  - A path or segment page lists the amenities along it, with distance from the start ("Water at 3.2 mi").
  - Its map shows them as small markers.
  - A dive site page lists dive centres within a configured distance.
  - Amenities appear on map browse at high zoom.
- **Where they're stored** is decided in design (open question 1): importer records in the importer account's repo, like segments (public, but potentially millions), or reference data the AppView loads from the importer's output, which would be a new path into the AppView.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/nearby-amenities-*.html`; they're working material and aren't committed.

- **Surfaces:** amenity rows along a path or segment, their map markers and an icon per kind, and the dive centres on a dive site page, on Compose and iOS.
- **Builds on** the trail and segment pages (`PathUi.kt`, `SegmentUi.kt`, iOS `PathPage`, `SegmentPage`) and `SiteScreen` (`feature/site/ui/.../SiteUi.kt`, iOS `SitePage`). Amenities are reference data beside the place, so they must never compete with the place's own figures.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `PathUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- `places/amenities`: what counts as an amenity, its import, storage, and the along-a-line and near-a-site queries.

### Modified Capabilities
- `segments/path-page`: lists and maps the amenities along a path.
- `segments/segment-page`: the same for segments.
- `sites/site-records`: the dive site page lists nearby dive centres.
- `segments/segment-map-viewer`: amenity markers.

## Impact

- **Importer:** amenity extraction alongside `extract --paths` and `extract-sites`.
- **AppView:** storage, plus a spatial query along a line and around a point.
- **Lexicons:** an amenity view, and a record if they're stored in a repo.
- **Clients:** amenity rows and map markers, plus icons for each kind in `:ui-resources` and the iOS resources.
- **Independent** of `generic-sites`. `whitewater-sections` uses its put-ins, take-outs and slipways.
- **Open questions:**
  1. Records in the importer's repo, or AppView reference data?
  2. How do we keep amenities fresh when OSM removes one (a water source that's gone dry)?
  3. Should athletes be able to report "no water here" through trail reports?
