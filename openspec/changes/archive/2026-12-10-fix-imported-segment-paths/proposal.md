## Why

About 2,900 of the segment importer's live segments lie on no path, so they show in trail search as loose segments beside the trail they
were cut from: "Peacemaker: Hidden Meadows → Longview" is listed apart from Peacemaker Trail. Draper's Peacemaker line, which the segment
was cut from, runs 120 m past the end of OSM's Peacemaker Trail line (into tread OSM names Hidden Meadows Foot Path) before reaching the
junction. So the segment follows Peacemaker Trail for only about 80% of its length, failing the 90% rule. It also names a state feature
along those 120 m that the path doesn't name, failing the features rule. Both rules guess membership from geometry and features, and both
break wherever an agency line and the path's line differ near a junction. Yet the importer already knows which candidates it cut from the
trail it folded into the path.

## What Changes

- An imported segment's features no longer have to all be on the path: a feature named instead by another path near the segment that it
  also follows is excused, so a segment's junction ends along a neighbouring trail don't keep it off its own trail.
- A path record names its member segments: the importer's segments listed in its sections, as today, plus a new list of those outside any
  section. An imported segment a path names lies on it when it follows the path for a quarter of its length or 1 km, whichever is shorter,
  however far its ends run past the path's line.
- The importer fills that list with every kept candidate on the path: its own family's candidates and those of agency paths folded into
  it, whose names agree with the path's own name or with neither of its names. Today those candidates are listed nowhere.
- Each importer segment's paths are worked out again once the new rules are deployed, and the importer's paths are republished.
- Not in scope: imported segments whose stretch no path's line reaches (about 540, such as Porter Rockwell (South)), and agency segments
  that name no features at all (about 760). The member list may cover many of the latter.

## Capabilities

### New Capabilities

### Modified Capabilities
- `segments/segment-paths`: an imported segment also lies on an imported path that names it, and its features rule excuses features of
  other paths it follows.
- `segments/path-import`: a trail path lists its kept candidates outside any section, and `publish-paths` writes them on the record.

## Impact

- Lexicon: `app.activitytracker.feed.path` gains `segments` (record keys of the importer's segments outside any section), mirrored in
  `core/lexicon` (generated for `feed`) and checked by `LexiconMirrorTest`.
- `server/appview`: `index/PathsNear.kt` (the features rule and the member rule), `index/PathIndex.kt` (index the member list, repath
  members when a path's members change), a new table for path members or a reuse of `path_section_segments`, its Flyway migration, and a
  one-off repath of every imported segment.
- `server/segment-importer`: `Paths.kt` and `PathFolds.kt` (fill the member list), `PublishPaths.kt` (write it, list only published
  segments, rewrite a path when it changes).
- Operations: republish paths for every imported region.
- No client change: segment and path views keep their shape.
