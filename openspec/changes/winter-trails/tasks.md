# Tasks

## 1. Before starting

- [x] 1.1 Read the map browse surface brief's "Winter round" (`.impeccable/surfaces/itytracker-app-segment-segmentbrowseui-kt-716b9a6c.md`, run `impeccable surface-brief read` on `SegmentBrowseUi.kt`) and the sketch `.impeccable/mocks/decision/winter-trails-details.html`. Merge `main` into the branch. Verify the brief's Winter round lists all six picks and its recording decisions (muted Winter only, Snow type chip name, no one-way wording on sled).

## 2. Lexicons

- [x] 2.1 Following the `lexicon-change` skill, add `sled` and `snowmobile` to `feed.defs#segmentSport` and to every lexicon that repeats its known values (`searchSegments`, `searchSegmentNames`, `searchPathNames`), raising their `sports` arrays' `maxLength` from 7 to 9, and add an optional boolean `snowshoe` to `feed.defs#trailAttributes`. Verify `./gradlew lintLexicons` passes.
- [x] 2.2 Regenerate the `feed` namespace and add `SegmentSportGroup.SLED` and `SNOWMOBILE` to `all` in app order (after `nordic`, before `paddle`), with speed caps in `maxSpeedMmPerS`, and map `Sport.SNOWMOBILE` to `snowmobile` in `SegmentSport`. Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest`, plus `SegmentSport` tests for snowmobiling, snowshoeing and a sled-free mapping.
- [x] 2.3 Note `snowshoe` as a public trail attribute in `.agents/rules/privacy-model.md`, and run the `lexicon-auditor` agent over `feed.defs` and the three search queries. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. Importer

- [x] 3.1 In `TrailTags`, add the winter way and relation rules: `piste:type=sled`, `piste:type=hike` and `snowshoe=designated` (hike, not run), `snowmobile=designated`, `route=snowmobile`, `route=piste` with `piste:type=sled`, and the `piste:name` fallback for sled pistes. Verify `TrailTags` tests cover each `segments/trail-candidates` scenario under "Winter ways qualify by sport group", "Winter route relations are trails" and "A trail way needs a name".
- [x] 3.2 Add the snowmobile road rule (designated or `yes` roads other than motorway and trunk kept for snowmobile, any-length crossings, `snowmobile=no` never) and the directions (`sled` always forward, `oneway:snowmobile` over `oneway`). Verify tests cover "Snowmobile trails follow the roads designated for them" and "Sled and snowmobile candidates follow their directions", and that ride, run and hike candidates on the same extract are unchanged (the existing candidate tests pass).
- [x] 3.3 Read `snowshoe` from OSM tags in `OsmFacts`, combine it along a line at the 25% share, lend it over shared tread with the other attributes, report it in the quality report, and give `seasons: [winter]` to winter-only candidates when their ways give none. Verify tests cover every `segments/trail-attributes` scenario under "OSM snowshoe tags map to the snowshoe mark" and "Winter-only candidates carry the winter season".
- [x] 3.4 Run the extract over a synthetic OSM extract holding a snowmobile corridor on a summer track and an unplowed road, a sled run and a snowshoe-only loop beside a summer trail marked `piste:type=hike`. Verify the candidates file holds the expected groups, directions, `snowshoe` and seasons, and that `segment-import` skill's publish dry run accepts it.

## 4. AppView

- [x] 4.1 Index and serve the new groups (the indexer's group check, paths' `sports`, search by `sports` of up to 9, one-way wording leaving `sled` out as it does `alpine`) and sanitize and serve `snowshoe` for the importer's records only. Verify `:server-appview:test` covers a sled and a snowmobile segment indexed and searched, and an athlete's `snowshoe` dropped.
- [x] 4.2 Keep snowmobile efforts unranked: the lift test becomes one predicate (lift, or `snowmobile` group) read by leaderboards, Mayors, `getActivitySegments`' fastest and rank, and the Trail page's leaders. Verify AppView tests cover every `segments/segment-leaderboards` scenario under "Snowmobile efforts are never ranked", and that snowmobile activities pair in group activities by their group.

## 5. Clients

- [x] 5.1 Add the groups' labels and glyphs (`LabelText`, `AppIcon` over Material `snowmobile`, `sledding`, `snowshoeing` and their SF Symbols), the piste scale for `sled` in `TrailScales`, the kicker's "Snowshoe route", the Trail details' Use row, "Winter only" for a row whose served seasons are winter alone, and "Snowmobile rides aren't ranked." as `AppText`s in the `-api` texts, then `generateIosResources`. Verify `SharedTextNamesTest` and the segment `-ui` text-name tests pass, and unit tests cover `TrailRating` for a sled run and the Winter only rule.
- [x] 5.2 Browse: relabel `BrowseSport.SNOW` to "Snow" with `sled` among its groups, add `SnowKind.SLED` and `BrowseSport.SNOWMOBILE`, name the second chip "Snow type", and end winter-only rows with the snowflake and "Winter only" in the line's colour. Add samples (a valley with Corridor 7, Beaver Creek Trail and Moose Meadow; Snow with a sled run). Verify presenter and UI tests cover each `segments/segment-browse` scenario this change adds or modifies, and update the screenshot references after looking at them.
- [x] 5.3 Segment and Trail pages: no boards row on `snowmobile` and `sled` segments, the snowmobile efforts part with its line, no efforts part or time goal on a sled run, the snowshoe kicker and Use row. Add samples for each. Verify UI tests cover the `segments/segment-page`, `segments/path-page` and `segments/trail-attributes` display scenarios, and update the screenshot references after looking at them.
- [x] 5.4 iOS: draw the same natively in `SegmentBrowseView` (the Sport menu's Snow and Snowmobile, the Snow type chip, Winter only rows), `PathPage` (kicker, Use row) and `SegmentPage` (no boards row, the unranked line, no sled efforts), from the Kotlin texts and getters only. Verify the iOS build passes and new snapshots for each sample, light and dark, are recorded and looked at on the iOS 26.0 simulator.

## 6. Finish

- [x] 6.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's Winter round and the sketch, on Compose captures and iOS snapshots, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [x] 6.2 Update DESIGN.md with anything new the build added (the Winter only row suffix, the Snow type chip, the unranked efforts line), and move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
- [x] 6.3 Run `./gradlew check`. Verify it passes.
- [ ] 6.4 On the local stack (`scripts/dev.sh --seed alice`), publish the synthetic extract from 3.4 and import a snowmobile and a snowshoe activity for alice over it. Check browse's chips and rows, the Trail pages of the corridor, Beaver Creek Trail and Moose Meadow, and the snowmobile segment page (alice's rides, no rank or boards), in the Android or desktop app and on iOS. Record the result here.

## Workflow follow-up

- A sledding activity type, so sled runs gain efforts and boards.
- Agency datasets' snowmobile and snowshoe uses (Forest Service managed uses, BLM modes, UGRC), once the OSM rules have run on a preset.
- Re-run the segment import for presets with winter trails and publish.
