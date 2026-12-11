# Proposal

## Why

OpenStreetMap maps only a fraction of the wrecks US divers visit. NOAA's Wrecks and Obstructions data (from its electronic navigational charts and the retired AWOIS database) is public domain and covers US waters thoroughly, so it can fill in wreck dive sites without athletes having to create them.

## What Changes

- **A new site source.** The importer reads NOAA's wrecks data for a region's box and turns each named wreck into a dive site candidate of type wreck, with source `agency`, licence public domain, and NOAA as the attribution.
- **Filtering.** Only named wrecks are kept. Obstructions, unnamed or "unknown" wrecks, and wrecks whose charted depth is beyond a configured limit (default 60 m) are dropped. Positions marked approximate get a wider radius, up to the 500 m maximum.
- **Duplicates.** Wrecks pass through the existing duplicate rule (no live site within 50 m) through `importer.checkDiveSites`, so a wreck OSM or an athlete already has isn't added twice. A NOAA wreck near an OSM wreck of a similar name, but further than 50 m away, is reported for review instead of published (open question 2).
- **Region presets** can opt in with a `--wrecks` flag on `scripts/segment-import.sh`.

## Design round

None: no screen changes. Wrecks show as ordinary dive sites, on the dive site page as it is.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `sites/site-import`: the NOAA wrecks source, its filters, radius from position quality, and the near-name review report.

## Impact

- **Importer:** a NOAA wrecks reader (ENC/shapefile or GeoJSON download), `segment-fetch.sh` and the region presets.
- **No lexicon or client changes:** wrecks are ordinary dive sites.
- **Independent** of `generic-sites` (it uses the existing wreck type), so it could ship first.
- **Open questions:**
  1. Which NOAA download is current and stable: the ENC Direct wrecks layer or the AWOIS archive?
  2. How should a wreck charted at a different position from OSM's be handled: publish, skip or report?
  3. Should the depth limit differ by region (tech wrecks off North Carolina)?
