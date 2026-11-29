# Proposal

## Why

Colorado has the richest statewide trail layer in the country, COTREX (83,000 trails), but it states no licence. Colorado Parks and Wildlife calls it their "product and property", so we can't republish it. Some Colorado datasets are openly licensed and say what OSM often doesn't:
- Jefferson County's open space trails (987 lines, public domain) give each trail's difficulty and who may use it.
- Denver's trails (7,690 lines, ODC-By) give surface and width, and cover Denver Mountain Parks such as Red Rocks.

Both are published on Colorado's Socrata portal, not ArcGIS, so mapped datasets need a second service type.

## What Changes

- Mapping files gain a `socrata` service type: a dataset on a Socrata open data portal, fetched as GeoJSON through its resource API, paged, and filtered by the mapping's query and the region's box.
- Two Colorado mapped datasets:
  - `us-co-jeffco-open-space`: public domain, "Jefferson County". Uses come from `user_type`: Multi Use opens ride, run and hike; Hiker Only and No Bikes open run and hike and close ride; Bikes Only opens ride and closes run and hike. `trail_diff` (Least, More, Most Difficult) maps to difficulty once `trail-difficulty` lands. The key is `objectid`.
  - `us-co-denver-trails`: ODC-By-1.0, "City and County of Denver". Only named rows of the trail classes Regional, Mountain, Minor Trail and Neighborhood are kept; sidewalks, park circulation and ramps are left out. Surface comes from `surface_ty`, width from `width_ft` and the operator from `jurisdicti`. The key is `globalid`.
- A `us-colorado` region preset: its Geofabrik extract, its box, the Forest Service, Park Service and BLM, those two datasets, and English.
- What stays out, stated in the presets' and datasets' documentation:
  - **COTREX** stays out until CPW grants a licence or states one. Its fetch is never added, and the licence gate would refuse it.
  - **CPW's "Trails in Colorado State Parks"** on data.colorado.gov is only a link to a CPW web page, with no data behind it. It is dropped.
  - Layers published "for internal use" or "not for 3rd party apps", such as Wisconsin DNR's and Idaho IDPR's, stay out by the same gate.

## Capabilities

### New Capabilities
<!-- none -->

### Modified Capabilities
- `segments/trail-datasets`: mapped datasets can come from a Socrata portal.
- `segments/segment-import`: Colorado gets a region preset with its open datasets.

## Impact

- `scripts/segment-fetch.sh` (a Socrata fetch beside the ArcGIS one) and `scripts/segment-dataset-probe.sh` (describing a Socrata dataset).
- The importer's mapping parser accepts the new service type. Reading stays GeoJSONSeq, so `AgencyReader` doesn't change.
- New `scripts/segment-datasets/us-co-jeffco-open-space.json` and `us-co-denver-trails.json`, and `scripts/segment-regions/us-colorado.conf`.
- Depends on `segment-dataset-mappings`. Jefferson County's difficulty needs `trail-difficulty`; without it, that table is simply left out of the mapping.
- Jefferson County's dataset was last updated in 2021. Its lines may lag the ground, and OSM and the closure filter still apply.
- No lexicon, AppView or UI change.
