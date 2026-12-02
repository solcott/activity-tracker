# Proposal

## Why

Trails & roads browse can't tell a paved path from a dirt one, and its Ski and Alpine chips read as two unrelated sports. Athletes on road bikes, strollers or wheelchairs want paved trails; mountain bikers and trail runners want the opposite. Snow sports are one choice to most people, narrowed by where they ski: at a resort, in the backcountry, or on nordic loops. Nordic and backcountry are one sport group today, so a cross-country skier's efforts land on skin tracks and a backcountry skier's on groomed loops.

## What Changes

- **Nordic sport group.** A new `nordic` group: cross-country skiing matches it; `ski` becomes backcountry only. The importer maps OSM `piste:type=nordic`, `route=ski` and agencies' cross-country uses to `nordic`, and `piste:type=skitour` to `ski`. Nordic candidates hash `ski` in their ids, so they keep their ids and `refine` moves their published segments to `nordic` in place.
- **Several groups in one search.** `searchSegments`, `searchSegmentNames` and `searchPathNames` take an optional `sports` array; `sport` stays for older clients.
- **Ski & snowboard chip.** Browse's sport chips are All, Ride, Run, Hike, Ski & snowboard and Paddle. Under Ski & snowboard a second row offers All, Resort, Backcountry and Nordic.
- **Surface filter.** Under All, Ride, Run and Hike the second row offers Any surface, Paved, Mixed and Unpaved, judged on the device from the trail attributes search results already carry. Paddle has no second row.
- iOS draws the two rows as two menu chips.

## Capabilities

### Modified Capabilities
- `segments/segment-browse`: the sport chips, the snow row and the surface row.
- `segments/segment-records`: seven sport groups; cross-country skiing maps to `nordic`.
- `segments/path-page`: a Trail page opened under several snow groups opens on the first one the trail has.
- `segments/segment-import`: nordic sources map to `nordic` and keep their ids; refine moves a published segment's sport group.

## Impact

Lexicons (`nordic` known value, `sports` params), `core/lexicon` (`SegmentSportGroup.NORDIC`, `SegmentSport`), AppView search filters, the segment importer (tags, agency rules, ids, refine), the browse contract, presenter and both UIs, strings and samples. Existing efforts of cross-country activities on `ski` segments are dropped and rematched when refine moves those segments to `nordic`, as for any segment whose sport changes.
