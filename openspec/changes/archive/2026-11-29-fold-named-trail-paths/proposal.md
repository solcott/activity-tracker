## Why

A trail that both OSM and a mapped dataset carry often reaches Trails & roads twice. The importer folds an agency path into an OSM path only when 90% of its length follows it. In Draper, Limelight follows OSM's Rush path for 89%: OSM maps it as the "Limelight" section of Rush, so it should be part of Rush. Spring Hollow, Mercer Hollow, Steep Mountain, Potato Hill, Peak View, Rattle Off, Cherry Canyon, Maple Hollow Downhill, Jacob's Ladder and Little Valley C also stay as second paths, beside an OSM path with the same or a longer name. Separately, a segment cut from a trail the importer did fold can still be left on no path. "Rush: Gas Line (Bike Trail) ↔ Canyon Hollow" was cut from Draper's Rush Trail, but only about 90% of its line lies within 5 m of the OSM Rush line. That is the edge of what an imported segment needs to lie on a path, so it shows on its own.

## What Changes

- **Fold on names as well:** extract also folds an agency trail path into an OSM trail path when:
  - their names agree: once both are normalised, every word of one name is in the other, or in one of the OSM path's section names;
  - at least 60% of the agency path follows that OSM path;
  - and that followed stretch is at least 150 m.

  Geometry alone still needs 90%. Each fold made on names is printed, with its share, so it can be checked.
- **Absorbed trails become sections:** an agency path folded into an OSM path whose section it names (Draper's Limelight into Rush's "Limelight") puts its candidates in that section. One folded into the path's own name (Draper's Rush Trail into Rush Trail) puts them on the path outside any section, as the parent trail's are today.
- **Imported segments lie on their source path:** a segment in the importer's repo also lies on a path from the importer's repo when every mapped feature it names (`features`) is among the path's, it lies along the path at least as far as any segment must, and the path is open to its sport. Its 90% share no longer has to be met to the metre.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `segments/path-import`: an agency trail path is also folded into an OSM path whose name agrees, at a lower share with a length floor; a folded path's candidates join the section it names.
- `segments/segment-paths`: an imported segment also lies on an imported path that names all of its mapped features.

## Impact

- **Importer** (`server/segment-importer`):
  - `Paths.folded` and `covering` gain the name-aware test.
  - A name-agreement helper reuses `GenericWords`.
  - Sections in `Paths.kt` take in the candidates of absorbed paths.
  - Extract output prints the name folds.
  - Tests use Draper and OSM fixtures.
- **AppView** (`server/appview`): `PathIndex` path membership adds the feature test, alongside `PathOverlap`, for importer segments and paths. It uses the feature rows `official-trail-status` already indexes (`replaceRecordFeatures`). No migration is needed unless the lookup needs an index.
- **Records:** no lexicon change. `feed.path#sections`, `feed.path#features` and `feed.segment#features` already carry what's needed.
- **Data:** re-running `us-utah` extract and `publish-paths` drops the folded Draper paths. `publish-paths` already deletes a path once no region lists it.
