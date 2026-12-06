# Proposal

## Why

`lexicon-codegen` generates the mirror for the vendored namespaces only (`org.atgrp`, `community.lexicon`). All of `app.activitytracker.*` is still hand-written in `Records.kt` and `Queries.kt`, so changing one of our own lexicons still means a matching hand edit, which the drift check merely catches. `app.activitytracker.graph` is the smallest of our namespaces that still covers every kind of def (records, queries, a query-local object, an open enum). It also refers to a hand-written namespace (`actor.defs#profileViewBasic`), so it shows whether namespace-by-namespace migration works before we take on `actor`, `gear`, `club` and `feed`.

## What Changes

- Generate `app.activitytracker.graph` from its JSON:
  - Records: `FollowRecord`, `FollowApprovalRecord`, `FollowDeclineRecord`, `BlockRecord`, `MuteRecord`.
  - Queries: `GetFollowers`, `GetFollows`, `GetFollowRequests`, `GetBlocks` (with `GetBlocks.BlockView`), `GetMutes`.
  - The `BlockSource` constants.
  - Delete their hand-written types from `Records.kt` and `Queries.kt`.
- A generated namespace may refer to hand-written types in another of our namespaces. Here the graph queries return `ProfileViewBasic`.
- The generator gives every query and procedure object a `NSID` constant, which its `method` uses, alongside the `TYPE` that records already have.
- The `Nsid.GRAPH_*` constants become aliases of the generated `TYPE` and `NSID` constants, so the lexicon `id` is the only place the name is written. Callers of `Nsid.GRAPH_*` (84 files) don't change.
- The `rkey(subject)` companion helpers on `FollowApprovalRecord`, `FollowDeclineRecord`, `BlockRecord` and `MuteRecord` become extensions on their companions in a hand-written `app/Graph.kt`. Their callers (about 18 sites in core-data, the AppView indexer and tests) add an import. **BREAKING** for source only: nothing changes on the wire.
- Remove the overrides that only described the hand-written graph types. Add the ones the generated types need: `kotlin: "GetBlocks.BlockView"` and the `BlockSource` constants name.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/lexicon-mirror`:
  - A generated namespace may refer to defs in namespaces that are still hand-written.
  - The app's NSID names for generated defs come from the lexicon ids.

## Impact

- `core/lexicon`:
  - `lexicon-overrides.json`: adds `app.activitytracker.graph` to `generated`.
  - `Records.kt`, `Queries.kt`: lose the graph types.
  - `Nsid.kt`: the graph constants become aliases.
  - New `app/Graph.kt`: the `rkey` extensions.
- `tools/lexicon`: the generator emits `NSID` on method objects (golden files updated).
- Call sites of the `rkey` helpers in `core/data` (`AthleteSpaces`, `BlockRepository`, `FollowRequestsRepository`), `server/appview` (`Indexer`, `GraphViews`) and the lexicon tests. Positional constructor calls of the moved types (16 query `Params`/`Output` calls) may need named arguments.
- No wire, database or Swift-visible change. The class names and packages stay the same. Swift export already carries generated types.
