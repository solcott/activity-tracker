# Design

## Context

See proposal.md for why. This is the fifth of five changes generating `app.activitytracker.feed`. The earlier four carry over:
- `kotlin`, `union`, `constants`, `names`, `default` and `long` overrides
- helpers as extensions beside the types
- calls named by the constructors' old order
- helpers Swift reads exposed as functions on an exported contract
- `$type` on every member of any union (change 4), which is what lets the timeline's members be the views themselves

What the survey of the 36 remaining lexicons found:

- **Hand-written mirror.**
  - `Queries.kt` (884 lines) holds 33 of the descriptors, and `TrailReports.kt` holds `GetTrailReports`, `GetTrailPhotos` and `GetPathConditions`.
  - `TimelineItem.kt` holds the timeline union and its serializer.
  - `Queries.kt` also holds what no field states: `FeedFilterParams`, `Paging`, `BoardPeriod`, `SegmentCandidates` (the importer's limits) and `SegmentQualityReport.MAX_BYTES`.
- **Defs beside `main`** are nested in their query today under the convention's names (`GetPath.PathProfile`, `PieceProfile`, `SegmentSpan`, `SegmentLeader`, `SectionView`; `GetPathConditions.SegmentConditions`; `GetSegment.GroupMember`; `SearchPathNames.Result`). The one exception is `getActivityStreams#part`, which is `GetActivityStreams.StreamsPart`.
- **Existing overrides:**
  - `long` on `getPath#pieceProfile.lengthMeters` and `#segmentSpan`'s two offsets
  - `type` on `getTimeline`'s `output.feed[]`, naming the hand-written `TimelineItem`, which becomes a `union` override
- **Open enums:**

  | Fields | Object |
  |---|---|
  | `getActivityStreams.visibility` and `#part.visibility` | `Visibility` (generated) |
  | `checkSegment.sport`, `getSegment.sport`, the `search*Names`/`searchSegments` `sport` and `sports[]` | `SegmentSportGroup` (generated) |
  | `getSegment.kind` | `SegmentKind` (generated) |
  | `getSegmentLeaderboard.period` | `LeaderboardPeriod` (11 values: the 9 board periods, then `year`, `month`) |
  | `getSegmentMayors.period` | `MayorPeriod` (the 9 board periods) |
  | `getDiveSiteRegulars.period` | `RegularsPeriod` (3) |
  | the three `scope`s | `LeaderboardScope` |
  | the two `board`s | `SegmentBoard` (hand-written in `SegmentSport.kt` today) |
  | `ageGroup`, `weightClass`, `gender` on both boards | `LeaderboardAgeGroup`, `LeaderboardWeightClass`, `LeaderboardGender` |
- **Kotlin defaults the lexicon lacks.** Seven list fields default to empty: `getActivity.comments`, `getSegment.groupMembers`, `getPath.sections` and `leaders`, both boards' `boards`, and `getPathConditions.photos`.
- **Dependents.** About 150 references use `TimelineItem`'s wrappers (`core/data` 11 files, `feature/feed` 9, `server/appview` 4, `app/fixtures`, `core/lexicon`'s tests, and on iOS `FeedPage.swift`, `KotlinTypes.swift` and `FeedTextTests.swift`).

## Goals / Non-Goals

**Goals:**
- Every feed lexicon is generated, and no hand-written schema type is left in the namespace.
- No request or response changes on the wire.

**Non-Goals:**
- Changing any query's lexicon shape, parameters or errors.
- Generating `Paging`, `FeedFilterParams`, `BoardPeriod` or the importer's limits, none of which a field states.
- Any change to the generator, unless the drift check shows one is needed. If it does, the change gets a generator test of its own.

## Decisions

1. **One namespace entry.** `generated` replaces its 25 `app.activitytracker.feed.*` file entries with `app.activitytracker.feed`, as `club` and `actor` have.
   - Alternative: list the 36 query files too. Rejected, because a new feed query would then need its own entry or stay hand-written by accident.

2. **The timeline's members are the views.**
   - `getTimeline`'s `output.feed[]` takes a `union` override naming `TimelineItem`, replacing today's `type` override.
   - The generator then makes `ActivityView`, `ImportCardView`, `PostView` and `RepostedPostView` implement it. They are generated in `feed.defs` and the union in `feed.getTimeline`, and the generator attaches a union to any generated member, wherever it's declared (`member.unions`).
   - `TimelineItem.Unknown(json)` stays as the generated unknown member.
   - Alternative: keep the wrappers by hand-writing `TimelineItem` beside a generated `GetTimeline`. Rejected:
     - it leaves the last hand-written union in the app, with its serializer to maintain
     - it keeps a second name for every view, which the generator's unions never have
     - a dependent would still unwrap `.view`, `.card`, `.post` or `.reposted` to read anything
   - The cost is about 150 mechanical edits:
     - `TimelineItem.Activity(x)` → `x`
     - `is TimelineItem.Activity` → `is ActivityView`
     - `.view`, `.card`, `.post` and `.reposted` after a match → the value itself
   - Sealed exhaustiveness holds: members and union share a module and package.
   - In Swift, `item as? TimelineItem.Activity` then `.view` becomes `item as? ActivityView`. The union is still a protocol Swift casts to (`any TimelineItem`).

