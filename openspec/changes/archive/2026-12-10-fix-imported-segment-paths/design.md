## Context

See proposal.md for why. Today the AppView puts an imported segment on an imported path (`index/PathsNear.kt`) when it either follows the
path for 90% of its length (`PathOverlap.IMPORTED_SHARE`), or names only features the path also names and follows it for a quarter of its
length or 1 km. Both tests run among the paths near the segment, and the nearest path wins each stretch.

The importer (`Paths.kt`, `PathFolds.kt`) knows which kept candidates belong to each path: its own family's candidates whose ways are on it,
and, when an agency path is folded into an OSM path, the agency path's members (`PathFolds.membersOf`). Only candidates joining a named
section reach the record (`feed.path#sections`). An absorbed agency trail's candidates whose name agrees with the path's own name, or with
none of its names, are "on the path outside any section" in the spec but are written nowhere.

A survey of the local AppView's 2,938 loose importer segments found these groups. The overlap figures are estimated by a copy of the
AppView's overlap test.

| Group | Count | Shape |
|---|---|---|
| Follows a path that shares a feature; extra junction feature blocks it | 1,391 | e.g. Peacemaker: Hidden Meadows → Longview (77%) |
| Follows a path; names no features | 762 | about 77% overlap |
| Right at the 90% line | 165 | 90–94% by the estimate |
| Follows a path naming none of its features | 77 | often a different trail |
| No path reaches it | 543 | out of scope |

## Goals / Non-Goals

**Goals:**
- An imported segment lies on the path it was cut from, or the path that trail was folded into, whatever its junction ends do.
- A segment's membership stays derived. The importer's list says which path a segment belongs to, and the AppView still checks that the
  segment follows that path before placing it there.

**Non-Goals:**
- Changing paths' lines or features. A path's features also set its official status, so they must stay the ones its line follows.
- Athletes' segments: their quarter-length rule is unchanged.
- Segments no path's line reaches, and agency segments with no features. Those stay a separate follow-up.

## Decisions

### Members are sections plus one unsectioned list
`feed.path` gains `segments`: record keys of the importer's segments on the path outside any section, with the same limit as a section's
list (1,000). A path's members are the keys in its sections plus that list.
- *Alternative:* one complete member list beside sections. Rejected: it repeats every sectioned key in a record that already carries a
  long line, and gives the two lists a chance to disagree.

### A member follows its path at least as far as any segment must
An imported segment its path names lies on it when it follows the path for a quarter of its length or 1 km, as an athlete's segment must,
measured among the paths near it, and when the path is open to its sport. The importer's list says which path; the AppView's test confirms
that the segment and the path are actually near each other.
- *Alternative:* trust the list with no geometry. Rejected: a stale or wrong list could put a segment on a trail kilometres away, and the
  quarter test costs nothing extra here.

### A feature is excused by another path the segment follows
In the features rule, a feature the path doesn't name is excused when another path near the segment names it and the segment follows that
other path for any stretch the overlap test credits to it, whatever sport that path is open to. Peacemaker: `us-ut-ugrc:{c9b51423…}` is
named by Hidden Meadows Foot Path, along which the segment's first 120 m runs, so it is excused even though that path is foot-only.
- *Alternative:* trust the features from the segment's own dataset only (the source feature, `TC_133`). Rejected: the segment record
  doesn't say which dataset it was cut from without a lexicon change, and the member list covers the importer's knowledge anyway.
- *Alternative:* add the junction feature to Peacemaker Trail's features. Rejected: a closure of the Hidden Meadows junction stub would
  then mark Peacemaker Trail closed (`segments/official-trail-status`).

The features rule stays useful beside the member list, for segments the importer didn't list, such as those of agency paths that weren't
folded, and for paths published before the list existed.

### Storage
The AppView keeps every member (sectioned or not) in one table keyed by path and segment URI, with an index on segment URI. It is replaced
whenever the path is indexed and dropped with the path, as sections are. Members are stored by URI whether or not the segment is indexed
yet, so a segment indexed after its path still finds it. `path_section_segments` stays as it is, for the Trail page's sections.
- *Alternative:* read membership from `path_section_segments` plus a second table. Rejected: two lookups on every segment index, and the
  section table's non-null section name.

### Repathing
- A segment indexed or re-lined looks up the paths naming it, and those paths join its nearby candidates.
- A path whose member set changes repaths its old and new members, as a change of features repaths nearby segments today.
- A one-off worker (`supervisor.oneOff`, like `SEGMENT_GROUPS_BACKFILL`) repaths every live importer segment once after deploy, so the
  relaxed features rule applies to existing data. It runs in batches by segment cell, as the existing repath does.

### Importer
The paths file's `PathEntry` gains `segments`: each kept candidate on the path that no section lists. That means its own family's
candidates outside sections, and absorbed agency members whose name agrees with the path's own name or with neither of its names.
`publish-paths` keeps only published segments' keys, as it does for sections, and rewrites a path whose list changed.

## Risks / Trade-offs

- [A path with more than 1,000 unsectioned members] → keep the first 1,000 by sorted id and print the path, as sections do today. The rest
  can still lie on it by the 90% or features rules.
- [Excusing features lets a segment that crosses onto another trail lie on both] → it must still follow each path for a quarter of its
  length, and the nearest path still wins each stretch, so a junction clip can't put it on a trail it barely touches.
- [Repath of every imported segment (about 200,000 locally) loads the database] → batch it, run it once, and log progress, like the
  segment groups backfill.
- [Paths published before the list have none] → the relaxed features rule covers most of those until the importer republishes.

## Migration Plan

1. Deploy the AppView with the lexicon field, the members table (Flyway migration), the relaxed features rule, the member rule and the
   one-off repath. Loose segments in the features group join their paths once the repath runs.
2. Run `extract` and `publish-paths` for each imported region, so paths gain their member lists and their members join them.
3. Rollback: the new field is optional, so older AppViews ignore it. Reverting the AppView and rerunning the repath restores the old
   membership.

## Open Questions

- Whether the 1,000-key limit is ever reached on a real region. Check the longest Utah families when the importer change lands.
