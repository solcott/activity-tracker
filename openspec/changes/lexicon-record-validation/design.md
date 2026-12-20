# Design

## Context

Every record write today sends `validate: false` (`PutRecord.Input` and `ApplyWrites.Input` in `core/lexicon-atproto`'s `atproto/Repo.kt` default to it; `CreateRecord.Input` defaults to `null`; the Spaces `PutRecord` in `Space.kt` sends `false`), so nothing checks a record against its lexicon before it reaches a public repo or a space. The AppView decodes each record with its Kotlin mirror type (`AtJson.decodeFromJsonElement(XRecord.serializer(), json)` in `index/Indexer.kt`) and drops only what fails to decode. That catches wrong shapes but not limits, formats, or closed enums.

Writes leave the client in a few places, all of them listed in `NoDirectPdsWrites`'s `executors` and `allowed` (`config/detekt/detekt.yml`). The main ones are `OutboxProcessor.put` (repo `PutRecord` or `clients.spaces.putRecord`), the `Places`/`SelfRecords` helpers, `applyWrites` batches (`FormySync`, `SiteMoves`), and the immediate writes made as a club. The segment importer (`server/segment-importer`'s `RepoWriter`) writes `feed.segment` records too. All of them go through two transport classes in `:core-atproto`: the PDS `XrpcClient` procedures (`PutRecord`, `CreateRecord`, `ApplyWrites`) and `SpaceClient.putRecord`.

`lexicons/**.json` has 278 files (about 800 KB). `:tools-lexicon` already parses them into a schema model (`LexiconDoc`, `LexType`, `LexiconSet`) and builds the least valid record for each object (`Samples`). That code is JVM-only and runs at build time. `graphemeCount` (`:core-lexicon-atproto`, `Graphemes.kt`) already counts grapheme clusters as the AppView does, on every target.

No library fits. No Kotlin Multiplatform lexicon validator exists. `kikin81/atproto-kotlin` validates only in its build-time generator, and an atproto SDK is banned in client code by the hard rule. The reference validators are TypeScript (`@atproto/lexicon`), Go (indigo `atproto/lexicon`) and Rust (`slices-lexicon`). We port the rules from indigo's and `@atproto/lexicon`'s data validation and keep the code small.

## Goals / Non-Goals

**Goals:**
- One validator, in common code, used by every client target (wasmJs included), the AppView and the segment importer.
- Every record write in the app is checked in one place, so a new write path can't skip it.
- The schemas come from the JSON at build time, so the validator can't drift from it.
- The failure names the collection, the field's path and the rule, and never the value.

**Non-Goals:**
- Validating XRPC query or procedure inputs and outputs. Only records are in scope.
- Validating lexicon documents themselves. `lintLexicons` and `goat lex lint` already do that.
- Resolving lexicons over the network. Only the lexicons in the repository are used.
- Checking blob contents beyond the `mimeType` and `size` the blob ref states.

## Decisions

### 1. The validator interprets schemas at runtime; it is not generated code per record

The validator lives in `:core-lexicon-atproto`, in `commonMain`, package `lexicon.validation`. It holds a small schema model (object, record, string, integer, boolean, bytes, cid-link, blob, array, ref, union, unknown, token) and one recursive `validate(def, value, path)` that returns the first failure as a `RecordViolation(collection, path, rule)`. Here `rule` is a closed enum (`Required`, `Type`, `Format(name)`, `MaxLength(n)`, `MaxGraphemes(n)`, …) and never carries the value. The validator is generic atproto code and names none of our namespaces, so it stays on the upstream side of the `checkModuleBoundaries` line.

*Alternative: have `:tools-lexicon` generate a validator function for each record type.* That doubles the generator's output and its tests for no gain, and the interpreter is about 400 lines.

### 2. The schemas reach every target as generated Kotlin, not resources

