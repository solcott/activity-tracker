# Design

## Context

The archived `lexicon-codegen` change added `:tools-lexicon` and generates `org.atgrp` and `community.lexicon` into `core/lexicon/build/generated/lexicon`. `generated` in `lexicon-overrides.json` lists namespace prefixes (`Overrides.isGenerated` matches `nsid == it || nsid.startsWith("$it.")`), so `app.activitytracker.graph` can be generated on its own even though `packages` maps all of `app.activitytracker` to one Kotlin package, `lexicon.app`. Generated and hand-written files then share that package.

What `graph` holds today:
- **Records**, in `Records.kt`: `FollowRecord`, `FollowApprovalRecord`, `FollowDeclineRecord`, `BlockRecord`, `MuteRecord`. Each is `subject: Did`, `createdAt: Instant`, `type = Nsid.GRAPH_*`. The four keyed by DID have a companion `rkey(subject)`.
- **Queries**, in `Queries.kt`: `GetFollowers`, `GetFollows`, `GetFollowRequests`, `GetBlocks` (with the nested `BlockView`), `GetMutes`. Their params are `limit: Int? = null` and `cursor`. The generator emits a lexicon `default` only under a `default` override, so the generated params match without one.
- **Constants:** `BlockSource` (`app`, `bluesky`), the known values of `#blockView.sources`.
- **Not in this namespace:** `BskyBlockRecord` (`app.bsky.graph.block`) and `FollowPolicy` (`actor.profile`) sit next to these types but stay hand-written.

`Nsid.GRAPH_*` is used in 84 files.

## Goals / Non-Goals

**Goals:**
- No hand-written schema type is left for `app.activitytracker.graph`.
- Show the per-namespace pattern for our own lexicons: refs into hand-written namespaces, NSID constants, helpers as extensions.
- Byte-identical JSON for every record, params and output.

**Non-Goals:**
- Migrating `actor`, `feed`, `gear`, `club`, `space` or any other namespace.
- Changing `Nsid.NAMESPACE` or the lexicons themselves.
- Generating `BskyBlockRecord` (Bluesky's lexicon isn't vendored here).

## Decisions

### Refs into hand-written namespaces resolve by name
`Generator.refType` already resolves a ref to a def whose namespace has a package to `className(target)`. That is the def's `kotlin` override, or `<DefName>` / `<DefName>Record`. `actor.defs#profileViewBasic` therefore resolves to `lexicon.app.ProfileViewBasic`, which is the hand-written class. `MirrorCheck` already ties that class to its def, so a rename on either side fails the drift check. No new mechanism is needed. We add a generator test for a ref into a non-generated namespace of the same package, so this stays deliberate.

*Alternative:* list each hand-written target under `external`. That's rejected: `external` is for defs outside our lexicons, and listing our own would duplicate what `MirrorCheck` already maps.

### The NSID lives in generated code, and `Nsid` aliases it
Records already get `const val TYPE` in their companion. The generator will also give each query and procedure object a `const val NSID`, and build `method` from it. In `Nsid.kt`, each graph constant becomes an alias, e.g. `const val GRAPH_FOLLOW = FollowRecord.TYPE` and `const val GRAPH_GET_FOLLOWERS = GetFollowers.NSID`. A Kotlin `const val` may name another object's `const val`, so callers keep `Nsid.GRAPH_*` unchanged, including in `when` branches and annotations.

*Alternatives:*
- Keep `Nsid` literals and have the test compare them with the generated ones. That's rejected because the name would still be written in two places.
- Have the generator write into `Nsid`. That's rejected because `Nsid` covers hand-written namespaces too and is documented by hand.

`Nsid.NAMESPACE` stays, used by the namespaces not yet generated. Renaming it still means renaming the lexicon ids, as the lexicons rule already says.

### `rkey` helpers become companion extensions
The rule from `lexicon-codegen` is that helpers on generated types live as extensions in a hand-written file beside them. A new `app/Graph.kt` holds `fun FollowApprovalRecord.Companion.rkey(subject: Did): String = subject.value`, and the same for the other three. Call sites keep `FollowApprovalRecord.rkey(did)` and add the import.

*Alternative:* a generator override (`rkey: "subject"`) that emits the companion function. That's rejected for now: the lexicon's `"key": "any"` doesn't say which field is the key, so the override would only move four one-line functions into JSON. Revisit if `feed` or `club` add many more.

### Overrides
- Move `#blockView` into `GetBlocks` with `kotlin: "GetBlocks.BlockView"`. The generator nests a class under a method object, as it already does for `Params`/`Output`.
- Name the `sources` known values `BlockSource` with a field `constants` override.
- Check `GetBlocks.BlockView` keeps `@Immutable`. The generator puts `@Immutable` on every data class, so this is a no-op.
- Delete any override entries for graph defs that the generated types make stale. The stale check finds them.

## Risks / Trade-offs

- [Generated and hand-written files share `lexicon.app`] → `Generator.writeTo` writes one file per top-level type under `build/`, so it can't clash with a source file. A duplicate class name is a compile error, which shows up at once.
- [Constructor parameter order changes] → Required fields come first in lexicon order. `GetFollowers.Output` already lists `subject` first, but `cursor` moves after the lists. Positional calls get named arguments. The compiler finds them all.
- [KDoc on the hand types is lost] → The generator copies the lexicon `description` into KDoc. Where the hand KDoc said more, move that text into the lexicon description, which is better documentation anyway.
- [Swift sees the same names] → Class names and packages don't change. Companion extensions export to Swift as top-level functions. The iOS app doesn't call `rkey`, but the stub check would catch a problem.

## Migration Plan

This is a single change with no data migration. Roll back by reverting the commit: nothing changes on the wire or in the database.
