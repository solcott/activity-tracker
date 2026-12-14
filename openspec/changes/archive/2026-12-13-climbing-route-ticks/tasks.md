# Tasks

## 1. Before starting

- [x] 1.1 Read the surface brief (`.impeccable/surfaces/lcott-activitytracker-app-site-routeui-kt-198c0a2c.md`), the sketch `.impeccable/mocks/decision/climbing-route-ticks-details.html` (working material; ask the parent session for it if it isn't in the worktree) and design.md. Merge `main` into the branch, note the next free Flyway version (after V122 and any water-spots or lap-tracks claim), and record it in the shared notes. Confirm OSM's `climbing=route|route_bottom`, `climbing:grade:*`, `climbing:length` and `climbing:pitches` keys against the wiki's climbing scheme and correct design.md if any differs. Verify the brief, design.md and the specs agree.

## 2. Lexicons and shared models

- [x] 2.1 Following the `lexicon-change` skill:
  - add `feed.route`;
  - add `aid`, `ice` and `mixed` to `feed.defs#climbingStyle`;
  - add `feed.activity#tick` with the open enum `tickResult`, and `ticks` on `feed.activity` and `feed.activityDetails`;
  - add `ticks` to `actor.activityDefaults#details`;
  - add `#routeView`, `#routeViewBasic`, `#tickView`, `#routeConsensus`, `#ascentView` and `#pyramid`, `activityView.ticks` and `tickSummary`, and `siteView.activeRoutes`;
  - add the queries `feed.getRoute`, `getCragRoutes`, `searchRoutes`, `checkRoute`, `getRouteAscents` and `getPyramid`, and `importer.checkRoutes`.

  Verify `./gradlew lintLexicons` passes.
- [x] 2.2 Regenerate the generated namespaces. Add `DetailCategory.TICKS` (in `all`, `DetailVisibilities` get/of, its `SUMMARY_FIELDS` entry, default at the activity's tier), `TickResult.isSend`, and `GradeScale` (every system's scale, `index` and `step`). Verify `:core-lexicon:jvmTest` passes: `LexiconMirrorTest`, `DetailCategoryTest` (ticks split to the Ticks tier and merge back), `DetailCategoryLexiconTest`, a new `GradeScaleTest` (each system's order and written forms, unknown strings, stepping at the ends), and serialization tests for a route, a tick list and an unknown result.
- [x] 2.3 Add routes, ticks, the Ticks tier rule and every derived view (ascents, consensus floor, first send, pyramid, statuses) to `.agents/rules/privacy-model.md`, then run the `lexicon-auditor` agent over every changed NSID. Verify it reports no mismatch and `scripts/check-agent-sync.sh` passes.

## 3. Importer

- [x] 3.1 Add `OsmData.routes()` after `crags()`: named route and route-bottom nodes, ways and relation members, assigned to their crag relation or boulder field, else the nearest crag whose radius holds them; orphans counted in the report. Verify `ExtractSitesTest` covers every import scenario in `climbing/route-records`: route bottom inside a crag, orphan route, problem in a boulder field.
- [x] 3.2 Read grade (crag's system first), style, length and pitches. Publish routes after their crags with rkey `osm-<type>-<id>` through `importer.checkRoutes`, updating in place and republishing a crag's routes when the crag's CID changes. Verify tests for grade in the crag's system, a re-import, and `PublishSitesTest` with route entries.
- [x] 3.3 Update the `segment-import` skill: the route rules, orphan counts and a per-region check. Verify `scripts/check-agent-sync.sh` passes.

## 4. AppView: routes

- [x] 4.1 Add the migration (the version from 1.1): `routes` and `route_ticks` with their indexes (`route_ticks(route_uri, visibility)`, `(route_uri, author_did)`, `(author_did, is_send)`). Index `feed.route` from repos only, with validity, normalized names, `grade_index`, the 20-per-day limit (importer exempt) and duplicate detection, and drop routes from spaces. Verify `MigrationVersionsTest` and indexer tests for each scenario in `climbing/route-records`: imported route, route in a space, route under a dive site, crag deleted, ice route, unknown grade string, same route added twice, same name at another crag, twenty-first route.
- [x] 4.2 Add the route status pass beside the sites': importer routes active, proposed to active at 2 distinct tickers (every tier), archived at 180 days, and duplicates re-checked when their original goes. Verify tests: second climber (Only me) activates it, never ticked by anyone else archives it, and a duplicate becomes proposed when its original is deleted.
- [x] 4.3 Serve `getRoute`, `getCragRoutes` (grade order, style counts, proposed routes only to their author and tickers), `searchRoutes`, `checkRoute` (signed-in only) and `siteView.activeRoutes`. Verify route tests: Left Flank's routes in order, search across crags, another climber's search hiding a proposed route, a check of an existing name, signed-out refused on `checkRoute`.

## 5. AppView: ticks and derived views

- [x] 5.1 Index ticks per origin into `route_ticks` (record and details origins at their tiers, outdoor Climb only, no recordings or combined members), re-tiered through `HeldRows`, and drop them with their origin. Verify indexer tests: public climb with Followers ticks (row at `followers` from the details origin), indoor climb ignored, Ticks narrowed then widened, tick naming a route indexed later, activity deleted.
- [x] 5.2 Serve `activityView.ticks` on `getActivity` (route basics, `firstSend` from the rows the viewer may see) and `tickSummary` on timelines, only at the Ticks tier. Verify tests: stranger with Followers ticks gets none, new send, earlier send hidden, blocked climber.
- [x] 5.3 Add `api/RouteViews.kt`: ascents (newest first, sends first within a day, leaderboard-hidden athletes out except the viewer's own, duplicates resolved), the Ascents and Climbers figures, the consensus (latest per climber, 3-climber floor), and `getPyramid` (first send per route, systems apart, unindexed grades out). Verify tests for each scenario: own ascent pinned first, hidden from leaderboards, private ticks not counted, twelve climbers, latest tick counts, too few climbers, follower's pyramid without an Only me send, signed-out viewer seeing only Public ticks.
- [x] 5.4 Add the route and tick rules to `.agents/rules/appview.md`'s privacy inventory and `appview-visibility.md` where tiers are listed. Verify `:server-appview:test` passes.

## 6. Apps: data, texts and shared pieces

- [x] 6.1 Add `RouteRepository` in `:core-data-sites` (get, crag routes, search, check, publish through the outbox, ascents, pyramid), and carry ticks through `ActivityRepository`'s edit so `ActivityLayout` places them by Ticks' tier. Verify data tests: ticks saved at the activity's tier, at a narrower tier, moved on a Ticks change (written before removed), queued offline; a route published through the outbox once on a double tap.
- [x] 6.2 Add the strings (results and their meanings, styles, Routes, Hardest send, New, Ascents, Climbers, the Grade card lines, the pyramid's figures and "Easier", the strip and form labels, the Ticks category and its help) and build them in the texts (`RoutePageTexts`, tick strip lines, kicker "Sport route · 25 m"). Verify the texts tests and `SharedTextNamesTest`.
- [x] 6.3 Add `GradeChip`, `ResultChip`, `RouteRow` and `PyramidChart` (with the `PyramidChart` model in `:app-common-api` `app.chart`) to `:app-common-ui`. Verify UI tests (send vs other outline, a dash for no grade, "Easier" folding at 8 grades, the chart's one-sentence description) and screenshots for each in light and dark.

## 7. Apps: screens (Compose)

- [x] 7.1 Scaffold `RouteScreen` and `CragRoutesScreen` in `feature/site` (with the `new-screen` skill) and their URLs in `:app-links`. Build the route page: place page with the crag's map, the sign (single grade tile, kicker, crag line opening the crag, Ascents and Climbers, Proposed badge), the Grade card as `mapSheetLead()`, the Ascents card (rank rows without ranks, the viewer pinned in the "you" tint). Add `RouteSamples` (route, proposed, no consensus, boulder problem). Verify presenter tests, `ContentLoadingConformanceTest`, UI tests and screenshots (light and dark).
- [x] 7.2 Add the crag page's Routes card after Your visits (grade bands, first 8, "All N routes", style chips only with two styles) and the Crag routes page with search; the sign's Routes figure from `activeRoutes`. Verify `SitePresenterTest`, UI tests for one style and no routes, and the crag screenshots updated.
- [x] 7.3 Add `CreateRouteScreen` (strips, duplicate check, publish bar) returning the route to Edit activity. Verify presenter tests: missing route published and ticked, duplicate offered with Publish unavailable; a screenshot.
- [x] 7.4 Add the Routes strip under Crag in Edit activity (outdoor Climb and Bouldering only), Add route (crag's routes, search, Add a missing route) and the tick sheet (`AppSheetHeader`, result choice list with More…, boulder results, Felt like stepper, note, Remove). Save names "Routes"; Who sees it offers Ticks once there are ticks. Verify `EditActivityPresenterTest` (add, edit, remove, boulder results, ungraded route without stepper, save names the change), a UI test that an indoor climb has no strip, and screenshots of the strip and the sheet.
- [x] 7.5 Add the activity page's Routes card after the Crag card (figures, rows hardest first, the owner's Ticks audience mark) and the feed card's Hardest figure from `tickSummary`. Verify `ActivityDetailUiTest` (Map narrower than Ticks shows Routes without Crag; Ticks hidden shows none), feed card tests and screenshots.
- [x] 7.6 Scaffold `ClimbingPyramidScreen` in `feature/profile` and add the profile's Climbing card after Goals. Verify presenter tests (Routes and Boulders chips only with sends, period switch, tapping a grade, several systems), profile tests (no card without visible sends) and screenshots.

## 8. iOS

- [x] 8.1 Run `generateIosResources` and export what Swift needs. Then draw:
  - `GradeChip`, `ResultChip` and `PyramidChartView` in `Design/`;
  - `RoutePage` (back button naming the crag), `CragRoutesView` and `CreateRouteView`;
  - the crag's Routes card on `SitePage`;
  - the Routes strip and the tick sheet (toolbar actions, inline picker, stepper) in `ActivityForm.swift` and `EditActivityView`;
  - the Routes card in `ActivityPageCards.swift`, and the Climbing card and `ClimbingPyramidView` from `ProfilePage.swift`.

  Verify the simulator `xcodebuild`, the Swift stub check, the Swift tests, and new snapshots (route, proposed route, crag routes, tick strip, tick sheet, Routes card, pyramid, Climbing card), light and dark.

## 9. Finish

- [x] 9.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief and the sketch, on Compose captures and iOS snapshots, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has its Finish review.
- [x] 9.2 Add to DESIGN.md: the grade chip, the result chip, the route sign and Grade card under Place page, the pyramid chart beside the period bars, the Routes strip and tick sheet under Activity form, and the sidecar. List `RouteScreen`, `CragRoutesScreen`, `CreateRouteScreen` and `ClimbingPyramidScreen` in `.impeccable/redesign-status.md` and move the change's row to done. Verify `impeccable context` shows the new components.
- [x] 9.3 Run `./gradlew check`. Verify it passes.

  Result (Dec 13, 2026): every task passes (about 11,600 tests) but `:feature-goals-presenter`'s `NewClubGoalPresenterTest.withNoSessionAsTheClubSavingOffersSignInAndWritesNothing`, which this change doesn't touch and which passed and failed on two back-to-back reruns with no change between them (a Turbine 10 s timeout): a flaky test, left for a fix of its own.
- [x] 9.4 On the local stack (`scripts/dev.sh --seed alice`, plus a second and third account), extract and publish a small synthetic extract with a crag holding route nodes (two styles, one ungraded, one in a second system) and an orphan route. Then:
  - as alice, tick three routes on a climb with Ticks at Followers and add a missing route;
  - as bob (a follower), tick the added route so it becomes active, and as carol (not a follower), open the routes.

  Check the route page, consensus floor, ascents, crag Routes card, tick editor, activity Routes card, feed card, Climbing card and pyramid in a Compose app and on iOS, and that carol sees none of alice's ticks. Record the result here. Restore any shared AppView exactly as found, as the earlier changes' 8.4 notes describe.

  Result (Dec 13, 2026). The branch's AppView ran on :8081 against a clone of the local database (`appview_ticks`), twice; each time the shared AppView was restored exactly, and its database never saw V126. The clone is dropped.
  - Extract: `extract-sites` made Tick Test Wall (way, sport and trad, 5.9–5.11c, granite) from a synthetic OSM file and kept 7 routes under it: a 2-pitch trad 5.9, a French 6b, an ungraded route, and one tagged both YDS and French, published as YDS 5.10b. It left out the 1 orphan route under no crag. `publish-sites` published the crag and its 7 routes, and a re-run left all 7 unchanged (`importer.checkRoutes`). `getCragRoutes` lists them easiest first, then the 6b, then the ungraded one, with 6 sport and 1 trad.
  - Ticks: alice's Public climb at the crag carries Ticks at Followers in her followers space: a Redpoint felt 5.11b with a note, a Flash, an Onsight, and an Onsight of a route she added (trad 5.10c). bob, a follower, ticked her route and the 5.11c; carol, not a follower, ticked the 5.11c publicly. The added route turned active at the hourly status pass once two athletes had ticked it.
  - Served, as each viewer and signed out: alice and bob get her 4 ticks (all first sends, hardest 5.11c), the 5.11c's 3 ascents and its consensus, and her pyramid (5.11c down to 5.10a). carol and signed-out viewers get none of her ticks: no Routes data or tick summary, ascents and counts without her, no consensus (2 climbers), an empty pyramid; her added route showed carol bob's ascent alone.
  - Apps, web (Compose, at phone width) and iOS, signed in as alice: the feed card's Hardest 5.11c and Routes, the activity's Routes card (results, felt grade, note, first sends), Edit's Routes strip, tick sheet and add-route picker, the route page (Grade card with consensus, Ascents with result chips), the crag's sign (8 routes), Routes card and Crag routes page with its filters, the profile's Climbing card and the pyramid. On web as carol: no Routes card or Hardest on alice's climb, the 5.11c with 2 ascents and no consensus, no Climbing card on her profile.
  - Fixed: a saved tick change didn't show on the athlete's own activity page and feed card until the AppView indexed it (spec: shown at once). The edit's ticks are now laid over the view until the AppView serves them (b5e7c17b), rechecked on iOS adding and removing a tick. A new send's "first send" mark waits for the AppView, which alone can tell.
  - Left on the local PDS: importer.test's Tick Test Wall and its 7 routes, alice's added route and climb, and bob's and carol's climbs.

## Workflow follow-up

- Operator merges of route duplicates on the admin site.
- Free-text ticks on indoor climbs with `indoor-venues`.
- Grade conversion between systems for pyramids.
- The Ascents line's attempt count ("2nd go") from the sketch, once the AppView serves how many goes a send took.
