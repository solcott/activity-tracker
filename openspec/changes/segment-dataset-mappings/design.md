# Design

## Context

See proposal.md for why. Today:
- `AgencyRules` is an enum with one entry per agency kind (`usfs`, `nps`, `blm`), each implementing `featureKey`, `groupsOf`, `closedTo`, `attributeFields` and `facts`.
- `AgencyReader` reads any GeoJSONSeq generically and snaps lines into `OsmWay`s whose `rules` is the enum entry.
- `TrailRules` (`source`, `license`, `attribution`) is the interface trail building, cutting, the closure filter and the attribute combiner all go through. Its `license` is `LICENSE_AGENCY = "CC0-1.0"` for every agency.
- `segment-fetch.sh` fetches NPS and BLM from ArcGIS FeatureServers through `ogr2ogr` with a bbox query, and USFS from a file geodatabase.
- Region presets are shell `.conf` files sourced by the scripts.

## Goals / Non-Goals

**Goals:**
- Add a city, county or state layer by writing one reviewed file. No Kotlin change.
- Make the licence a per-dataset fact that flows to candidates, paths, records and the credit line.
- Keep the USFS, NPS and BLM rules exactly as they are.

**Non-Goals:**
- Difficulty (`trail-difficulty`), moving attributes onto OSM ways (`trail-attribute-conflation`), live status (`official-trail-status`), descriptions and photos (`path-description-photo`).
- A general expression language in mappings: only field-equals-value tables and passthrough fields.
- Non-ArcGIS services. WFS or plain GeoJSON downloads can come later as another fetch type in the same file.

## Decisions

### Mapping files are JSON, read by the importer
`scripts/segment-datasets/<id>.json`, for example:

```json
{
  "id": "us-ut-draper",
  "title": "Draper City Trails",
  "service": { "type": "arcgis", "url": "https://services2.arcgis.com/nAPVXppTJAHM40Se/arcgis/rest/services/Draper_City_Trails_view/FeatureServer/1", "where": "1=1" },
  "license": "CC-BY-4.0",
  "attribution": "Draper City GIS Division",
  "key": "ID",
  "name": "Name",
  "open":   { "ride": { "BikesAllowed": ["Yes"] }, "run": { "HikingAllowed": ["Yes"] }, "hike": { "HikingAllowed": ["Yes"] } },
  "closed": { "ride": { "BikesAllowed": ["No"] },  "run": { "HikingAllowed": ["No"] },  "hike": { "HikingAllowed": ["No"] } },
  "attributes": {
    "surface": { "field": "Surface", "values": { "Paved": "paved", "Unpaved": "dirt" } },
    "dog":     { "field": "DogsAllowed", "values": { "No": "no", "On-Leash": "leashed", "Off-Leash": "yes" } },
    "horse":   { "field": "EquestriansAllowed", "values": { "Yes": "yes", "No": "no" } },
    "operator": { "field": "Owner" }
  }
}
```

- The importer parses the file with kotlinx.serialization, which it already uses, into a `MappedRules : TrailRules` instance. It gets its fields lower-cased, as `AgencyReader` already does.
- The fetch script reads `service`, `license` and `id` with `jq`, added to its missing-tools check beside `osmium` and `ogr2ogr`.
- Rejected:
  - Shell `.conf`: value tables don't fit shell variables.
  - YAML: adds a parser dependency for no gain.
  - Kotlin entries per city: the thing this change removes.

### `AgencyRules` becomes a sealed interface, not an enum
The enum is replaced by `sealed interface AgencyRules : TrailRules`:
- The USFS, NPS and BLM objects keep their bodies as they are.
- There is one `MappedRules(mapping)` class. Its `license` and `attribution` come from the mapping.
- `AgencyDataset` holds an `AgencyRules`. `--agency <kind>=<file>` stays for the three agencies, and `--dataset <mapping.json>=<file>` adds a mapped one.
- `kind` for a mapped dataset is its id. That keeps `agencyFeatures` (`<kind>:<key>`) and candidate ids stable and distinct per dataset.
- The `facts()` source is `TrailSource.LOCAL`.

