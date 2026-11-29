# Proposal

## Why

Cities, counties and states publish trail layers that know more than OpenStreetMap about their own trails: Draper City's 180 trails (CC BY 4.0) carry each trail's allowed uses, dog rule and owner, and Utah's UGRC layer (CC BY 4.0) covers 48,000 trails. The importer can read only the Forest Service, Park Service and BLM, each written as code with a hard-coded CC0 licence. A dataset per city can't mean code per city, and their licences differ.

## What Changes

- A **mapped dataset**: a public trail layer the importer reads through a declarative mapping file in the repository instead of code. The file names its service, licence, attribution, key and name fields, and the value tables that give sport groups, closures and trail attributes.
- A **licence gate**: a dataset whose licence isn't on the allowed list (CC0-1.0, PDDL-1.0, CC-BY-4.0, ODC-By-1.0, or `public-domain`) is refused before anything is fetched or extracted.
- Candidates and paths from a mapped dataset carry **its** licence and attribution, not CC0. They keep `source` `agency`.
- Trail attribute sources gain one value, `local`, for any mapped dataset. Each dataset still credits itself by name.
- Where a segment's line is drawn, a credit for an agency segment whose licence asks for attribution (CC-BY-4.0, ODC-By-1.0) also names that licence.
- Region presets list their mapped datasets. Fetching downloads each one's features in the region's box.
- A probe script prints a layer's fields, coded values, feature count and licence text, so writing a mapping takes minutes.
- Draper City is the first mapped dataset, in the `us-utah` preset.

## Capabilities

### New Capabilities
- `segments/trail-datasets`: mapped public trail datasets: the mapping file, the licence gate, how features become trails, closures and attributes through it, fetching, and the probe.

### Modified Capabilities
- `segments/trail-candidates`: agency datasets include mapped datasets; an agency candidate's licence and attribution come from its dataset.
- `segments/trail-attributes`: sources gain `local`.
- `segments/segment-import`: region presets name mapped datasets; published segments carry their dataset's licence.
- `segments/segment-records`: an agency credit names an attribution licence.
- `segments/trail-detail-suggestions`: served detail sources and their row labels include `local`.

## Impact

- `server/segment-importer`: `AgencyRules`/`AgencyReader` gain a mapped-dataset kind beside USFS, NPS and BLM; `Extract` stops hard-coding `LICENSE_AGENCY`; `Main` takes `--dataset <id>=<file>`.
- `scripts/segment-fetch.sh`, `scripts/segment-import.sh` and the region presets; new `scripts/segment-datasets/*.conf` and `scripts/segment-dataset-probe.sh`.
- `lexicons/app/activitytracker/feed/defs.json` (`trailSources` and `trailDetailInfo.source` knownValues), the `core/lexicon` mirror, the AppView's detail source mapping, and the source label on the Segment and Trail pages on both shells.
- The segment credit line on Compose and iOS (designed with impeccable).
- No AppView schema change; candidates and paths file versions go up.