The lexicon generator (`LexiconModels` convention, `generateLexiconModels`) also writes a schemas object into each lexicon module's `build/generated/lexicon`, named by the `schemas` entry of that module's `lexicon-overrides.json`. It writes the defs as JSON shaped like the lexicons but holding only what a record is checked against, with every ref a full def name, raw-deflated and in base64 (split into string constants under the JVM's limit), which `SchemaJson` (in `:core-lexicon-atproto`, inflating with kmp-zlib, which the web bundle carries already for activity files) reads into the validator's schema model on first use. Constructor calls of that model, tried first, cost the wasm bundle about 76 KB, plain JSON text 71 KB and the deflated text 12 KB:
- `:core-lexicon-atproto` writes the upstream lexicons' (`AtprotoSchemas`).
- `:core-lexicon` writes ours (`AppSchemas`).

Each module writes the defs it owns that some record def in `lexicons/` reaches, following refs and union members across modules, so an upstream def only our records reach is still written, by the upstream module. A reached def outside `lexicons/` (an overrides file's `external`) is written as unchecked by the module that owns its namespace. `:core-lexicon` exposes a `RecordSchemas` registry that joins the two.

The generator can't read `Nsid`'s Kotlin lists, so it starts from every record def rather than from `writtenCollections ∪ indexedCollections`: a few unwritten records' defs ride along, which costs little. Whether every listed collection has a schema, and every ref they reach resolves, is `RecordSchemasTest` in `:core-lexicon`, part of `check`.

*Alternative: embed the JSON files as Compose or Ktor resources and parse them at startup.* Resource loading is asynchronous on wasmJs and iOS, the AppView has no Compose resources, and every start would pay for parsing 800 KB. A generated constant is ready at class-load time, and leaves out every def no record reaches and everything in a def the validator doesn't check.

*Alternative: embed the raw JSON strings as Kotlin constants and parse them lazily.* This is simpler to generate, but a JSON typo would surface at runtime instead of at build time, and it carries every def.

### 3. `Nsid.writtenCollections` declares what the app writes, and the gate refuses anything else

`Nsid.writtenCollections` (in `core/lexicon`) lists every collection the client or the segment importer writes: every record of ours (`AppCollections.records`), the `community.lexicon.calendar.*` records, `space.for-my`'s activity mirror, the club's `org.atgrp` records and its `com.atproto.label.record`s. `RecordSchemasTest` fails `check` when an entry has no lexicon JSON. The write gate (§4) refuses a write to a collection outside the list as `UnknownCollection`, so a new write path fails in its first test until its collection is declared. `RecordValidationTest` (§6) fails when an entry has no sample. That covers the spec's two "fails the build" scenarios without trying to infer from code which collections are written.

### 4. One gate at the transport, through a hook `:core-atproto` declares

`:core-atproto` declares `fun interface RecordCheck { fun check(collection: String, record: JsonElement): RecordViolation? }`, plus `pdsValidates(collection): Boolean` for §5. `XrpcClient` runs it on `PutRecord`, `CreateRecord` and every create and update in `ApplyWrites`, and `SpaceClient.putRecord` runs it too. A violation throws `InvalidRecordException(violation)` before any byte is sent. The implementation is `LexiconRecordCheck`, an object in `:core-data-base` over `Nsid.writtenCollections` and `RecordSchemas` (refusing any other collection as `UnknownCollection`), which `XrpcClient` takes as a constructor parameter: `SessionClients.pds` passes it, so the outbox, immediate writes and every space write (`SpaceClient.putRecord` writes through `OwnSpaces` on that client) are checked, and `GroupSessions` passes it to each club's client. Nothing needs a graph binding: the check has no state and both clients are built in `:core-data-base` or above, so `:app-graph` stays as it is. Every `:core-data` test then checks the records it writes, through `TestSession`. Putting the gate at the transport covers queued writes, immediate writes and club writes alike, and the existing `NoDirectPdsWrites` list stays the inventory of who writes.

The check runs in every build, as the user chose. Release builds refuse invalid writes as debug builds do.

*Alternative: check in `OutboxProcessor` only.* That misses the immediate writes (privacy zones, club writes, profile setup) the spec covers.

### 5. Setting `validate` follows whether a PDS can resolve the collection

The gate also sets the flag. It sends `validate = null` (leaves it out) when every collection in the write is one a PDS can resolve, meaning anything outside `app.activitytracker`. It sends `validate = false` otherwise. The default in `Repo.kt` moves to `null` and the gate fills it in, so a caller can't forget. The Spaces `PutRecord` keeps `false`, since a space has no lexicon resolution of its own. When `app.activitytracker` is published and resolvable, the namespace change flips one predicate.

### 6. Tests validate records as the app builds them

`RecordValidationTest` lives in `:app-fixtures`' JVM tests, which can reach the repositories' record builders and the sample states. For each `writtenCollections` entry it validates:
- the records the app builds from the sample states (each repository's `toRecord`/builder over the fixtures' activity, gear, profile, club, trail report and comment samples),
- the least valid record (`:tools-lexicon`'s `Samples`, exposed to tests),
- edge records at each limit: the longest string in bytes and in graphemes (using multi-code-point graphemes), the longest array, every closed enum value, the integer bounds, and one value past each limit, which must fail with the expected rule.

A table maps each collection to its sample builders. A missing entry fails with the collection's name.

Separately, `RecordValidatorTest` in `:core-lexicon-atproto` checks each rule against the atproto interop test vectors (`bluesky-social/atproto-interop-tests` `lexicon/` data-valid and data-invalid cases, vendored with a pin in `lexicons/upstream.json` like the other upstream files, so the upstream watch reports new cases) and against our own cases.

### 7. The outbox records a local refusal apart from a server refusal

When the gate throws `InvalidRecordException`, `OutboxProcessor` treats it as a non-transient refusal: the write is rejected, `rejectedAt` is set, and the same-key holdback applies. It sets `lastError` to the fixed marker `LocalInvalidRecord`, which is distinct from the PDS's own `InvalidRecord` refusal. Only the violation's collection, path and rule are logged, never the value. The upload queue reads that marker to say the app couldn't publish the change ("Couldn't publish this change" in `strings.xml` and the iOS catalog) instead of "Refused by the server". Retry re-runs the gate, so a write fixed by an app update goes out. Reusing `lastError` avoids a Room schema bump.

An immediate write lets the exception surface as each caller already surfaces a refused write (`XrpcException` handling). `InvalidRecordException` extends `XrpcException` with status 400 and error `LocalInvalidRecord`, so no caller changes.

### 8. The AppView validates before indexing and turns an invalid update into a delete

`Indexer.commit` checks the record with the same `RecordSchemas` before `index(...)`, for every collection in `Nsid.indexedCollections`. Repo and space reindexes go through the same `index` path. A space resync rewrites every record, so it checks every one; a repo reindex writes only records new to the index or at a new CID, so it also checks each record it already holds at the same CID (`Indexer.reindexCheck`), counting an invalid one and, in `skip` mode, removing it as a delete would and counting it in the run's `invalid` instead of `unchanged`. Without that, a reindex would never count or drop a record indexed before this change.
- An invalid create is skipped.
- An invalid update runs the delete branch for that URI, so its rows, counts and derived data go as they do on delete.

Each skip increments the Micrometer counter `appview.records.invalid` tagged with `collection` and `rule` (the rule's kind only, so cardinality stays bounded), next to the existing `AppViewMetrics` binders. It also logs a debug line with the URI, path and rule.

Indexed collections that the app doesn't write (other apps' records we read, such as `app.bsky.graph.block`) are validated against their vendored lexicons too, so `RecordSchemas` covers `indexedCollections ∪ writtenCollections`.

`APPVIEW_INVALID_RECORDS` (`skip` by default, `index` as the rollback) is read once at startup.

### 9. The segment importer validates its own writes

`RepoWriter` runs the same check before each write and stops the publish run on an invalid segment, naming the candidate. Every staged candidate goes out as a record, so a bad one is a bug in the importer.

## Risks / Trade-offs

- [A validator bug blocks real saves in release builds] → The interop test vectors, the fixture suite, and the edge cases at every limit run in `check`. Rejected changes stay on the device and the athlete can retry them, so an app update with the fix publishes them.
- [Our own records already in repos fail and vanish from the AppView on the next reindex or update] → Before turning skipping on in production, run the AppView once in a report mode (`APPVIEW_INVALID_RECORDS=index`, which still counts) over a full reindex and read `appview.records.invalid`. Fix the causes, or rewrite the records with a one-off outbox migration, before switching to `skip`.
- [Another app's records we index that are slightly off are dropped] → This is intended: the spec says invalid records aren't indexed. The counter shows the volume per collection.
- [Grapheme counts differ between platforms] → `graphemeCount` already uses each platform's segmentation, as the AppView counts. Edge tests use emoji ZWJ sequences and combining marks on the JVM, and the iOS tests run the same cases.
- [Generated schema code grows every client binary] → Only defs reachable from written and indexed collections are emitted. Check the wasm bundle size before and after, and expect a few tens of KB.
- [`InvalidRecordException` as an `XrpcException` could be retried by generic retry code] → `mayPassIfTried()` treats 400 as final already. A test pins it.

## Migration Plan

1. Land the validator, the generated schemas and the tests, with no gate wired in.
2. Wire the client gate and the outbox marker, and turn on the `validate` flag policy. Clients from then on never send invalid records.
3. Deploy the AppView with `APPVIEW_INVALID_RECORDS=index`, run a reindex on staging, and read the counter. Fix what it finds.
4. Switch the AppView to `skip`, the default. To roll back, set `index` and restart, and the next reindex brings skipped records back (a skipped record isn't held, so the reindex writes it).
