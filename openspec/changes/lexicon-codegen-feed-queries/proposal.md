# Proposal

## Why

`app.activitytracker.feed` is the last of our namespaces with hand-written schema types: 34 queries and 2 procedures (`checkSegment`, `checkDiveSite`), mirrored by hand in `Queries.kt` (884 lines), `TrailReports.kt` and `TimelineItem.kt`. Each change to one of them still needs a matching Kotlin edit that the drift check can only catch afterwards.

The four earlier feed changes generated its records, places, activity records and views. That leaves only the queries, so finishing them makes the whole namespace generated. The timeline's union is the last hand-written union in the app.

## What Changes

- `generated` covers the rest of `app.activitytracker.feed`. Its entries can then collapse into one namespace entry, `app.activitytracker.feed`.
- **Generated query descriptors.** The 36 query and procedure descriptors are generated, each an object holding `NSID`, its limits, `Params`, `Input` and `Output`, and `method`. Their hand-written objects leave `Queries.kt` and `TrailReports.kt`, and the query defs beside `main` are generated nested in their query, under the names they have now: `GetPath`'s five, `GetPathConditions.SegmentConditions`, `GetSegment.GroupMember`, `SearchPathNames.Result`, and `GetActivityStreams`' `#part` as `StreamsPart`.
- **BREAKING (Kotlin API): the timeline union holds the views themselves.**
  - `getTimeline#feed` is generated as `TimelineItem` (a `union` override keeps the name).
  - Its members are `ActivityView`, `ImportCardView`, `PostView` and `RepostedPostView` themselves, each implementing `TimelineItem`, plus `TimelineItem.Unknown`.
  - The wrappers `TimelineItem.Activity(view)`, `ImportCard(card)`, `Post(post)` and `Repost(reposted)` go away.
  - Callers construct and match the views directly, in Kotlin and in Swift (`FeedPage`, `FeedTextTests`).
  - The serialized form doesn't change: the views already write their `$type`, as the previous change made them.
- **Helpers become extensions in the files that held them:**
  - `GetTimeline.Output`'s `activities`, `importCards`, `posts`, `reposted` and `ofActivities`
  - each query's `clamp`
  - `LeaderboardPeriod.current`
- **Constants objects.**
  - Query parameters with known values name generated constants objects: `Visibility`, `SegmentSportGroup` and `SegmentKind` (all generated already), `MayorPeriod`, `LeaderboardPeriod`, `RegularsPeriod`, `LeaderboardScope`, `LeaderboardAgeGroup`, `LeaderboardWeightClass`, `LeaderboardGender` and `SegmentBoard`.
  - `LeaderboardPeriod` is generated with the two values kept for older clients (`year`, `month`). Pickers keep offering `BoardPeriod.all`, which leaves those two out.
- **What a lexicon can't state stays hand-written:** `Paging`, `FeedFilterParams`, `BoardPeriod`, `SegmentCandidates`, and limits no field states (such as `CheckDiveSite.DUPLICATE_METERS`). These move to `Queries.kt`, now holding only these, or to the extensions' files.
- **Dependents follow:**
  - `Nsid`'s 36 feed query constants alias the generated `NSID`s.
  - Calls name their arguments by the constructors' order before this change.
  - The extensions are imported.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/lexicon-mirror`:
  - "Generated types change three things for dependents" becomes "Generated types change only what they must for dependents". It gains a fourth change: a hand-written union that wrapped each member in a class of its own gives way to a generated union whose members are the views themselves.
  - Added: a known value kept only for older clients is listed in the lexicon but not offered.

## Impact

- **Lexicons:** none of the 36 lexicons' shapes change. Descriptions may take the notes the hand-written KDoc holds. `getSegmentLeaderboard.period` keeps `year` and `month`, last.
- **Generator** (`tools/lexicon`): no change is expected. It already makes a generated def implement a union declared in another generated lexicon. The drift check will report any query shape it doesn't cover.
- **`core/lexicon`:**
  - `Queries.kt`, `TimelineItem.kt` and `TrailReports.kt` lose their query objects.
  - `lexicon-overrides.json` gains the names, unions, constants and defaults.
  - `config/detekt/generated-lexicon.yml` is regenerated.
- **Dependents:**
  - About 150 `TimelineItem` references in `core/data`, `feature/feed`, `app/fixtures` and `server/appview`.
  - Query constructor calls in `core/data`, `server/appview`, `server/segment-importer`, `core/atproto` and the presenters' tests.
  - The iOS feed (`FeedPage.swift`, `KotlinTypes.swift`, `FeedTextTests.swift`).
- **Wire:** no client or AppView sees a different request or response.
