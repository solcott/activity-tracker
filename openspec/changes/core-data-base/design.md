# Design

## Context

### What the domains share

`:core-data`'s packages, and how often each imports the others (commonMain):
- every domain imports `db` (one `AppDatabase`, 7 files, about 1,660 lines) and `di` (`SessionClients`, `AtprotoBindings`);
- they import `activity` for its outbox and own-record helpers. The names most imported from `activity` by other packages:
  - `OutboxWriter` and `OutboxProcessor`, 12 or more files each;
  - `RejectedChange`, `HeldPhotos`, `OutboxPayloads` and `OutboxOperation`;
  - `SelfSetting`, `SelfRecordSaves` and `SettingCache`.
- `di` itself imports `auth.AccountMarks` and `profile.AthleteSpaces`: `SessionClients` builds the session's tier spaces.

The base set holds 30 commonMain files and about 4,100 lines:
- `db/`, `di/` and `activity/Outbox*.kt`;
- in `activity/`: `RejectedChanges`, `UploadLog`, `Places`, `SelfRecords`, `SelfRecordSaves`, `SelfSetting`, `SettingCache` and `RecordMerge`;
- `profile/AthleteSpaces` and `auth/AccountMarks`;
- the root `OutcomeOf`, `PagesRead`, `AreaRead`, `OwnBlobs` and `MapStates`.

Of the names it uses, only these live outside it:
- **`OutboxOperations.kt`:** `SessionOutboxOperations` takes `ActivityMoves`, `GearSaves`, `ProfileSaves`, `GearDefaults`, `GearCollections` and `SelfRecordSaves` by name. Each is lazy, because some operations need the processor themselves.
- **`RejectedChanges.kt`:** when the athlete discards a refused `put` or `delete`, `forget` clears what it laid over the screens:
  - `FeedRepository`'s rewrites, deletes, local reposts and comments;
  - `LocalLikes`;
  - the feed's cached views, which it reloads.

  It classifies a refused write's kind by collection, using `Nsid` only.
- **`OutboxPacer.kt`:** it reads `ActivityRepository.pendingWrites` and calls `syncRun`.

The base set has 46 `internal` declarations, and 34 of them are used by domain files. Most are `Places.kt`'s `SessionClients` extensions (`readOwn`, `writeOwn`, `deleteOwn`, `listOwn`, `selfSpace`, `placeOf`, `requireSpacesFor` and others), plus `SelfSetting`, `SettingCache`, `UploadLog`, `OutboxPayloads`, `readPages` and `readArea`.

Platform files that belong to the base:
- `db/DatabaseBindings.*` (Android, JVM, iOS and wasm);
- `db/Sql.nonWeb.kt`, `db/Sql.wasmJs.kt`;
- `di/HttpBindings.*`;
- `OutcomeOf.{jvm,ios,wasmJs}.kt`;
- `di/DesktopAppDirs.kt` (JVM), which the JVM HTTP and database bindings read, and the JVM test helper `db/TestDatabase.jvm.kt`.

`di/TestSession.kt` stays in `:core-data`: it builds a session over `auth.RoomOAuthStore` and `InMemorySecretCipher`, and only domain tests use it.

Room's setup is in `core/data/build.gradle.kts`:
- the KSP compiler on five targets;
- `room3 { schemaDirectory("schemas") }`;
- a guard that fails a KSP run that generated no `AppDatabaseConstructor`.

The generated schemas are in `core/data/schemas`, which `.agents/hooks/guard-edits.sh` protects.

## Goals / Non-Goals

**Goals:**
- The base module compiles with no `:core-data` on its classpath.
- Every type keeps its package.
- No file outside `:core-data` and `:core-data-base` changes, apart from build logic, hooks and docs.

**Non-Goals:**
- Making the moved helpers' API nicer, or narrowing what is public beyond making `internal` public where it has to be.
- Moving tests other than what the base's own code needs: a domain test that uses base code stays in `:core-data`, which sees the base.

## Decisions

### 1. One database, all entities in the base

`AppDatabase` keeps every entity and DAO and moves whole to the base. Room needs every entity in its `@Database` class, and its schema JSON and auto-migrations describe one database. A domain-owned entity would need a database class assembled above the domains: a module that depends on all of them, which is the god module again.

- **Alternative considered:** per-domain entities with the `@Database` declared in an aggregating module. Rejected: it moves schema history, makes migrations span modules, and gains nothing until phase 4. Phase 4 can still revisit it.
- **What stays the same:** the database file name and schema version 19 don't change, and its schemas move with `git mv` to `core/data-base/schemas`, so Room sees the same history.

### 2. Operation kinds are a map multibinding

