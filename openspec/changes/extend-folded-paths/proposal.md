## Why

When the segment importer folds an agency trail into an OSM path, it writes only the OSM path and drops the agency path. A name fold needs
only 60% of the agency trail to follow the OSM path, so as much as 40% of it can be left with no path line. The importer's segments there
then lie on no path, and trail search lists them as loose segments. Examples are Beck Hollow, folded at 65%, Ogden River Pkwy, and Comb
Ridge Road, whose stray segment lies 400 m from the OSM line.

After `fix-imported-segment-paths`, a local us-utah run still left 1,000 importer run segments on no path. 586 of them are candidates of the
current extract, and 378 of those are agency candidates of trails folded by name. Many of the other 204 agency candidates look like the
same case under a different name.

## What Changes

- When an agency path is folded into another path, by geometry or by name, the kept path's line gains the stretches of the agency path it
  doesn't follow, as extra pieces. Only stretches of 50 m or more are kept, at most what a path record holds. The kept path keeps its own
  name and id, and its length covers the new pieces. The importer's segments on those stretches then lie on the kept path's line, so the
  path lists them and the AppView puts them on it.
- `app.activitytracker.feed.path` gains `credits`: for line pieces from another source than the record's own, which pieces they are, with
  that source, licence and attribution. Pieces no credit lists keep the record's own source, licence and attribution, so records without
  `credits` read as before.
- The AppView indexes a path's credits and serves them in the path view as `credits`, dropping a credit whose pieces don't match the
  record's line.
- The Trail page credits each other source after the path's own, in the data credit that ends its sheet, on Android, desktop, web and iOS.
- Not in scope: the agency path's trail attributes on the new pieces (the kept path's attributes still come from its own ways), and
  segments published from older extracts that are no longer candidates (414 of the 1,000).

## Capabilities

### New Capabilities

### Modified Capabilities
- `segments/path-import`: a path that stands for a folded agency path gains the agency path's unfollowed stretches as pieces, credited to
  their source.
- `segments/segment-paths`: a path record may credit some of its pieces to other sources, and a path view serves those credits.
- `segments/path-page`: the Trail page's data credit names every source of the path's line.

## Impact

- Lexicon: `app.activitytracker.feed.path` gains `credits` and a `#credit` def. `app.activitytracker.feed.defs#pathView` gains `credits`.
  Both are in the generated `feed` namespace, so no hand-written Kotlin model changes; `LexiconMirrorTest` checks them.
- `server/segment-importer`: `Paths.kt` (`TrailPaths.folded`) and `PathFolds.kt` add the unfollowed stretches and their credits; `PathEntry`
  gains `credits`; `PublishPaths.kt` writes them and rewrites a path whose credits changed.
- `server/appview`: a Flyway migration adding the credits to `paths`, `index/PathIndex.kt` to store them, and `api/SegmentViews.kt` to serve
  them.
- Clients: `feature/segment` (`PathContent`, `PathPresenter`, the Trail page's Compose UI) and `iosApp/iosApp/Screens/PathPage.swift`, plus
  `:app-fixtures` samples and screenshot references.
- Data: the next import's `publish-paths` rewrites every path that gains pieces. The AppView then repaths their segments as it does for any
  line change.
