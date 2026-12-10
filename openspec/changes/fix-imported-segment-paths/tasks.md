## 1. Excused features in the AppView

- [x] 1.1 Tests first in `:server-appview:test`: the Peacemaker case (a 600 m imported segment naming three features, its first 120 m along a foot-only path naming the third, the rest along a path naming the first two) lies on the second path only. A feature no path it follows names still keeps it off. The existing feature scenarios still hold. Done when the new tests fail only for want of the rule.
- [x] 1.2 In `index/PathsNear.kt`, excuse a segment's feature when another nearby path names it and the overlap test credits the segment to that path for some stretch, whatever sport that path is open to. Require at least one feature on the path itself. Done when 1.1 and the existing path tests pass.

## 2. Path members in the lexicon and the AppView

- [x] 2.1 Add `segments` (record keys, at most 1,000) to `lexicons/app/activitytracker/feed/path.json`, following `lexicon-change`. Update the path and section descriptions that call membership "pure grouping". Done when `lintLexicons`, `:core-lexicon:generateLexiconModels` and `LexiconMirrorTest` pass.
- [x] 2.2 Add the path members table: path URI and segment URI, indexed by segment URI, with a portable Flyway migration at the next version. Fill it from sections and `segments` whenever a path is indexed, and drop it with the path. Done when `MigrationVersionsTest` and an indexer test (members replaced on rewrite, dropped on delete, kept for a key whose segment isn't indexed yet) pass.
- [x] 2.3 Tests first, from the spec's named-segment scenarios: named and followed for a quarter, named but 40 m of 2 km, named but closed to its sport, named in a section and served in it, segment indexed after its path. Done when they fail only for want of the rule.
- [x] 2.4 Put an imported segment on the paths naming it by the quarter rule among nearby paths. Give a newly indexed segment's lookup the paths that name it. When a path's member set changes, repath its old and new members. Done when 2.3 and the existing path, section and `getPath` tests pass.
- [x] 2.5 Add a one-off worker (`supervisor.oneOff`, beside `SEGMENT_GROUPS_BACKFILL`) that repaths every live importer segment in batches and logs progress. Done when a test of the worker turns a loose seeded segment into a member, and a run against the local AppView moves "Peacemaker: Hidden Meadows → Longview" (all six) onto Peacemaker Trail.
- [x] 2.6 Update `.agents/rules/appview.md` and the path membership notes in `CLAUDE.md` / `AGENTS.md`, if they describe the rules. Done when `scripts/check-agent-sync.sh` passes.

## 3. Importer lists members

- [x] 3.1 Tests first in `:server-segment-importer:test`: a plain trail lists its candidates outside sections. A sectioned trail lists none twice. Draper's Peacemaker folded into OSM Peacemaker Trail lists its six candidates outside sections. Rush into Rush lists "Rush: Gas Line (Bike Trail) → Canyon Hollow" there. Over 1,000 keeps the first 1,000 and prints the path. Done when they fail only for want of the list.
- [x] 3.2 Add `segments` to `PathEntry`, filled in `Paths.kt` / `PathFolds.kt` from the family's candidates on the path and absorbed members outside sections. Done when 3.1 passes.
- [x] 3.3 In `PublishPaths.kt`, write only published ids, omit the field when none is published, and rewrite a path whose list changed. Done when tests for "Unpublished member outside sections" and "Only segments outside sections changed" pass.
- [x] 3.4 List only candidates whose line lies on the path's own line by the AppView's ordinary test, after folding (`PathMemberLists.onItsLine`), so an agency trail folded in by name lists none of its candidates on the stretch the path doesn't follow. Found by 4.2: 550 of the loose segments were named by a path they barely touch. Done when a fold test with a piece off the path passes, and fails without the filter.

## 4. Integration

- [x] 4.1 `./gradlew check` passes (gradle-runner). Passed before the merge from main (10,387 tests); after it, and after 3.4, the importer (480), AppView (1,631), lexicon, detekt and ktfmt checks pass.
- [x] 4.2 Against the local stack, rerun `extract` and `publish-paths` for us-utah and rerun the loose-segment census. Done when the Peacemaker segments lie on Peacemaker Trail, trail search for "peacemaker" lists no loose segment, and the remaining loose count is recorded in the change, against 2,938 before.
  Result (2026-12-10, before 3.4): all 28 Peacemaker segments lie on Peacemaker Trail and none is loose. Loose importer run segments: 2,938 before, 2,032 after the feature rule (1.2), 1,000 after members (2.x) and the new extract. Of the 1,000, 793 were loose at the start (439 in the path-gap group, 257 A1, 53 A2, 24 A3, 20 A0) and 207 are newly loose: segments of agency trails the new extract folds into an OSM path by name although it follows only 60–89% of them, so the stretch it doesn't follow has no path. That folding is out of this change's scope (a follow-up). 3.4 changes which ids path records list, not the loose count.

## Workflow follow-up

- File the out-of-scope groups as their own follow-ups: imported segments no path's line reaches (about 540), and agency segments with no features (about 760).
- Archive the change once implemented and verified.