3. **Output helpers become extensions on the generated types,** in `Queries.kt`:
   - `GetTimeline.Output.activities`, `importCards`, `posts` and `reposted` filter by member type
   - `GetTimeline.Output.Companion.ofActivities` (generated classes have a `companion object`)
   - each `clamp` (`GetDiveSiteDives.clamp`, and the others), on its object, since a generated object takes extensions too
   - `LeaderboardPeriod.current`

4. **Constants objects.**
   - Each field in Context's table names its object with a `constants` override, and shared fields name the same object.
   - `SegmentBoard` moves from hand-written to generated through the two `board` fields. Its `E_BIKE` and order come from the lexicon (already `ride` … `eBike`).
   - `BoardPeriod` stays hand-written: it names no field, and holds the 9 periods clients offer.
   - `MayorPeriod.all` matches `BoardPeriod.all`, so callers keep reading either.
   - Generated `LeaderboardPeriod.all` holds 11 values. Its two callers part ways:
     - the AppView's validation (`SegmentViews.kt`) keeps reading it, so older clients' `year` and `month` are still accepted
     - the board filters (`BoardFilters.kt`) switch to `BoardPeriod.all`, which is the spec's "values kept for older clients aren't offered"
   - `RegularsPeriod` gets its 3 values from the lexicon, in today's order.
   - The lexicon descriptions of `year` and `month` say they are kept for older clients and mean `thisYear` and `thisMonth`.

5. **Names and defaults.**
   - A `kotlin` override names `getActivityStreams#part` `GetActivityStreams.StreamsPart`. The other defs beside `main` match the convention.
   - `default` overrides keep the seven empty-list defaults. The lexicon doesn't state them, but an AppView that predates a field leaves it out.

6. **Hand-written leftovers stay in `Queries.kt`:** `Paging`, `FeedFilterParams`, `BoardPeriod`, `SegmentCandidates`, `SegmentQualityReport.MAX_BYTES`, the output extensions, and limits no field states (`CheckDiveSite.DUPLICATE_METERS`, `GetDiveSiteConditions.MAX_DIVES`) as extension properties on the generated objects. A limit a field does state is generated as `MAX_LIMIT`, `MAX_URIS` and the like. Callers of a hand-written name that differs follow the generated one.

7. **`Nsid`.** Its 36 `FEED_GET_*`, `FEED_SEARCH_*` and `FEED_CHECK_*` constants alias the generated objects' `NSID` (`FEED_GET_TIMELINE = GetTimeline.NSID`), as the other generated namespaces do.

8. **Named arguments by the old order,** with the scripts the earlier changes used, mapped from the constructors at the commit before this change. A call the new order would have changed goes in the commit message. Adjacent same-type parameters (`Params`' `since` and `until`, both `Instant`; strings in search params) are where to look.

## Risks / Trade-offs

- **[Risk] A match on a wrapper compiles into something else.** After removing the wrappers, `is ActivityView` on a value typed `Any` could quietly stop matching.
  - **Mitigation:** the wrapper classes are deleted, so every old match fails to compile and is rewritten by hand. The timeline round-trip test from change 4 and the feed presenter tests cover decoding and display.
- **[Risk] Type inference widens a list.** `listOf(activityView, postView)` infers `TimelineItem` only through the shared supertype.
  - **Mitigation:** the compiler reports any place a `List<TimelineItem>` is expected but something wider is inferred. Fix those with an explicit type argument.
- **[Risk] A generated `Params` changes a query string.** Hand-written params may differ in nullability or defaults from the lexicon.
  - **Mitigation:** the drift check compares every field, and `XrpcClient` and the AppView's routes encode and decode through the same descriptors in their tests (`:server-appview:test`).
- **[Risk] Swift export of the union changes.** `ActivityView` conforming to the `TimelineItem` protocol might be exported differently.
  - **Mitigation:** the iOS build's stub check, and the Swift tests that read timeline samples (`FeedTextTests`).
- **[Trade-off]** `LeaderboardPeriod.all` lists two values no client offers. Callers that offer choices read `BoardPeriod.all`. The generated list documents what the service accepts.

## Migration Plan

There's no data or wire migration. Commit by concern, as before:
1. overrides, generation and lexicon descriptions
2. extensions and the trimmed hand-written files
3. dependents' imports, named arguments and the timeline's members
4. Swift
5. docs

Rollback is reverting the commits.
