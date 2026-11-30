## Context

`Paths.folded` drops each agency trail path that one OSM trail path covers. Covering means that, by `PathOverlap`'s test among the OSM paths near it, at least `PathOverlap.IMPORTED_SHARE` (0.9) of the agency path follows that OSM path. A second pass does the same between datasets, by preset order. The OSM path keeps its name, line and id, is opened to the agency path's sport groups, and takes its features and media.

The AppView puts a segment on a path by geometry alone (`PathIndex`, `PathOverlap.liesOn`). An importer segment needs 90% of its line within 5 m of the path, with the nearest path winning each stretch. Importer paths and segments both carry `features` (`<dataset>:<key>`), which the AppView already indexes for official status (`replaceRecordFeatures`).

The Draper numbers below were measured against the 28 November `us-utah` files: the Draper path, its share along the OSM path, and the OSM path's name.

```
0.89  Limelight Trail            Rush Trail (section "Limelight")
0.89  Rattle Off                 Rattle Off DH Trail
0.88  Spring Hollow Trail        Spring Hollow Trail
0.88  Mercer Hollow Trail (North) Mercer Hollow Trail
0.85  Steep Mountain Trail       Steep Mountain Trail
0.83  Potato Hill Trail          Potato Hill Trail
0.77  Jacob's Ladder Trail Foot Path (Forest Service)  Jacobs Ladder Trail
0.72  Red Rock Access Path       Red Rock Trail      (109 m: a spur, not the trail)
0.69  Little Valley C Trail (Intermediate)  Little Valley C-Line Trail
0.66  Peak View Trail            Peak View Trail
0.57  Sadler Trail               Saddler Trail
0.50  Creek View Foot Path       Creek View Trail    (a parallel foot path)
```

## Goals / Non-Goals

**Goals:**
- Fold the same trail named twice, including where one name is a longer form of the other.
- Put an absorbed trail's segments in the section OSM gives it.
- Stop an imported segment's path from depending on metres of line simplification.

**Non-Goals:**
- **Spelling variants:** "Sadler" and "Saddler" stay apart. A mapping-file override can come later if such cases matter.
- **Trail systems above paths:** grouping Corner Canyon as a whole is out of scope.
- **Dataset-to-dataset folding:** the second pass, between a preset's datasets, keeps its 90% geometric rule. Its names come from the same agencies' conventions and rarely differ.
- **Riders' segments:** a rider's segment still lies on paths by geometry alone.

## Decisions

### Names agree by word containment

Each name is normalised before comparing:
- lowercased, with diacritics removed
- text in brackets dropped
- apostrophes removed ("Jacob's" becomes "jacobs")
- other punctuation and hyphens turned into spaces ("C-Line" becomes "c line")
- every word the region's `GenericWords` lists as generic dropped, wherever it stands (trail, path, …)

Two names agree when every word of the shorter is among the words of the longer, and the shorter keeps at least one word. A region with no generic-word list compares words without dropping any.

The agency name is compared with the OSM path's name and with each section name of the OSM path's family. Limelight agrees with Rush through its "Limelight" section.

Alternatives considered:
- **Exact match after normalising:** this misses Rattle Off / Rattle Off DH, Cherry Canyon / Cherry Canyon Logging and Jacob's Ladder … Foot Path, which are the same trails.
- **Edit distance:** this catches Sadler/Saddler, but also merges distinct short names such as "Bear" and "Beer". Rejected.

### A lower share with a length floor

A fold made on names needs:
- at least 60% (`NAMED_SHARE`) of the agency path following the OSM path, by the same `PathOverlap` test and among the same nearby paths as the geometric fold;
- and that followed stretch to be at least 150 m (`NAMED_MIN_METERS`).

The share keeps a parallel trail of a similar name apart: Creek View Foot Path, at 0.50, stays its own path. The floor keeps a short spur apart: Red Rock Access Path follows only about 78 m. Rattle Off, the shortest real match at about 177 m followed, passes.

When both an OSM path that agrees by name and one that covers 90% by geometry exist, the geometric one wins. Among several that agree by name, the one followed furthest wins.

### Each name fold is printed

Extract prints one line per fold made on names: the agency path's name, the OSM path's, the share followed and the metres. A wrong merge then shows in the run's output, and the share and floor can be tuned from real regions.

### Sections take in absorbed candidates

At extract, an absorbed agency path's kept candidates are its own family's candidates: their `agencyFeatures` lie on the absorbed path. They go where the absorbed path's name agrees:
- **The OSM path's own name:** on the path outside any section, like the parent trail's spans.
- **Otherwise, a section's name:** that section, the first such by the order sections are listed in.
- **Neither (a 90% geometric fold between differently named trails):** outside any section, as today.

Sections are built after folding, so `publish-paths` writes them unchanged.

### Imported segments lie on the path that names their features

The AppView adds a second way for a segment to lie on a path. When both are the importer's records, the segment names at least one feature, every feature it names is among the path's, and the path is open to its sport, the segment lies on the path once it follows the path as far as any segment must (`PathOverlap.SHARE` / `MIN_METERS`) instead of 90%. Its other paths are still found by geometry.

The features say which trail the segment was cut from. The looser geometric floor stops a feature the path lists only at an end from pulling in a segment that runs elsewhere.

Membership is recomputed when a segment or path is indexed. It is also recomputed when a record's features change, even if its line didn't, and whenever a path that names any features is rewritten. That way, segments indexed before this rule catch up the next time `publish-paths` refreshes their path.

Segments published before they carried `features` need `refine` to write them.

Alternative considered: segment ids from the path's sections. Rejected because a path lists only named sections, and the main trail's segments would be left out.

## Risks / Trade-offs

- [Two distinct trails whose names nest, like "Red Rock" and "Red Rock Access", run together for more than 150 m] → Such a pair would merge. The printed folds make it visible; the share and floor are constants to tune.
- [A larger region has many more nested names, e.g. "Pipeline" inside "Pipeline Connector"] → The same guard applies. Run `us-utah` before and after, and check the printed folds before publishing.
- [The OSM path takes the agency path's features, so status, media and difficulty now show on the OSM trail] → That's the intended credit chain, the same as for today's 90% folds.
- [Published Draper paths disappear] → `publish-paths` already deletes a path once no region lists it. Riders lose nothing, since the segments move to the OSM path.

## Migration Plan

Re-run `scripts/segment-import.sh us-utah --all`, or `extract` then `publish-paths`. No AppView migration is needed if the feature lookup already has an index by record URI. Rollback means reverting the code and re-running.
