# Tasks

## 1. Generator

- [x] 1.1 Emit `const val NSID` in every query and procedure object and build its `method` from it; regenerate the golden files and check the diff
- [x] 1.2 Add a generator test for a ref from a generated namespace to a non-generated def in the same package (resolves to the existing class name, no problem reported)
- [x] 1.3 Regenerate `org.atgrp` and `community.lexicon` and confirm they still compile (the new `NSID` constants are additive)

## 2. Generate `app.activitytracker.graph`

- [x] 2.1 Add `app.activitytracker.graph` to `generated` in `core/lexicon/lexicon-overrides.json`, with `kotlin: "GetBlocks.BlockView"` for `getBlocks#blockView` and the `BlockSource` constants name for its `sources`
- [x] 2.2 Delete `FollowRecord`, `FollowApprovalRecord`, `FollowDeclineRecord`, `BlockRecord` and `MuteRecord` from `Records.kt`, and `GetFollowers`, `GetFollows`, `GetFollowRequests`, `GetBlocks`, `GetMutes` and `BlockSource` from `Queries.kt`; keep `BskyBlockRecord` and `FollowPolicy`
- [x] 2.3 Add `app/Graph.kt` with the `rkey(subject)` companion extensions for the four DID-keyed records and a header comment on what the file holds
- [x] 2.4 Move any KDoc from the deleted types that says more than the lexicon descriptions into those descriptions
- [x] 2.5 Point `Nsid.GRAPH_*` at the generated `TYPE`/`NSID` constants
- [x] 2.6 Remove overrides the drift check reports stale; `:core-lexicon:jvmTest` passes

## 3. Dependents

- [x] 3.1 Add the `rkey` imports in `core/data` (`AthleteSpaces`, `BlockRepository`, `FollowRequestsRepository`), `server/appview` (`Indexer`) and the lexicon tests
- [x] 3.2 Give positional constructor calls of the moved types named arguments where the order changed
- [x] 3.3 Add a lexicon test that each graph record's encoded `$type` equals its `Nsid.GRAPH_*` constant and that each graph query's descriptor NSID equals its constant

## 4. Docs and verification

- [x] 4.1 Update `.agents/rules/lexicons.md` (generated namespaces now include `app.activitytracker.graph`; `Nsid` aliases generated constants for generated namespaces; refs into hand-written namespaces) and the `lexicon-change` skill's steps for a generated namespace
- [x] 4.2 Run `./gradlew check` and the iOS `xcodebuild` build (stub check), and fix what fails
