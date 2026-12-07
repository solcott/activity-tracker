# Tasks

## 1. Generate the feed queries

- [x] 1.1 In `lexicon-overrides.json`, replace `generated`'s 25 `app.activitytracker.feed.*` entries with `app.activitytracker.feed`. Run `:core-lexicon:generateLexiconModels`, and confirm the 36 query and procedure objects appear in `core/lexicon/build/generated/lexicon`.
- [x] 1.2 Replace `getTimeline`'s `output.feed[]` `type` override with a `union` override naming `TimelineItem`. Confirm in the generated output that `ActivityView`, `ImportCardView`, `PostView` and `RepostedPostView` implement `TimelineItem`, and that `TimelineItem.Unknown` exists.
- [x] 1.3 Add a `kotlin` override naming `getActivityStreams#part` `GetActivityStreams.StreamsPart`. Add any other name the drift check reports.
- [x] 1.4 Add `constants` overrides for the fields in the design's table. Confirm `SegmentBoard.all` lists the lexicon's order, which matches today's hand-written order. If it doesn't, reorder `knownValues` in both board fields.
- [x] 1.5 Add `default` overrides for the seven empty-list fields (`getActivity.comments`, `getSegment.groupMembers`, `getPath.sections` and `leaders`, both boards' `boards`, `getPathConditions.photos`).
- [x] 1.6 In `getSegmentLeaderboard.period`'s description, say that `year` and `month` are kept for older clients and mean `thisYear` and `thisMonth`. Move KDoc from the hand-written descriptors that says more than the lexicon descriptions into those descriptions. Run `lintLexicons`.

## 2. Replace the hand-written descriptors

- [x] 2.1 Delete the 33 query and procedure objects from `Queries.kt`, the three from `TrailReports.kt`, and `TimelineItem.kt`. Delete `MayorPeriod`, `LeaderboardPeriod`, `RegularsPeriod`, `LeaderboardScope`, `LeaderboardAgeGroup`, `LeaderboardWeightClass` and `LeaderboardGender` from `Queries.kt`, and `SegmentBoard`'s constants from `SegmentSport.kt`.
- [x] 2.2 Keep `Paging`, `FeedFilterParams`, `BoardPeriod`, `SegmentCandidates` and `SegmentQualityReport.MAX_BYTES` in `Queries.kt`. Write the rest as extensions there:
  - `GetTimeline.Output`'s `activities`, `importCards`, `posts` and `reposted`, each filtering the feed by member type
  - `GetTimeline.Output.Companion.ofActivities`
  - each query's `clamp`
  - `LeaderboardPeriod.current`
  - limits no field states (`CheckDiveSite.DUPLICATE_METERS`, `GetDiveSiteConditions.MAX_DIVES`)
  - `SegmentBoard`'s other members
- [x] 2.3 Point `Nsid`'s 36 feed query constants at the generated `NSID`s. Verify `GeneratedNsidTest` covers them.
- [x] 2.4 Remove overrides the drift check reports as stale, until `:core-lexicon:jvmTest` passes.
- [x] 2.5 Update `core/lexicon`'s tests for the timeline's new members (`ImportBatchSerializationTest`, `PostSerializationTest`, `TimelineSerializationTest`), keeping each assertion on the serialized form. Verify a timeline still round-trips with an unknown item unchanged.

## 3. Dependents

- [x] 3.1 Rewrite the `TimelineItem` wrappers across `core/data`, `feature/feed`, `app/fixtures` and `server/appview`:
  - `TimelineItem.Activity(x)`, `ImportCard(x)`, `Post(x)` and `Repost(x)` → `x`
  - `is TimelineItem.X` → `is` the view type
  - `.view`, `.card`, `.post` and `.reposted` after a match → the value itself
  
  Give a list an explicit `TimelineItem` type where inference widens it. Verify every JVM target compiles.
- [x] 3.2 Add the extension imports in `core/data`, `app/common`, the features, `server/appview`, `server/segment-importer` and `core/atproto`. Verify every JVM target compiles.
- [x] 3.3 Run `:core-lexicon:generateLexiconDetektTypes`. Name every positional call detekt reports, mapped by the constructors' order at the commit before this change. List any call whose meaning the new order would have changed in the commit message. Verify `detekt` passes.
- [x] 3.4 Point `BoardFilters.kt`'s leaderboard periods at `BoardPeriod.all`, and keep the AppView's validation on `LeaderboardPeriod.all`. Verify a presenter test shows that the leaderboard's period choices are the 9 board periods. Verify an AppView test shows that a `year` request still answers as `thisYear`.
- [x] 3.5 In the iOS app, read timeline items as the views: `FeedPage.swift`'s casts, `KotlinTypes.swift`'s aliases and `FeedTextTests.swift`. Verify the iOS build passes with `:iosExport:checkSwiftExportStubs` clean.

## 4. Docs

- [x] 4.1 Update `.agents/rules/lexicons.md`:
  - `feed` joins the generated list as a whole namespace
  - only `Paging`, `FeedFilterParams`, `BoardPeriod` and the importer's limits stay hand-written in `Queries.kt`
  - the **Queries** bullet describes generated query objects
  - a union's members are the member types themselves
- [x] 4.2 Update `AGENTS.md`'s generated list, `.agents/agents/lexicon-auditor.md`, and `.agents/skills/lexicon-change/SKILL.md` where they name hand-written queries or `Queries.kt`. Verify `scripts/check-agent-sync.sh` passes.

## 5. Verify

- [x] 5.1 Run `./gradlew check` through `scripts/gradlew-queued.sh`. If Android compiles hit the incremental bug, compile once with `-Pkotlin.incremental=false`. Verify no screenshot reference changes.
- [x] 5.2 Run `:server-appview:test`, and verify no route's request or response changed.

## Workflow follow-up

- Archive the change once it is reviewed, syncing `dev/lexicon-mirror`.
- Merge `wip/lexicon-codegen` into `main` when asked.