`OutboxOperation` and `OutboxOperations` move to the base. `SessionOutboxOperations` changes:
- it takes `Map<String, Provider<OutboxOperation>>`, keyed by each kind's `KIND`;
- each operation class contributes itself with `@ContributesIntoMap(SessionScope::class)` and `@StringKey(KIND)`.

`Provider` keeps today's laziness: a kind is made when a row of it is first applied, which matters because `ActivityMoves` writes through the processor. A session with no contributions gets an empty map (`@Multibinds(allowEmpty = true)`), as tests that queue only `put` and `delete` do today with `OutboxOperations.None`.

- **Alternative considered:** a `Set<OutboxOperation>`. Rejected: a set builds every element when it is injected, which would make the processor build every kind up front, a dependency cycle through `ActivityMoves`.
- **To confirm while implementing:** Metro 1.6.1 supports `Provider`-valued map multibindings. If it doesn't, use `Map<String, Lazy<OutboxOperation>>` or a contributed factory interface, and note it here.

### 3. Discarding calls contributed handlers

The base gets `fun interface OutboxDiscards { suspend fun forget(row: OutboxEntity): List<AtUri> }`, which returns the activities whose cached views should be read again.

`RejectedChanges` takes `Set<OutboxDiscards>`. For a discarded `put` or `delete` row, it calls each handler and merges the activities they return. The feed's caches are then reloaded by a handler, not by `RejectedChanges`:
- `:core-data`'s feed package contributes the one handler;
- it does what `forget` does today for rewrites, deletes, reposts, comments and likes;
- its `feed.reloadCached` call moves into that handler too.

Operations keep their own `OutboxOperation.discarded`. The hold-key logic, `retry`, and the kind classification by collection stay in `RejectedChanges`.

- **Alternative considered:** an event flow from the base that the feed collects. Rejected: discard must finish clearing before it returns, and the screens rely on that ordering.

### 4. `OutboxPacer` stays in `:core-data`

It schedules activity sync over `ActivityRepository`, so it is activity code that reads the outbox's pacing. Moving it would mean inverting `pendingWrites` and `syncRun` for no gain.

### 5. Shared helpers go public; tier spaces and account marks go with the session

The 34 `internal` declarations that domains use become public. The other 12 stay `internal`. KMP has no friend modules across Gradle projects.

`AthleteSpaces` and `AccountMarks` move to the base under their packages (`data.profile`, `data.auth`), because `SessionClients` builds them. Both depend on nothing else outside the base.

### 6. Module setup

The module is `:core-data-base` at `core/data-base`, with plugins `activitytracker.kmp.library`, serialization, KSP, Room and Metro.

Its dependencies:
- **`api`:** `:core-atproto`, `:core-model`, `dataresult`, `dataresult-uistate` and `room-runtime`, for what its public signatures name.
- **Other platform dependencies:** whatever the moved files use. On non-web targets that includes `sqlite-bundled` and, if a moved file uses it, `cryptography-core`. On wasm it includes `:web-sqlite-worker`.

Room's KSP lines, `room3 { }` and the `AppDatabaseConstructor` guard move from `core/data/build.gradle.kts` to the base's build script, so `:core-data` stops applying Room and KSP. If a domain file still needs a KSP processor, `:core-data` keeps that processor and only Room's lines move. `:core-data` adds `api(projects.coreDataBase)` and drops whatever only the base used.

Only `:core-data` names the base, so the presenter convention, `:app-common-presenter`, `:app-common-ui`, the shells and `:iosShell` see it through `:core-data` and stay unchanged.

### 7. Boundary rules

`ModuleBoundaries.kt` gets `CORE_DATA_BASE = ":core-data-base"`. Each rule that names `:core-data` adds it:
- **API modules:** may depend on neither.
- **Design-system modules:** may depend on neither.
- **The base itself:** never depends on `:core-data`.

Gradle would refuse that last dependency as a cycle anyway, but the rule names the cause. `:core-model`'s rule already forbids every project module but three.

## Risks / Trade-offs

- **Metro aggregation:** contributions in a new module must reach the graphs. → Each app graph aggregates through `:core-data`'s `api`, as it does for `:core-atproto`'s bindings. Confirm by running every target's app graph: the full `check`, the iOS build and the screenshot tests.
- **Ordering:** a handler set could run in a different order from today's inline code. → The feed's one handler keeps today's order inside it, and `RejectedChanges` merges the URIs, so the order between handlers doesn't matter.
- **Room KSP cache bug:** the "no `AppDatabaseConstructor`" bug could recur in the new module. → The guard moves with it.
- **Moved files and baselines:** moved files lose their detekt baseline entries. → Run `detektBaseline` for both modules, and never hand-edit the baselines.
- **Wider API:** the public surface grows by the 34 helpers, which any `:core-data` dependent can now call. → Accepted for now: phase 4's domain modules need them public anyway, and presenters already see all of `:core-data`.
