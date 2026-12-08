# Proposal

## Why

Every screen contract, meaning `:app-common-api` and each feature's `-api` module, depends on `:core-data` with `api`. So every contract, every UI module behind one, and every Swift-exported contract sees Room, the outbox, OAuth sessions and every repository. Yet the contracts use almost none of that:
- `SessionScope`, a plain marker interface, in 64 places;
- about 50 small value types that happen to sit in repository files: upload queue views, moderation decisions and report reasons, auth grant, sign-up and leave types, club invites and answers, profile detail groups, trim results, export files.

Phase 1 (`core-model-extract`) gave pure models a module of their own. This is phase 2: give the contracts' types the same home, so the contract modules stop seeing the data layer.

## What Changes

- **Into `:core-model`, packages unchanged:** `SessionScope` and every type the contract modules name from `:core-data`. Types declared in repository files move into files of their own in the same package, unchanged.
- **One rename:** `AuthCoordinator.Status` is nested in a repository class, so it can't move as it is. It becomes the top-level `AuthStatus`. Kotlin and Swift callers follow, including the one Swift reference.
- **Behaviour the contracts use moves out of repositories:**
  - `ReportRepository.MAX_NOTE_LENGTH` becomes `ReportLimits.MAX_NOTE_LENGTH`.
  - `ClubEventRepository.zoneOf` and its default length become `ClubEventTimes`.
  - `PostView.isPending` and `PENDING_CID` move along with the post types that read them.

  The repositories read those new homes.
- **`ExportArchive` stays a class the contracts hold,** but writes through a small interface in `:core-model`. `:core-data`'s `ArchiveZipper` implements that interface, so the contract holds no zipper.
- **`UiError.of(kind, Throwable)` leaves `:app-common-api`.** It maps atproto exceptions with `toDataError`, which needs the atproto client. It becomes a companion extension in `:app-common-presenter`, so `UiError.of(kind, e)` reads the same at every call site, all of them presenters.
- **Modules that use the data layer depend on it themselves:**
  - `:core-data` moves from `:app-common-api`'s dependencies to the presenter convention, `:app-common-presenter`, `:app-common-ui` (held photos, export writing), `:app-fixtures`, `:app-host` and `:iosShell`.
  - Feature UI modules don't get `:core-data` any more.
- **`checkModuleBoundaries` fails an API module that depends on `:core-data` or `:core-atproto`.** That includes `:app-common-api`.
- **Out of scope:**
  - the base data module (database, outbox, DI wiring);
  - per-domain data modules;
  - taking `:app-common-ui` or `:app-fixtures` off `:core-data`;
  - renaming packages.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/module-boundaries`: "Features meet only through API modules" changes. An API module, the shared contracts included, depends on the pure model module, the lexicon, the location types, the activity file readers and the text field state module, and never on the data layer or the atproto client. A state that holds a data-layer value now finds it in the pure model module. (The existing "Pure models live apart from the data layer" requirement already covers the moved types, since they hold no state, storage, network access or injection.)

## Impact

- **Code:**
  - about 20 `:core-data` files are split, with their value types moving to `core/model`;
  - `UiError.kt` (`:app-common-api`) and a new extension in `:app-common-presenter`;
  - `AuthCoordinator` and its callers, for the rename;
  - `ReportRepository` and `ClubEventRepository`;
  - `ExportArchive` and `ArchiveZipper`.
- **Build:**
  - `app/common/api`, `app/common/presenter`, `app/common/ui`, `app/fixtures`, `app/host` and `iosShell` build scripts;
  - `FeatureConventionPlugins.kt` (the presenter convention);
  - `ModuleBoundaries.kt` and its test.
- **iOS:**
  - one Swift reference to `AuthCoordinator.Status`;
  - the Swift spelled names of moved types are unchanged, since their packages don't change;
  - `checkSwiftExportStubs` must still pass.
- **Unaffected:** runtime behaviour, the Room schema, the AppView, lexicons and screenshots.
