---
paths:
  - "lexicons/**"
  - "core/lexicon/**"
  - "server/appview/src/main/kotlin/**/index/**"
  - "server/appview/src/main/kotlin/**/api/**"
  - "server/appview/src/main/kotlin/**/db/**"
---

# Lexicons

`lexicons/**.json` is the schema source of truth. `core/lexicon` mirrors it, and both the client and the AppView consume the mirror. A lexicon change is one change across all layers: JSON, the Kotlin model, `Nsid`, and the AppView indexer, tables, migration and views. Use the `lexicon-change` skill for the checklist, and the `lexicon-auditor` agent to check the result.

- **The mirror is checked, and partly generated** (dev/lexicon-mirror):
  - `check` lints the JSON with goat (`lintLexicons`).
  - `LexiconMirrorTest` (`:core-lexicon:jvmTest`) compares every def with its Kotlin type through the serial descriptors: field names, required and nullable, formats, `$type`, union members, known values, and XRPC descriptors. It lists each difference as `<nsid>#<def>.<field>: …`.
  - A deliberate difference goes in `core/lexicon/lexicon-overrides.json` with a `reason`. Examples: an integer held as `Long`, a default the lexicon lacks, a name the convention doesn't give, an at:space URI held as text.
  - An override that no longer changes anything fails as stale. Fix a real mismatch in the Kotlin instead of overriding it.
- **Generated namespaces** (the overrides' `generated`, now `org.atgrp`, `community.lexicon` and our `actor`, `graph`, `gear`, `importer`, `moderation`, `place` and `space`) have no hand-written schema types:
  - `generateLexiconModels` writes them from the JSON into `core/lexicon/build/generated/lexicon`, so a lexicon change there needs no Kotlin edit.
  - Our generated namespaces share the package `lexicon.app` with the hand-written ones. A ref into a hand-written def names its class by the def's `kotlin` override, else by the convention (`ProfileViewBasic`), so a hand-written class the convention doesn't name gets a `kotlin` override on its def (`feed.activity#image` as `ActivityMedia.Image`), which the drift check ties to it.
  - Each record's companion has `TYPE` and each query or procedure object `NSID`, from the lexicon `id`. `Nsid`'s constants for a generated namespace alias them (`GRAPH_FOLLOW = FollowRecord.TYPE`) instead of spelling the name again.
  - Their names and shapes come from the overrides (`kotlin`, `union`, `constants`, `names`, `property`, `keepUnknownFields`).
  - Helpers live as extensions in the hand-written file beside them (`community/Calendar.kt`, `app/Graph.kt`, `app/Gear.kt`, `app/Actor.kt`), along with what a lexicon can't state: a one-record collection's `RKEY`, a limit no field states (a field's own limit is generated as `MAX_<FIELD>`, `MAX_<FIELD>_LENGTH` or `MAX_<FIELD>_GRAPHEMES`), and an order such as `Visibility`'s (`app/VisibilityOrder.kt`). Never edit the generated output. The generator is `:tools-lexicon` (`tools/lexicon`).
  - Constructors take required fields first, then optional ones, each in the lexicon's order, so a lexicon bump can move a field. A call to a generated type names every argument after the first: detekt's `NameGeneratedLexiconArguments` enforces it over every generated type, listed in `config/detekt/generated-lexicon.yml`. The generator writes that file: run `:core-lexicon:generateLexiconDetektTypes` after a change to the generated types, and `check` (`checkGeneratedLexiconTypes`) fails while the committed copy differs.
- **No floats.** Distances are integer meters, speeds integer mm/s, durations integer seconds. Document the unit in a KDoc comment on the Kotlin field (see `ActivityRecord`).
- **`$type` on every record.** Models declare `@SerialName("\$type") val type: String = Nsid.X`. `AtJson` sets `encodeDefaults = true` so the default is written. Serialize lexicon data only with `AtJson`, never a bare `Json`.
- **Optional lexicon fields are nullable with a `null` default.** `AtJson` drops nulls and ignores unknown keys, so old and new clients interoperate. Never make an existing optional field required: records already in repos lack it.
- **Open unions** (`feed.activity#media`) are a sealed interface with one `@Serializable` class per known member, each writing its own `$type`, plus an `Unknown(json)` member, through an `OpenUnionSerializer` (`LexiconSerializers.kt`). An unknown `$type` decodes to `Unknown` and re-encodes unchanged, so a client that rewrites a record never drops what a newer one added.
- **Open enums are strings.** Known values go in a constants object (like `Sport`), not a Kotlin `enum`, because unknown values from other clients must still decode.
- **All repo records are public.** Never put private data in a record. A profile detail the athlete hasn't made public goes into the `actor.privateDetails` record of their tier space for that visibility (`followers`, `mutuals` or `self`), never into `actor.profile`. A follow decline is private too: `graph.followDecline` lives only in the `self` space.
- **One record per pair: rkey = the subject's DID.** `graph.followApproval` and `graph.followDecline` are keyed by the follower's DID (`FollowApprovalRecord.rkey`, an extension in `app/Graph.kt`), so writing one is an idempotent `putRecord` and deleting it needs no lookup. The AppView ignores an approval stored under any other rkey.
- **NSIDs live only in `Nsid`.** `Nsid.NAMESPACE` is a placeholder. The lexicon `id` fields, the `lexicons/app/activitytracker/` path and `docker/scripts/create-account.sh` repeat it, so a rename touches all of them. Add every indexed record collection to `Nsid.indexedCollections`, which is the Jetstream `wantedCollections` filter. A collection missing from it is never indexed.
- **`lexicons/org/atgrp/` is Atmosphere Groups', copied verbatim from its spec at a pinned commit** and generated into `lexicon/atgrp` (the pinned commit is named in `Atgrp.kt`, which holds group-host's own methods, which have no lexicons). Never edit or extend it: our club data goes in `app.activitytracker.club.*`. Bump it with the group host pinned in `docker/compose.yaml`.
- **Space types** (`"type": "space"`, like `space/athlete.json`) declare an atproto space and the collections it may hold. In a generated namespace each is an object, `<Def>SpaceType` unless a `kotlin` override names it, holding `NSID`, `KEY` and `collections` in the lexicon's order (`AthleteSpaceType`, whose `collections` the Account page's grant check reads, and which `Nsid.SPACE_ATHLETE` aliases); the drift check ties each one to its def. They stay out of `indexedCollections`: nothing in a space reaches the firehose. The PDS copies a declaration's `collections` into the `space:` OAuth scope at sign-in, and an OAuth session can write only those, so a new space collection goes into the declaration before anything writes it (and athletes sign in again to pick it up). Locally, `scripts/dev.sh` publishes the declarations so the PDS resolves them (`docker/scripts/publish-lexicons.sh`).
- **Queries** are an `object` holding `Params`/`Output` and a `val method = XrpcQuery(...)` in `lexicon/app/Queries.kt`. Paginated queries take `limit`/`cursor` and clamp with `Paging.clamp`.
