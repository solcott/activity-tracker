# Proposal

## Why

`:core-data` holds about 25,000 lines across a dozen domains: activities, clubs, segments, gear, profile, feed and more. Every domain also relies on the same plumbing:
- the Room database;
- the outbox that writes to the PDS;
- the session's clients;
- the helpers that read and write the athlete's own records and spaces.

Phase 2 (`contracts-off-core-data`) took the screen contracts off the data layer. Phase 3 gives that plumbing a module of its own, so that a later phase can split the domains into modules of their own, each depending only on it. Today the plumbing sits in `db/`, `di/` and a dozen files filed under `activity/`. Two of its parts name domains directly:
- the outbox's operation registry names activity moves, gear and profile saves;
- discarding a refused write calls the feed's caches by name.

So the plumbing can't move as it is.

## What Changes

- **New module `:core-data-base` (`core/data-base`):** the plumbing moves in with `git mv`, packages unchanged:
  - **The Room database:** `AppDatabase`, every entity and DAO, its migrations and the platform builders. Its Room schemas move with it, so the database file and schema version don't change.
  - **The session plumbing:** `SessionClients` and the HTTP bindings per platform.
  - **Two shared pieces it needs:** `AthleteSpaces` (the athlete's tier spaces) and `AccountMarks`.
  - **The outbox:** its writer, processor, payloads, operations, pacing, refused changes and upload log.
  - **The own-record helpers:** `Places.kt`'s space and record helpers, the self records and settings with their cache, and `RecordMerge`.
  - **The read helpers:** `OutcomeOf`, `PagesRead`, `AreaRead`, `OwnBlobs` and `MapStates`.
  - **The test helpers other tests build on:** `TestDatabase` and `TestSession`.
- **The outbox names no domain:**
  - Each kind of queued operation is contributed to a map from the domain that owns it. The registry reads that map and still makes each kind only when a row of it is first applied.
  - When the athlete discards a refused write, the feed's caches are cleared by a handler the feed contributes, not by `RejectedChanges` calling them.
- **`internal` becomes public:** about 30 `internal` helpers that domains call are made public, since domains are now in another module.
- **`:core-data` depends on `:core-data-base` with `api`.** Every current user of `:core-data` keeps seeing the same types, so nothing outside the two modules changes.
- **`checkModuleBoundaries`** fails these, as it does for `:core-data`:
  - `:core-data-base` depending on `:core-data`;
  - an API module depending on `:core-data-base`;
  - a design-system module depending on `:core-data-base`.
- **Docs, rules and hooks follow:**
  - the generated-schema guard and the data-layer rule's paths cover `core/data-base`;
  - `AGENTS.md` names the module.
- **Out of scope:**
  - per-domain data modules (phase 4);
  - renaming packages;
  - `OutboxPacer`, which schedules activity sync and stays in `:core-data`;
  - any change to the database schema or the outbox's behaviour.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/module-boundaries`: a new requirement adds the base data module, holding the database, the outbox, the session's clients and the own-record helpers. It depends on no domain, the data layer depends on it, and API and design-system modules depend on it no more than on the data layer.

## Impact

- **Code:**
  - about 30 files (about 4,100 lines) move from `core/data` to `core/data-base`, with their platform files (`DatabaseBindings`, `HttpBindings`, `Sql`) and test helpers;
  - `SessionOutboxOperations` becomes a map multibinding;
  - `ActivityMoves`, `GearSaves`, `ProfileSaves`, `GearDefaults`, `GearCollections` and `SelfRecordSaves` contribute themselves;
  - `RejectedChanges` calls contributed discard handlers, and the feed contributes one.
- **Build:**
  - new `core/data-base/build.gradle.kts` with Room, KSP and Metro, and `settings.gradle.kts`;
  - `core/data/build.gradle.kts` loses Room's KSP setup and `room3 { }`;
  - `ModuleBoundaries.kt` and its tests;
  - each moved file's detekt baseline entries, through `detektBaseline`.
- **Tooling:** `.agents/hooks/guard-edits.sh` (generated schemas), `.agents/rules/data-and-auth.md` (paths), `AGENTS.md`.
- **iOS:** no Swift change is expected, since packages are unchanged and `:iosShell` reaches the base through `:core-data`. `checkSwiftExportStubs` must still pass.
- **Unaffected:** runtime behaviour, the database file and schema version, the outbox's rows and order, the AppView, lexicons and screenshots.
