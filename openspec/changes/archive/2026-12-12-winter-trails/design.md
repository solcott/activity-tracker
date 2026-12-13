# Design

## Context

See proposal.md for why. The design round (`.impeccable/mocks/decision/winter-trails-details.html`, picks recorded in the map browse surface brief's Winter round) settled the proposal's three open questions and how the result shows. What the code already gives:

- `SegmentSport` maps each activity type to at most one sport group. `Sport.SNOWSHOE` is already `hike`; `Sport.SNOWMOBILE` maps to none; there is no sledding activity type. Boards are per activity type (`SegmentBoard.of`), so snowshoers already have a board of their own on any hike segment.
- `feed.defs#trailAttributes.seasons` already holds `winter`, and the Trail details' Season row already reads "Winter only". The folded details line already offers Season.
- `TrailTags` (the OSM `TrailRules`) decides groups per way (`wayGroups`), per route relation (`relationGroups`), which roads a group may cross as shared tread (`crossable`, ride and foot only), and directions (`directions`, alpine always forward). Roads, including `unclassified` and `service`, are `excluded`.
- Segment groups (line groups) ignore sport group, and duplicates are per sport group (`segments/segment-groups`, `segments/trail-candidates`), so a snowmobile segment on a summer trail's line joins that trail's row and is not a duplicate.
- Lift efforts are the precedent for efforts never ranked (`segments/segment-lifts`). The AppView's indexer refuses a sport group outside `SegmentSportGroup.all`, and `plausibleEffort()` needs a speed cap for every group (`maxSpeedMmPerS`).
- Map browse has a Sport menu chip and a second chip (Surface, or Snow's kinds), backed by `BrowseSport`, `SnowKind` and `BrowseFilter` in `feature/segment/api`.

## Goals / Non-Goals

**Goals:**
- Snowmobile, sled and snowshoe lines from OSM reach the segment importer's output, with their groups, directions, attributes and winter season.
- Snowmobile activities match snowmobile segments; nothing ranks them.
- Browse and the Trail page name the new groups and say when a line is winter only, on Compose and iOS.

**Non-Goals:**
- A sledding activity type, and sled efforts or boards (a later change).
- Agency datasets' snowmobile and snowshoe uses (Forest Service managed uses, BLM modes, UGRC): OSM only here. The BLM "snow travel" mode stays nordic.
- Any season control or calendar-based hiding, in browse or on the Trail page's filters.
- Grooming status or live trail conditions for snowmobile clubs (trail reports already cover conditions).
- Club stats and goals by the new groups: `ClubStatSport` is its own list and stays as it is.

## Decisions

### Two new sport groups, appended in app order
`snowmobile` and `sled` join `SegmentSportGroup` (and `feed.defs#segmentSport`'s known values), ordered ride, run, hike, ski, alpine, nordic, sled, snowmobile, paddle, so the Trail page's sport chips list them after the snow groups. `Sport.SNOWMOBILE` maps to `snowmobile`; nothing maps to `sled`. The search queries' `sports` arrays grow their `maxLength` from 7 to 9. Old clients see unknown known-values and skip them, as open enums allow. Implementation goes through the `lexicon-change` skill (JSON, Kotlin mirror and its overrides, AppView, client).
- *Alternative:* a `snowshoe` group (option 2B), rejected: it would remap existing snowshoe activities and re-derive their efforts for a board they already have.
- *Alternative:* adding a Sled activity type now (3B), deferred: it touches the sport catalog, file import maps and every sport picker, which is its own change.

### Snowshoe as a trail attribute, not a group
`trailAttributes` gains `snowshoe: boolean`, true on a marked snowshoe route. It is a detail like the others: combined along a line (true when any way the line covers for at least the combiner's sustained share is marked, the same rule `lit` uses), carried on segments and paths, lent over shared tread, sanitized, and shown where the Trail page reads it. Being a public attribute of a public trail, it raises no privacy question.
- *Alternative:* inferring it from `seasons: [winter]` on a hike segment (2C), rejected: a snowshoe route that follows a summer trail would leave no trace.

### OSM rules, all in `TrailTags`
- `wayGroups`: `piste:type=sled` adds `sled`; `piste:type=hike` or `snowshoe=designated` adds `hike` (not `run`); `snowmobile=designated` adds `snowmobile`.
- `relationGroups`: `route=snowmobile` gives `snowmobile`; `route=piste` gives `sled` for `piste:type=sled`, as it gives `alpine` for downhill.
- `normalized`: the `piste:name` fallback for a nameless way extends from downhill to sled pistes.
- Roads: for `snowmobile` only, a road way that is not a motorway or trunk and is tagged `snowmobile=designated` or `snowmobile=yes` is not excluded, and `crossable` lets snowmobile trails cross any road not closed to them (`snowmobile=no`), since corridors run on unplowed roads for miles, far past the 200 m shared-tread rule. A road tagged `snowmobile=no` is never a snowmobile trail or crossing.
- `directions`: `sled` is always forward, as `alpine` is; `snowmobile` reads `oneway:snowmobile` before `oneway`, as rides read `oneway:bicycle`.
- Facts: candidates of `snowmobile` and `sled`, and `hike` candidates whose every way is a winter-only piste (a `piste:type=hike` way with no `highway`, or `seasonal=winter`), get `seasons: [winter]` when their ways give no season of their own. Snowshoe-marked ways give `snowshoe: true`. Summer groups' candidates on the same ways get neither the added season nor anything else from the snowmobile tags.
- Candidate ids: the new groups use the same id scheme as the others; only ski and nordic share ids today and nothing changes that.

### No ranking for snowmobile efforts, by group
The AppView treats a `snowmobile` segment like a lift: its efforts are recorded and listed but never marked fastest, never ranked, carry no unranked reason, and its leaderboard and Mayors boards return no entries. This sits where lifts are decided (a segment's kind) as a second test on its sport group, so every ranking path (boards, Mayors, the activity's segment list, leaders on the segment and Trail pages, group pairing ranks) reads one predicate. Speed caps: `snowmobile` gets a generous cap (it filters GPS spikes from the listed efforts only), `sled` a downhill one like alpine's.
- *Alternative:* ranked snowmobile boards (3B), rejected in the round: speed boards on shared, motorized winter corridors reward the wrong thing.
- *Alternative:* snowmobile lines as paths with no segments (3C), rejected: paths hold their segments, and snowmobile activities would match nothing.

### Browse: choices in the existing chips, no season filter
`BrowseSport.SNOW` keeps its value and is relabelled "Snow"; its groups gain `sled`, and `SnowKind` gains `SLED` after Nordic. A new `BrowseSport.SNOWMOBILE` sits between Snow and Paddle. With Snow chosen, the second chip's filter name becomes "Snow type", so the two chips don't both read "Snow". Winter-only lines need no filter: they are snowmobile, sled, nordic or snowshoe-only hike lines, so Ride and Run never list them, and the row's line ends with "Winter only" when its served trail attributes' seasons are winter alone. The Trail page's sport chips already split groups, so `segments/path-filters` is unchanged.
- *Alternatives:* calendar hiding (5B) and a Season chip (5C), rejected in the round: winter differs by valley and elevation, and a third chip is a lot to learn for a mark few rows have.

### Display text in Kotlin, drawn twice
Labels and glyphs for the new groups (`sport_*` labels through `LabelText`, `AppIcon` entries over Material's `snowmobile`, `sledding`, `snowshoeing` and their SF Symbol counterparts), the kicker's "Snowshoe route", the "Winter only" row suffix and "Snowmobile rides aren't ranked." are chosen once in the `-api` text objects (`TrailTexts`, the browse and segment texts) and resolved by Compose and SwiftUI. The iOS views (`SegmentBrowseView`, `PathPage`, `SegmentPage`) read them; `generateIosResources` carries the new strings and icons.

## Risks / Trade-offs

- [Snowmobile road rule pulls in plowed streets tagged `snowmobile=yes` in towns] → Only `designated` makes a way a trail on its own; `yes` only keeps a relation's member or a crossing, and motorways and trunks never qualify.
- [Snowmobile networks are huge (thousands of miles per state)] → They are cut at junctions like any trail; the importer's quality report shows the count per group so a preset run can be checked before publishing.
- [The sled group has segments no activity can match yet] → Documented as intended; sled lines still give paths, browse rows and Trail pages, and a later sledding type starts matching them with no re-import.
- [A summer trail whose ways carry `seasonal=winter` because of the snowmobile use reads Winter only for hikers] → The importer leaves OSM's own season as mapped (that tagging is a mapping error to fix upstream); it only adds a winter season where ways give none.
- [Older clients get unknown sport groups in views] → Open enums: they skip the value; a snowmobile-only path shows with no sport named until they update.

## Migration Plan

Additive. Ship the lexicon and AppView first (indexing the new groups, no ranking), then the importer, then re-run the segment import for presets with winter trails (`scripts/segment-import.sh <preset> --all`) and publish; clients can ship in either order. Rollback: unpublish the new groups' segments and paths through the importer first, then revert the importer; revert the AppView and lexicon last, since an AppView without the groups refuses to index those records.
