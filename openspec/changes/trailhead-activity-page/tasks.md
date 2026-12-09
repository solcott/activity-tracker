# Tasks

## 0. Before building

- [ ] 0.1 Wait until the "Code review, reuse audit, and CI fixes" session has committed its edits to `ActivityDetailScreen.kt`, `ActivityDetailUi.kt`, `ActivityCard.kt`, `CardActions.kt` and the place pages' layout. Then bring this worktree up to main. Verify that `git status` in the main checkout shows none of those files modified, and that this branch contains main

## 1. The panel's lines in Kotlin

- [ ] 1.1 Add `ActivityLogbook` and `LogbookStory` to `feature/detail/api`, built by `ActivityPageTexts.logbook(page)`: the kicker (sport icon token, sport label, `StartText`), visibility, title, author name and DID, device line, `page.hero`, and the story items (PRs from efforts whose `best` is true, distinct segments with efforts, partners as "with Bob" or "with Bob and N others"), each story item with the `PageJump` key it opens. Add the strings to `strings.xml` and the names to `SharedTextNamesTest` or the feature's names test. Verify with `ActivityLogbookTest` in `feature/detail/api` matching the spec's scenarios (a ride with PRs and a partner, a solo run with no story, followers-only kicker), run by `:feature-detail-api:jvmTest`
- [ ] 1.2 Add a jump key for Together with and for segment efforts if `ActivityPageTexts.jumps` lacks one, and give each `PageJump` its place ("Section N of M") as an `AppText` for the section bar. Verify with tests in the same module that the place follows the jumps' order

## 2. The panel on Compose

- [ ] 2.1 Add `LogbookPanel` to `feature/detail/ui`:
  - the 5dp ink top rule inside the card's shape;
  - the kicker with the visibility badge;
  - the title as a heading;
  - the author line with a quiet highlight, not violet;
  - the head's other lines;
  - the ruled figures grid (one large row at three figures or fewer; two columns from font scale 1.5);
  - the dashed story foot, each item a button that scrolls to its section.

  Verify with `LogbookPanelUiTest` (author opens the profile, a story item scrolls, no story line when empty, the title has the heading role)
- [ ] 2.2 Lay the panel into `ColumnPage` and `PanedPage` in place of `Header`'s identity lines and `HeroCard`, keeping recordings, members, the combine banner, errors and notices right after the panel; medium width puts the mosaic beside the panel. Verify with `ActivityDetailUiTest` cases for each width's order and the combined-activity owner
- [ ] 2.3 Pass `rememberHeadlineGone` for the panel's title to `AppTopBar(titleShown)`, with the sport icon in the shown title. Verify with a UI test that the title appears only once the panel's title scrolls out

## 3. The section bar on Compose

- [ ] 3.1 Add `SectionBar` to `feature/detail/ui`: the place over the section's name, a Sections button opening `AppMenu` with the jumps, the current one checked, and a hairline once content is under it. Replace `StickyJumps`' chips on the page (shown once the panel has scrolled away) and `SectionChips` on All data (shown from the top), and remove `SectionChips`. Verify with UI tests for choosing Laps on the page and for All data opened at the laps
- [ ] 3.2 Update `ActivityDetailSamples` (and the import preview's samples if it draws the panel) so a sample shows a story with PRs, segments and a partner. Look at the activity page's, All data's and the import preview's Android references, then re-record them. Verify that `:androidApp:testDebugScreenshotTestDefaultTestSuite` passes

## 4. iOS

- [ ] 4.1 Add `LogbookPanelView` to `iosApp/iosApp/Screens`, drawing `ActivityLogbook` as the Compose panel does with system styles (title2 title, `.secondary` kicker, the grid going to two columns from `.accessibility1`), and lay it into `ActivityPage`'s list and side pane in place of `ActivityHeader`'s identity lines and the hero. Verify with the iOS build
- [ ] 4.2 Use `headlineTitle(_:headlineBottom:)` for the panel's title on `ActivityPage`. Verify with a snapshot of the page scrolled past the panel
- [ ] 4.3 Replace `SectionChips` with a `SectionBar` (a `Menu` of the jumps) on `ActivityPage` and `ActivityDataView`. Verify with the iOS build, and with `ActivityPage` and `ActivityDataView` snapshots re-recorded on the iOS 26.0 simulator and compared on a second run, light and dark, after looking at them

## 5. Docs and checks

- [ ] 5.1 Update DESIGN.md:
  - add a "Logbook panel" component next to Place sign, and say it never takes the sign's colours;
  - add a "Section bar" pattern under "A page's views", ruling out chips for jumps;
  - update the activity page lines in Card pages, Media mosaic and Stat Block.

  Update the surface brief's direction contract if the build departs from it. Verify by reading the sections against the built page
- [ ] 5.2 Update the `compose-screens.md` rule's description of `ActivityPage` and section chips where it names them. Run `scripts/check-agent-sync.sh`. Verify that it passes
- [ ] 5.3 Run `./gradlew check` and the iOS snapshot suites for the activity page. Verify that both pass
- [ ] 5.4 Run the finish review against the surface brief's direction contract, `logbook.html`, and phone and wide screenshots on both platforms. Apply its material fixes. Verify with its verdict

## Workflow follow-up

- Archive the change once the user has reviewed the built page.
