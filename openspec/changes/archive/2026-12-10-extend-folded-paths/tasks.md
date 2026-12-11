# Tasks

## 1. Credits in the lexicon

- [x] 1.1 Following `lexicon-change`, add `credits` (at most 64 `#credit`: `pieces` of at least one integer position, `source`, `license`, optional `attribution`, bounded as the record's own) to `lexicons/app/activitytracker/feed/path.json`, and `credits` (array of `app.activitytracker.feed.path#credit`) to `feed/defs.json#pathView`. Name the def `PathCredit` in `lexicon-overrides.json` and run `:core-lexicon:generateLexiconDetektTypes`. Done when `lintLexicons`, `:core-lexicon:jvmTest` (`LexiconMirrorTest`) and `checkGeneratedLexiconTypes` pass.

## 2. Stretches in the importer

- [x] 2.1 Tests first in `:server-segment-importer:test`, from the `path-import` scenarios: name fold at 65% gains its stretch with an agency credit and lists the stretch's candidates; a stretch along another OSM path isn't taken; an almost fully followed trail is unchanged (under 50 m); same-source stretch has no credit; two agency trails along one stretch give it once, from the lower id; over 64 pieces keeps the longest and prints the path. Done when they fail only for want of the stretches.
- [x] 2.2 Add `PathEntry.credits` and `PathStretches.extended`, and extend each root path in `TrailPaths.folded` with its dropped paths' stretches, its length and its credits, before `withAbsorbed` and `onItsLine`. Done when 2.1 and the existing fold, section and member tests pass.
- [x] 2.3 In `PublishPaths.kt`, write `credits` (left out when empty) and rewrite a path whose credits changed. Done when a test for "Credits refreshed" passes.

## 3. Credits in the AppView

- [x] 3.1 Tests first in `:server-appview:test`: credits indexed and served in `pathView`; a credit naming a piece the path lacks dropped alone; two credits naming one piece keep only the first; a rewrite replaces them; a record without credits serves none. Done when they fail only for want of the column.
- [x] 3.2 Add V111 (a nullable `credits TEXT` on `paths`), the `Paths` column, validation and storage in `upsertPath`, and `credits` in `pathViews`. Done when 3.1, `MigrationVersionsTest` and the existing path tests pass.

## 4. Credits on the Trail page

- [x] 4.1 Add `otherCredits` to `PathContent`, built in `PathPresenter.contentOf` from `path.credits` without the path's own credit or repeats. Done when presenter tests for one agency credit and two credits from one source pass.
- [x] 4.2 Draw `otherCredits` after the path's own credit in the Compose Trail page and in `iosApp/iosApp/Screens/PathPage.swift`. Add a sample path with an agency credit to `:app-fixtures`. Done when the Trail page's UI test shows both credits, `updateDebugScreenshotTestDefaultTestSuite` has refreshed the affected references, and the iOS app builds.

## 5. Verification

- [x] 5.1 `./gradlew check` passes (gradle-runner).
- [x] 5.2 Against the local stack, when the shared AppView is free, rerun `extract` and `publish-paths` for us-utah and recount importer run segments on no path. Done when Beck Hollow Trail's view lists the Forest Service's credit, its stretch's segments lie on it, and the loose count is recorded here against 1,000.
  - Result (2026-12-10): extract gave 683 trail paths stretches, 1,775 credited pieces in all; one path ran out of room for its stretches and
    kept its longest. `publish-paths` refreshed those 683. Once indexed, importer run segments on no path fell from 1,000 to 340. Of the 340,
    98 are candidates of this extract (94 agency, 4 OSM) and 242 were published from older extracts and are no longer candidates.
    Beck Hollow Trail credits piece 1 to the USDA Forest Service and pieces 2 and 3 to UGRC and WFRC.
