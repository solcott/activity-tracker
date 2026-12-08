# Proposal

## Why

Phase 6 (`core-data-feed`) gave `feed`, layer 4, a module of its own. `profile`, layer 5, is the last single-domain layer: the athlete's own profile and its private details, follows and follow requests, blocks, athlete search, training thresholds and profile saves. It imports only `activity`, `feedstate`, `auth` and the base, and names no domain above it. Once it moves, everything left in `:core-data` is layer 6 (`clubs`, `divesites`, `export`, `gear`, `importsave`, `invites`, `segments`, `sport`, `units`), which can then move against modules that exist.

## What Changes

- **A new module `:core-data-profile`** (`core/data-profile`), beneath `:core-data`. It depends on `:core-data-base`, `:core-data-feedstate`, `:core-data-auth` and `:core-data-activity` (what `profile` imports), and never on `:core-data` or `:core-data-feed`.
- **Files move with `git mv`, packages unchanged:** the 12 files of `data.profile` (`ProfileRepository`, `OwnProfile`, `ProfileSetup`, `ProfileSaves`, `TrainingEdit`, `ProfileTrainingVisibility`, `FollowRequestsRepository`, `PendingFollows`, `BlockRepository`, `AthleteSearchRepository`, `RecentSearches`, `RecentSearchesCleanup`). No import in any other module changes. `:core-data` declares the module with `api`, so presenters and apps change nothing.
- **No test moves.** The four tests of the profile code (`ProfileRepositoryTest`, `ProfileFollowTest`, `ProfileSetupTest`, `FollowRequestsRepositoryTest`) need `FakeAthletePds` and `TestProfiles`, so they stay. The other three tests in the `profile` package test code that isn't moving: `AthleteSpacesTest` tests `:core-data-base`'s `AthleteSpaces`, and `CalendarDateTest` and `ProfileSportsTest` test `:core-model`'s `CalendarDate` and `ProfileSports`. They stay too.
- **`DomainLayersTest` reads the new module** and keeps `profile` at layer 5.
- **`checkModuleBoundaries`:** `:core-data-profile` joins the layer table at layer 5, so it can't depend on `:core-data`, and nothing below it can depend on it.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/module-boundaries`: the `profile` domain has a module beneath `:core-data`, and no domain below it depends on that module.

## Impact

- `settings.gradle.kts` and one new `build.gradle.kts`; `core/data/build.gradle.kts` gains one `api` line.
- 12 main files move. No class, package or signature changes outside the data layer except one line in the boundary rules' layer table.
- `internal` declarations that `:core-data` still uses (`segments` and `units` call into `profile`, and the tests that stay) become public; the compiler names each.
- The Swift export reaches the data layer through `:iosShell`'s signatures, so no export change is expected; the stub check must still pass.
- Docs: `AGENTS.md`, `.agents/rules/data-and-auth.md` and `build-logic.md`.
