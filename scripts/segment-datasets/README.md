# Dataset mappings

Each `<id>.json` here maps one agency layer for the segment importer: what it reads, under which licence, and with what credit
(`server/segment-importer/README.md`, segments/trail-datasets). Only openly licensed layers that permit republishing get a mapping.

## Layers checked and left out

- **Florida springs** (Florida Geological Survey's "Florida Springs" point layer on FDEP's open data portal, `OpenData/SPRINGS/MapServer/1`;
  checked December 2026 for cave-dive-sites, sites/site-import). Not mapped, for two reasons:
  - **No open licence.** The item's licence field is a disclaimer only (no warranty, use at your own risk), with no public-domain, CC0, CC
    BY or other grant to republish, and its metadata's other constraints are blank. A mapping needs a licence that permits republishing.
  - **No diving field.** Nothing in the layer marks which springs are dived (its fields describe the spring, its magnitude and its data
    source), so even an open copy couldn't tell a cave diving spring from a swimming hole.

  Florida's diving springs come from OpenStreetMap instead, through `extract-sites`' spring, cave entrance and sinkhole rules. Revisit if
  FDEP publishes the layer under an open licence; ask FGS before relying on Florida's public-records law alone.
