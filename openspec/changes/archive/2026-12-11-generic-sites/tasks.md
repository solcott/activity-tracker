# Tasks

## 1. Before starting

- [x] 1.1 Confirm `fix-imported-segment-paths` (session "Peacemaker Trail segment routing") has merged into `main` and merge `main` into this branch; verify `git log main` holds its `V109__path_members.sql` and its importer `Main.kt` and AppView `Tables.kt`, `JetstreamConsumer.kt`, `Application.kt` and `WorkerNames.kt` edits, then note the next free migration number in this file (merged and archived as `2026-12-10-fix-imported-segment-paths`; `main` ends at `V111__path_credits.sql`, so this change took **V112**; once `main` gained `V113__goal_met_marks.sql` and `V114__organization_accounts.sql` it moved to **V115**, since Flyway refuses a migration older than one a database already applied)

## 2. Lexicons

- [x] 2.1 Add `feed.site` (kind as an open enum knowing `dive`, radius 10-5000 m, the dive site's other fields) and the site views (`siteView`, `siteViewBasic` with `kind`, `siteViewerState`, `siteRegularEntry`) to `lexicons/`, following the `lexicon-change` skill; verify `./gradlew lintLexicons` passes
- [x] 2.2 Add `feed.getSite`, `searchSites` and `searchSiteNames` (with `kinds`), `checkSite` (with `kind`), `getSiteVisits`, `getSiteRegulars`, `getSiteConditions` and `importer.checkSites`; add the activity view's `site`, `club.thread`'s `#site` embed and `club.defs`'s `threadSiteEmbed`; update the `segmentNameProposal` and `importer.defs` handoff descriptions; verify `lintLexicons` passes
- [x] 2.3 Mirror them in `core/lexicon` (generated namespaces through `lexicon-overrides.json`, hand-written ones by hand), add `feed.site` to `Nsid.indexedCollections`, and verify `:core-lexicon:jvmTest` (`LexiconMirrorTest`, serialization tests for `feed.site` and the embed) passes
- [x] 2.4 Run the `lexicon-auditor` agent over the new and changed NSIDs and fix what it reports

## 3. AppView: kinds and tables

- [x] 3.1 Add the kind settings (dive: 25-500 m, default 100, 50 m duplicates, 3 athletes, 180 days, sport `dive` except pool sessions, entry-position rule, athlete creation allowed) and the shared creation bounds once in `:core-lexicon` (one copy, so no agreement test); verify it passes
- [x] 3.2 Write the migration that renames the four dive-site tables to `sites`, `site_cells`, `site_creations` and `site_visits`, adds `kind` and `collection` (backfilled), makes the dive-only visit columns nullable and adds `site_moves`; verify it applies on H2 in `:server-appview:test` and on the local Postgres via `scripts/dev.sh` (2026-12-11: applied as **V115** to a copy of the local stack's database holding four indexed dive sites; `kind` and `collection` were backfilled and every name and status kept. The shared database was left at V114, since every checkout's AppView still reads `dive_sites`)
- [x] 3.3 Rename the AppView's dive-site index, views and tests to sites, reading kind settings instead of constants, and index both `feed.site` and unmoved `feed.diveSite` (as kind `dive`); verify the existing dive-site tests, renamed, pass unchanged in behaviour
- [x] 3.4 Add the per-kind validity, duplicate, activation and visit-sport rules, and drop unknown kinds; verify new tests for an unknown kind, a radius outside the kind's bounds and a different-kind neighbour within 50 m pass

## 4. AppView: moves and queries

- [x] 4.1 Index a move (same author and rkey, `feed.site` after `feed.diveSite`): keep status, first-indexed time, names, proposals and votes, visits, regulars and duplicate links; record `site_moves`; make the later delete remove nothing and hand off nothing; recompute visits only when centre or radius changed; verify tests for each `sites/site-moves` scenario pass, including move-before-delete and resize
- [x] 4.2 Resolve moved old URIs in every site lookup (queries, name proposals, thread embeds, handoffs) and re-key proposals to the new URI; verify tests for an old link, an old-URI proposal and an old `#diveSite` embed pass
- [x] 4.3 Serve the new site queries and views, filter search by kinds, and carry `kind` in every view; verify route tests for each query pass
- [x] 4.4 Keep the dive-named queries, the activity view's `diveSite` and the `#diveSite` embed answering as their successors do, for kind `dive` only; verify alias tests compare each against its successor
- [x] 4.5 Update `.agents/rules/privacy-model.md`, `appview.md` and `appview-segments.md` for sites with kinds and moves (privacy unchanged: public records, visits at the narrowest tier); verify `scripts/check-agent-sync.sh` passes

## 5. Importer

- [x] 5.1 Make `extract-sites` write kind `dive`, `publish-sites` write `feed.site` through `importer.checkSites` and treat an unmoved `feed.diveSite` under the id as published, and `handoff` republish sites as `feed.site` of their kind; verify `ExtractSitesTest`, `PublishSitesTest` and `HandoffTest` pass with the new expectations
- [x] 5.2 Add the `move-sites` command (pages of `applyWrites`, create then delete under the same rkey, idempotent, reporting moved and already-moved counts) and its `Main.kt` help; verify a test that a second run moves nothing passes
- [x] 5.3 Update the `segment-import` skill's commands for `move-sites` and `feed.site` (coordinating with the `fix-imported-segment-paths` edits to the same file); verify `scripts/check-agent-sync.sh` passes

## 6. Apps: data and moves

- [x] 6.1 Rename `core/data-divesites` to `core/data-sites`, switch it to the site queries and `feed.site` writes, and update `DomainLayersTest` and module boundaries; verify `./gradlew checkModuleBoundaries` and `:core-data:jvmTest` pass
- [x] 6.2 Add the outbox move operation (one `applyWrites`, create first, never delete without create) and the one-time scan after sign-in that queues a move for each of the athlete's own `feed.diveSite`; verify tests with `FakeAthletePds` for two sites, a failed move retried, and a second sign-in queuing nothing pass

## 7. Apps: shared site screens

- [x] 7.1 Rename `feature/divesite` to `feature/site` (`SiteScreen`, `SiteBrowseScreen`, `SiteRegularsScreen`, `CreateSiteScreen`, kind-aware state), with the sign's look and kicker from the kind and browse filtered to `dive`; verify the renamed presenter and UI tests pass
- [x] 7.2 Update `:app-fixtures`, the activity page's site line, club thread embeds and posts to the site views; verify `:composeApp:jvmTest` (`ContentLoadingConformanceTest`) passes and screenshot tests show no change (`:androidApp:testDebugScreenshotTestDefaultTestSuite`)
- [x] 7.3 Add `/site/{did}/{rkey}` (and `/regulars`) to `:app-links`, still reading `/dive-site/...`; verify `LinkCoverageTest` and a round-trip test for both paths pass
- [x] 7.4 Rename the iOS pages, screen registry entries and Swift export for sites, and regenerate iOS resources if strings moved; verify the `xcodebuild` simulator build, the Swift tests and the snapshot tests pass with no visual change

## 8. Integration

- [x] 8.1 Run `./gradlew check`; verify it passes
- [x] 8.2 On the local stack (`scripts/dev.sh --seed alice`): import and publish a region's dive sites as `feed.diveSite` with the old importer, then run `move-sites`, sign in as an athlete with an old-app dive site, and check that counts, names, visits, regulars, an old thread embed and an old `/dive-site/` link all survive; record the result here
  - 2026-12-11, partial run, on a copy of the local stack's database: main's importer published three OSM dive sites as `feed.diveSite`, and alice.test got one old-app `feed.diveSite` (proposed). Main's AppView indexed all four. This branch's AppView migrated the copy and served them unmoved, through `getSite` and `getDiveSite`, as kind `dive`. `move-sites` moved the importer's three, and alice's site was moved by the same create-and-delete `applyWrites` `SiteMoves` sends. After that, each old `feed.diveSite` URI resolved through both queries to the moved `feed.site`, with name and status kept. The rows were re-keyed, not duplicated, with four `site_moves` pairs and no new creation. A second `move-sites` moved nothing, and `publish-sites` counted the moved sites as already published.
  - 2026-12-11, second run, on a fresh copy with this branch's AppView: the importer's unmoved `feed.diveSite` E2E Wreck Point got six public dives from alice.test on six dates, each with its segment track in her `self` space. It also got her name proposal, accepted at five or more visit dates, and a thread from bob.test in a club both belong to, embedding the dive site. Before the move, both URIs' queries served 6 visits, alice as the one Regular with 6, the open proposal and the thread's embed. After `move-sites`, the old URI and the new `feed.site` URI served the same through `getSite`/`getDiveSite`, `getSiteVisits`/`getDiveSiteDives` and `getSiteRegulars`/`getDiveSiteRegulars`, and the thread's embed showed the moved site.
  - The iOS app, built from this branch and signed in as bob.test, moved his old-app `feed.diveSite` on its next launch: the record became a `feed.site` of kind dive under the same rkey, and the AppView recorded a move. In the app, `activitytracker://dive-site/<importer>/osm-node-9100000010` opened the moved site's page with its 6 dives and conditions, and `activitytracker://site/<bob>/<rkey>` opened bob's moved site.

## Workflow follow-up

- Run the production migration plan from design.md (deploy backend, `move-sites`, sample comparison, apps release) per `docs/runbooks/appview-production.md`.
- After archiving, delete the emptied `openspec/specs/dive-sites/` spec files and repoint references to `dive-sites/...` in `segments/segment-efforts`, `segments/segment-names` and `segments/segment-browse` at `sites/...`.
- Open a later change that removes the dive-named queries, the activity view's `diveSite` and the `#diveSite` embed once released apps no longer call them.
