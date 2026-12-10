# Proposal

## Why

The importer reads ski pistes (alpine, nordic, skitour) but drops the other winter trails OpenStreetMap maps: snowmobile trails, sled runs and snowshoe routes. Snowmobile and Snowshoe are tracked sports with no segments, and sledding happens on mapped runs at most ski areas.

## What Changes

- **Snowmobile trails.** Ways and `route=snowmobile` relations, and ways with `snowmobile=designated`, become candidates in a new `snowmobile` segment sport group. Snowmobile trails often share forest roads that are summer trails; a winter-only flag keeps them from showing as closed or duplicate summer paths (open question 1).
- **Sled runs.** `piste:type=sled` ways become candidates in a `sled` group, downhill only, like alpine pistes.
- **Snowshoe routes.** `piste:type=hike` (and `snowshoe=designated`) ways become candidates for the `hike` group, with a snowshoe flag so the path page says so. Snowshoe activities already count as hike-group activities (open question 2).
- **Season.** These candidates carry a winter season, so map browse and path filters can hide them in summer and show them in winter.
- **Grooming and difficulty** come from `piste:grooming` and `piste:difficulty`, which the importer already reads for pistes.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `segments/trail-candidates`: snowmobile, sled and snowshoe extraction.
- `segments/segment-groups`: the `snowmobile` and `sled` groups, and which sports map to them.
- `segments/path-filters`: a winter-season filter.
- `segments/trail-attributes`: the winter-season and snowshoe flags.

## Impact

- **Importer:** rules in `TrailTags` and `TrailRules`.
- **Lexicons:** new `SegmentSportGroup` values and attribute flags.
- **AppView:** group matching for the new groups.
- **Clients:** group labels and icons, plus the season filter.
- **Independent** of the site changes.
- **Open questions:**
  1. When a snowmobile trail runs on a summer path, should it be its own segment or a winter attribute on the shared path?
  2. Do snowshoe routes need their own group, or is a `hike` flag enough?
  3. Should snowmobile leaderboards exist at all, or should snowmobile trails be paths only?
