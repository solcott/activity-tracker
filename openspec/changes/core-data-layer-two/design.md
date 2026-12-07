# Design

## Context

Observed on the code after phase 4a (`core-data-domain-cycles`):

| Package | Main files | Main lines | Depends on besides `:core-data-base` |
|---|---|---|---|
| `feedstate` | 12 | 930 | lexicon, model |
| `account` | 1 | 72 | none |
| `auth` | 16 (7 of them platform ciphers and key stores) | 1,314 | atproto OAuth, `:core-location` (`ActivityRecorder`, `RecordingState`), cryptography, java-keyring (desktop), Android keystore |
| `moderation` | 2 | 100 | atproto, lexicon |
| `recording` | 4 | 227 | `:core-location`, `:core-sensors` |

- No layer-2 main source imports a name that is still in `:core-data` (checked by resolving every `data.*` import against the declarations of `:core-data`, `:core-data-base` and `:core-model`). The cross-domain edges that remain are all upward, through the hooks phase 4a added, so nothing needs inverting.
- `auth/TestAccountHooks.kt` (jvmMain) builds the cleanup and pending-work sets from import saves, exports, clubs and uploads. It names layer-6 domains, so it can't move; it stays in `:core-data` under the same package.
- `TestSession.kt` and `FakeAthletePds` (jvmTest) need `auth` plus the domains, so they stay too. Of the layer-2 tests, `SignUpHostsTest`, `RoomOAuthStoreTest`, `DesktopSecretCipherTest`, `ModerationDecisionTest`, `RoomPairedSensorsTest` and `RoomRecordingJournalTest` use only the base's `inMemoryDatabase`; `AuthRepositoryTest`, `AuthCoordinatorTest` and `LeaveJobTest` use `testAccountCleanups` (and `LeaveJobTest` `FakeAthletePds`), so they stay. `ReportRepositoryTest`, `GrantStatusTest` and `LeftElsewhereTest` are root-package tests that need `FakeAthletePds`; they stay.
- Phase 3's `:core-data-base` is the model for the build script, for `api` re-export from `:core-data`, and for making `internal` declarations public.

## Goals / Non-Goals

**Goals:**
- Each layer-2 domain builds and tests apart from `:core-data`.
- No import, package or signature changes outside the data layer.
- The layer order and the new module edges are held by `check`.

**Non-Goals:**
- Moving activity, feed, profile or any higher domain (later phases).
- Changing any behavior, schema or Room database.
- Splitting `TestAccountHooks`, `FakeAthletePds` or other fixtures.

## Decisions

### 1. Four modules, not one

`feedstate`, `auth` (with `account`), `moderation` and `recording` get one module each, as `core-data-base` did for the plumbing. They share no code, they differ in dependencies (`auth` needs the cryptography libraries and the desktop and Android key stores; `recording` needs sensors), and the later phases' modules will want to depend on exactly the one they use (`activity` on `feedstate`, `account` on `auth`). One module for all five would keep each dependent compiling the others.

*Alternative:* a single `:core-data-session`. Fewer build files, but a dependent of `moderation` rebuilds when `auth`'s key store changes, and the split would have to be redone in phase 5.

### 2. `:core-data` re-exports them with `api`

`:core-data` declares each with `api(projects.coreData…)`, so every presenter, the host and the apps keep depending on `:core-data` only. Their `-api` and design-system modules still can't see `:core-data` or the new modules.

### 3. `internal` becomes public where `:core-data` uses it

Same as phase 3: a declaration marked `internal` that code staying in `:core-data` calls is made public. The compile names each one. No other visibility changes.

### 4. Only base-only tests move

A test moves when it needs nothing but the base's test database. The rest stay with their fixtures. The two test counts must sum to today's.

### 5. `DomainLayersTest` reads every data module

It collects sources from `core/data` and from the four new roots (and `core/data-base`, whose imports it ignores as today). The layer table and its checks don't change. A new module's package that is not in the table fails as an unknown package already does.

### 6. Boundary rules

`ModuleBoundaries.kt` gains `CORE_DATA_FEEDSTATE`, `CORE_DATA_AUTH`, `CORE_DATA_MODERATION` and `CORE_DATA_RECORDING`, all joining `DATA_LAYER`, so they are forbidden wherever `:core-data` is. Each of them is also forbidden from declaring `:core-data` or another of the four. `ModuleBoundariesTest` gets a case for each rule.

### 7. Swift export

`iosExport` exports `:iosShell` whole and reaches the data layer only through its signatures, so the move changes nothing for Swift if the packages and types stay. The stub check (`checkSwiftExportStubs`) and the iOS build are run to confirm; if one of the moved types turns into a stub, the new module is added to the build script the way `iosExport/build.gradle.kts` documents.

## Risks / Trade-offs

- **Room, Metro and KSP per module.** `auth` and `recording` contribute Metro bindings and read DAOs from the base. Metro generates contributions per module, and the graph modules aggregate by dependency, so a missing `api` line leaves a binding out silently. Mitigation: `:composeApp:jvmTest` builds the real session graph, and the tasks run it after each module moves.
- **Platform source sets.** `auth` has files in `androidMain`, `iosMain`, `nonWebMain`, `jvmMain` and `wasmJsMain`; the new module's build script must configure the same targets and dependencies (`java-keyring`, `cryptography`) or one target fails to compile. Mitigation: compile every target after `auth` moves, as phase 3 did.
- **Test-only helpers named by package.** `TestAccountHooks` stays in `:core-data` under `data.auth`, a package its own module also uses. Two modules holding one package is legal on every target here but is a trap for the layer test; its layer table is by package, so it holds.
- **Churn in tests.** Fixtures in other modules import these packages, which are unchanged, so none of them edit.
