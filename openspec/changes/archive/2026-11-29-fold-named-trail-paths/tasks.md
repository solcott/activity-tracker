# Tasks

## 1. Name agreement

- [x] 1.1 Add a name-agreement helper in the importer: lowercase, drop diacritics, apostrophes and bracketed text, turn punctuation and hyphens into spaces, drop the region's generic words wherever they stand, then test word containment, requiring the shorter name to keep at least one word
- [x] 1.2 Unit tests from the design's table: Spring Hollow, Rattle Off / Rattle Off DH, Jacob's Ladder … Foot Path (Forest Service) / Jacobs Ladder, Little Valley C / C-Line, Mercer Hollow (North), Limelight vs the section "Limelight"; Sadler / Saddler and Oak Hollow / Bonneville Shoreline don't agree; a region with no generic-word list

## 2. Folding on names

- [x] 2.1 In `Paths.folded`, fold an agency trail path into an OSM trail path whose name or one of whose family's section names agrees, when at least 60% (`NAMED_SHARE`) and at least 150 m (`NAMED_MIN_METERS`) of it follow that path by the existing overlap test. The 90% geometric fold wins, then the agreeing path followed furthest
- [x] 2.2 Print each fold made on names (both names, share, metres) during `extract`
- [x] 2.3 Tests: same name, longer name, section agreement (Limelight into Rush), short spur kept (Red Rock Access), parallel trail kept (Creek View Foot Path), the 90% fold preferred, sports, features and media carried as for a 90% fold

## 3. Sections

- [x] 3.1 After folding, list an absorbed agency path's kept candidates: outside any section when its name agrees with the OSM path's, else in the first section whose name it agrees with, else outside any section; never in two sections
- [x] 3.2 Tests: Limelight's candidates join Rush's "Limelight" section; Draper Rush Trail's candidates stay outside sections; record limits still hold

## 4. AppView membership

- [x] 4.1 In `PathIndex`, when both records are the importer's, an importer segment with features all named by an importer path, open to its sport, lies on that path at the ordinary quarter-length/1 km share. Other paths keep the 90% rule
- [x] 4.2 Recompute membership when a path's or segment's features change; check that the feature lookup by record has an index, adding a migration only if it doesn't
- [x] 4.3 Tests (H2): the Gas Line segment at 89% joins Rush by features; a feature the path only touches doesn't pull a segment in; riders' segments and featureless imported segments are unchanged; a sport the path isn't open to is refused

## 5. Verify

- [x] 5.1 Re-run `extract` for `us-utah` and check the printed name folds against the design's table: Limelight, Spring Hollow, Mercer Hollow, Steep Mountain, Potato Hill, Rattle Off and Jacob's Ladder fold; Red Rock Access, Creek View Foot Path and Sadler don't. Note any unexpected fold
- [x] 5.2 `publish-paths` against the local stack: Trails & roads lists Rush Trail once, with the Limelight section and the Gas Line segment on it, and no separate Limelight Trail
- [x] 5.3 `:server-segment-importer:test`, `:server-appview:test` and a full `check` pass
