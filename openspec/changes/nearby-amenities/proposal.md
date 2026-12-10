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

## Capabilities

### New Capabilities
- `places/amenities`: what counts as an amenity, its import, storage, and the along-a-line and near-a-site queries.

### Modified Capabilities
- `segments/path-page`: lists and maps the amenities along a path.
- `segments/segment-page`: the same for segments.
- `dive-sites/site-records`: the dive site page lists nearby dive centres.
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
