# Proposal

## Why

Cave and cavern diving (Florida's springs, Mexico's cenotes, European resurgences) is a large part of the diving the app already tracks. Its sites are rarely tagged `sport=scuba_diving` in OpenStreetMap, though, so `extract-sites` misses them. And a cave is an overhead environment where untrained divers die: a cave site must not look like a reef.

## What Changes

- **A dive type on the record.** `feed.site` gains an optional `diveType`, an open enum with `cave` and `cavern` known. It's read only on dive sites. A site of either type is an overhead site, so no separate flag is stored.
- **Import.**
  - `extract-sites` sets the type from `scuba_diving:type=cave` or `cavern`.
  - It also reads named `natural=spring`, `natural=cave_entrance` and `natural=sinkhole` elements that carry a diving signal: `sport=scuba_diving` or `free_diving`, or any `scuba_diving:*` tag. A diving cave entrance is a cave unless it's tagged cavern. A spring or sinkhole is overhead only when tagged so (`scuba_diving:type`, or `cave=yes` for a cave). Dry caves are never imported.
  - Florida's public springs data fills in through a dataset mapping file, but only if its licence turns out to be open.
  - Cave survey maps (NSS-CDS, local survey groups) are out: they aren't openly licensed.
- **The warning.** A cave or cavern site's sign ends in a band:
  - the band reads "Overhead environment", with the warning triangle;
  - a cave's line is "Cave training required. Stay at the entry without it.";
  - a cavern's line is "Cavern training required. Stay within sight of daylight.";
  - the sign stays at the head of the sheet at every height, so the warning can't be scrolled away;
  - the page never offers directions beyond the entry.
- **The type shows everywhere.** The kicker reads "Cave · Dive site" or "Cavern · Dive site", and so does a place row's line. A cave or cavern site's violet ring holds the line arrow (cave diving's directional marker) in rows, on browse's selection card and at its centre on the maps.
- **Access.** `feed.site` gains an optional `access`: an entry fee, a permit, and who runs the site. The importer fills it from OSM's `fee`, `access` and `operator` tags. About shows it as an Access line for imported sites only.
- **Visits are unchanged.** A dive visits a cave site by its entry position, as any dive does.
- **Penetration is dropped.** None of the dive files the app reads (Shearwater, FIT, UDDF) records a horizontal distance, so a cave dive's page gains nothing.

## Design round

Done (2026-12-11). Sketches are in `.impeccable/mocks/decision/cave-dive-sites-details.html` and `cave-dive-sites-mark.html`; they're working material and aren't committed. The picks:

1. **A:** a band across the foot of the dive sign.
2. **A:** cave and cavern are two types, each with its own sentence.
3. **A:** the kicker reads "Cave · Dive site".
4. **B:** a mark of its own, the line arrow inside the ring. It went through two redraws traced from photos of real arrows.
5. **B:** an Access line in About, from the import.

The direction is recorded in the site page's surface brief (`.impeccable/surfaces/olcott-activitytracker-app-site-siteui-kt-d7aca435.md`, "Cave round"). The tasks close with the Impeccable finish review against it.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `sites/site-import`: the overhead extraction rules, the types, the access tags and the springs dataset.
- `sites/site-records`: the dive type and access on the record, the sign's kicker and band, the line arrow, and About's Access line.

## Impact

- **Lexicons:** `feed.site` gains `diveType` and `access`, with a new `#siteAccess` def in `feed.defs`. Both are optional, so older clients and records are unaffected.
- **AppView:** no new column or migration, because `siteView` serves the record whole. It does need lexicon mirror tests, and the privacy inventory notes the new public fields.
- **Importer:** `OsmData` rules, `publish-sites` writing the new fields, and a springs mapping file in `scripts/segment-datasets/` if the licence allows.
- **Clients:**
  - the sign's band and kicker, `PlaceMark`'s arrow, the map's centre mark and About's Access line;
  - all on Compose and SwiftUI, with strings, fixtures and screenshots.
- **Not in this change:** choosing a type when an athlete creates a dive site. Their sites stay untyped until a later change adds that to Create dive site.
