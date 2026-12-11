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

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/cave-dive-sites-*.html`; they're working material and aren't committed.

- **Surfaces:** the overhead warning on a cave or cavern site's sign and About, and a cave dive's penetration figure on the activity page, on Compose and iOS.
- **Builds on** `SiteScreen` (`feature/site/ui/.../SiteUi.kt`, iOS `SitePage`) and the activity page's dive card. This is a refinement round: the warning stays inside the dive site page's identity and reads as a safety notice, not decoration.
- **Recorded:** the chosen direction becomes the surface brief's direction contract (`impeccable surface-brief write`, targeting `SiteUi.kt` and its iOS views), and the change's row in `.impeccable/redesign-status.md` moves from not started to mockups pending to direction chosen.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it (`impeccable-finish-reviewer`), its verdict recorded in the brief, and DESIGN.md updated with any new component.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `sites/site-import`: the cave/cavern extraction rules and the springs dataset.
- `sites/site-records`: the cave/cavern type, the overhead flag, and the sign and About warning.

## Impact

- **Importer:** `OsmData` rules, and a springs mapping file in `scripts/segment-datasets/`.
- **Lexicons:** the dive-site details gain the type and the flag.
- **Clients:** the warning on the dive sign and About, on Compose and SwiftUI, plus strings and fixtures.
- **Depends on** `generic-sites` for the per-kind details object.
- **Open questions:**
  1. Should cavern (daylight zone) and cave be separate types, with different warning text?
  2. Do the dive file formats we read (Shearwater, FIT) carry anything usable for penetration?
  3. Should sites have a "restricted access" note (landowner permission, certification card checks), as many springs do?