### The licence gate is a fixed allow-list in both places
- Allowed: `CC0-1.0`, `PDDL-1.0`, `public-domain`, `CC-BY-4.0`, `ODC-By-1.0`.
- The script refuses before downloading anything. The importer refuses again when parsing, so a hand-fetched file can't slip through.
- `public-domain` is not an SPDX id. It's kept as written for US government works published without a licence but stated as public domain.
- Share-alike licences (ODbL, CC-BY-SA) are refused here. OSM is handled separately, and mixing share-alike layers would bind every derived line.

### Fetching reuses the existing ArcGIS path
- The script's `feature_service` URL builder and `ogr2ogr -f GeoJSONSeq` already read NPS and BLM. GDAL's ESRIJSON driver pages through `resultOffset` when the service advertises pagination.
- The mapping's `where` goes into the query.
- Output: `build/segment-import/<region>/datasets/<id>.geojsons`, written through `.part` and renamed on success, as agencies are today.
- The presets gain `DATASETS="us-ut-draper"`.

### One `local` source value, credit by attribution
- Adding `draper`, `ugrc`, ... to `trailSources` would need a lexicon change per dataset. `local` plus the record's `attribution` says the same.
- The detail-source label reads "Local trail data".
- The credit line keeps naming the dataset, and adds the licence name when it requires attribution.

### Credit-line UI is designed with impeccable
- The credit already exists for agency segments. Adding "under CC BY 4.0" is a small text change, but it sits in the map credit on every Segment and Trail page on both shells.
- Before UI code, run the `impeccable:impeccable` skill against `DESIGN.md` for the credit's wording, wrapping and link affordance. Record its outcome here.
- After implementation, run its critique on the Compose and SwiftUI screenshots.

**Outcome (impeccable design pass, Operate mode):**
- **Source caption:** "Local trail data", a noun phrase like its neighbours ("OpenStreetMap", "Forest Service"), muted under the row's value as they are. The dataset's own name stays in the credit, so a row never carries a long attribution.
- **Credit:** two lines on both shells, as today: "From Draper City GIS Division trail data", then "Data licence: CC BY 4.0". For `CC-BY-4.0` and `ODC-By-1.0` the licence line shows the licence's human name and links to its deed (creativecommons.org/licenses/by/4.0, opendatacommons.org/licenses/by/1-0), drawn as OSM's credit link is: the brand colour with the shared link highlight in Compose, a `Link` on iOS. Other licences keep their identifier as plain muted text.
- **Why two lines:** an attribution runs to 100 graphemes, so a joined "… trail data · CC BY 4.0" wraps mid-phrase on a phone and can't give the licence its own tap target. CC BY asks for a link to the licence where practical, and the deed is the one place that explains it to a rider.

## Risks / Trade-offs

- [A dataset changes its schema or values silently] → Unmapped values give nothing, never a wrong value. The run reports each mapped field's unmatched values with counts, so an operator sees drift.
- [A city's licence changes] → The mapping records the licence the operator verified. The probe prints the current licence text, so re-checking is a single command; candidate checks already happen per import.
- [GDAL pagination differs by service] → Spec scenario "More features than a page" gets a fixture test with a stub server. If a service lacks pagination, fall back to `resultOffset` loops in the script.
- [Draper overlaps OSM in Corner Canyon] → `CandidateDedup` prefers agency candidates, so Draper lines win over OSM's for segments, which is wanted for licence-clean lines with stated uses. Paths still prefer OSM (`path-import`). Moving Draper's attributes onto OSM paths is `trail-attribute-conflation`.

## Migration Plan

- Bump the candidates and paths file versions.
- The first import of `us-utah` with `DATASETS` stages Draper candidates as new ids. Nothing published changes until those are ridden or published with `--all`.
- Rollback: drop `us-ut-draper` from the preset. Staged candidates disappear with the next run, and published segments stay, as the importer never deletes.
