# Proposal

## Why

OpenStreetMap maps only a fraction of the wrecks US divers visit. NOAA's Wrecks and Obstructions data (from its electronic navigational charts and the retired AWOIS database) is public domain and covers US waters thoroughly, so it can fill in wreck dive sites without athletes having to create them.

## What Changes

- **A new site source.** The importer reads the wreck points of NOAA's Electronic Navigational Charts (ENC Direct to GIS, the Office of Coast Survey's live chart layers, queried by the region's box) and turns each named wreck into a dive site of kind dive, with source `agency`, licence public domain, and NOAA as the attribution. AWOIS, the older wreck database, is retired and no longer served.
- **Names.** Few charted wrecks carry a name, so a wreck is named by its chart name or, failing that, by a vessel named at the start of its chart note ("F/V Pacific Knight"). Unnamed or "unknown" wrecks are dropped.
- **Filtering.** Obstructions, wrecks that stand always dry, and wrecks whose charted depth is beyond the region's limit (default 60 m) are dropped.
- **Radius from the chart's scale.** ENC Direct gives no position quality, so a wreck charted only at a smaller scale gets a wider radius, up to the 500 m maximum.
- **Duplicates.** A wreck within 50 m of an OSM dive site in the same extract is left to OSM, and every wreck still passes the publish check (no live site within 50 m, through `importer.checkSites`). A NOAA wreck near an OSM dive site whose name agrees with it, but further than 50 m away, is reported for review instead of published.
- **Region presets** opt in with a `--wrecks` flag on `scripts/segment-import.sh`, and may set their own depth limit (`WRECKS_MAX_DEPTH`, for the deeper wrecks off North Carolina).

## Design round

None: no screen changes. Wrecks show as ordinary dive sites, on the dive site page as it is.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `sites/site-import`: the NOAA wrecks source, its names and filters, radius from the chart's scale, and the near-name review report.

## Impact

- **Importer:** a NOAA wrecks reader (ENC Direct GeoJSON), `segment-fetch.sh`, `segment-import.sh` and the region presets.
- **No lexicon or client changes:** wrecks are ordinary dive sites.
- **Independent** of `generic-sites` (wrecks are ordinary dive sites of kind dive), so it could ship first.
- **Settled questions:**
  1. Source: ENC Direct's wreck layers. AWOIS is retired (Coast Survey points to ENC Direct) and its services no longer answer; ENC Direct is current, public domain and queryable by box. Only about 1% of its wrecks carry a chart name, hence names from chart notes too.
  2. A wreck charted more than 50 m from an OSM dive site of an agreeing name is reported for review, not published.
  3. The depth limit is per region: 60 m unless a preset sets `WRECKS_MAX_DEPTH`.
