# Proposal

## Why

Cave and cavern diving (Florida's springs, Mexico's cenotes, European resurgences) is a large part of the diving the app already tracks, but its sites are rarely tagged `sport=scuba_diving` in OpenStreetMap, so `extract-sites` misses them. And a cave is an overhead environment where untrained divers die: a cave site must not look like a reef.

## What Changes

- **A cave kind for dive sites.** A dive site's details gain a `cave` / `cavern` type alongside the existing wreck and reef/wall types (today these only set the radius). An `overhead` flag marks every cave and cavern site.
- **Import.**
  - `extract-sites` reads dive sites tagged `scuba_diving:type=cave` or `cavern`.
  - It also reads named `natural=spring`, `natural=cave_entrance` and sinkhole/cenote elements that carry a diving signal: `sport=scuba_diving` / `free_diving`, or a `scuba_diving:*` tag. Dry caves are never imported.
  - Florida's public springs datasets fill in through a dataset mapping file, if their licence allows.
  - Cave survey maps (NSS-CDS, local survey groups) are out: they aren't openly licensed.
- **The warning.** A cave or cavern site's sign and About show that it's an overhead environment and that cave (or cavern) training is required. The page never offers directions beyond the entry.
- **Visits are unchanged.** A dive visits a cave site by its entry position, as any dive does.
- **Dive data.** A cave dive's page may show penetration distance when the dive file records it (open question 2).

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `dive-sites/site-import`: the cave/cavern extraction rules and the springs dataset.
- `dive-sites/site-records`: the cave/cavern type, the overhead flag, and the sign and About warning.

## Impact

- **Importer:** `OsmData` rules, and a springs mapping file in `scripts/segment-datasets/`.
- **Lexicons:** the dive-site details gain the type and the flag.
- **Clients:** the warning on the dive sign and About, on Compose and SwiftUI, plus strings and fixtures.
- **Depends on** `generic-sites` for the per-kind details object.
- **Open questions:**
  1. Should cavern (daylight zone) and cave be separate types, with different warning text?
  2. Do the dive file formats we read (Shearwater, FIT) carry anything usable for penetration?
  3. Should sites have a "restricted access" note (landowner permission, certification card checks), as many springs do?
