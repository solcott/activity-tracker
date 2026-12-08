# Proposal

## Why

Phase 4a (`core-data-domain-cycles`) made `:core-data`'s domains depend on each other in one direction, and `DomainLayersTest` holds that order. Layer 2 is the bottom of the domains: `feedstate`, `account`, `auth`, `moderation` and `recording`. None of them imports a domain above it, so each can leave `:core-data` for a module of its own without a cycle. Doing the bottom layer first lets the later phases (activity, feed, profile, then the rest) each move against modules that already exist, and it gives layer 2 its own build, tests and boundaries.

## What Changes

- **Four new modules beneath `:core-data`,** each depending on `:core-data-base` and never on `:core-data`:
  - `:core-data-feedstate` (`core/data-feedstate`): `FeedState` and the `Local*` overlays.
  - `:core-data-auth` (`core/data-auth`): `auth` and `account` (sign-in, sign-out, the secret ciphers, `LeaveJob`, the account hooks, `AccountRunner`).
  - `:core-data-moderation` (`core/data-moderation`): `ModerationRepository` and `ReportRepository`.
  - `:core-data-recording` (`core/data-recording`): the recording journal, paired sensors and the record figure tiles.
- **Files move with `git mv`, packages unchanged,** so no import in any other module changes. `:core-data` declares each new module with `api`, as it does `:core-data-base`, so presenters and the apps change nothing.
- **Tests move with their code** where they use only the base's test database. Tests that need `FakeAthletePds` or the hook builders in `TestAccountHooks` (which name import saves, exports and clubs) stay in `:core-data`.
- **`DomainLayersTest` reads every module's sources,** so the layers are still held across modules.
- **`checkModuleBoundaries` forbids the new modules** wherever `:core-data` is forbidden, and forbids each of them depending on `:core-data`.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/module-boundaries`: the layer-2 domains each have a module beneath `:core-data`, which no new module depends on.

## Impact

- `settings.gradle.kts` and four new `build.gradle.kts` files; `core/data/build.gradle.kts` gains four `api` lines and may lose dependencies only layer 2 used.
- About 60 main files and their tests move. No class, package or signature changes, so nothing outside the data layer changes except the two build-logic boundary rules.
- `internal` declarations that `:core-data` still uses become public.
- The Swift export lists modules by name: `iosExport` already exports what `:iosShell` names, so a new module is reached through `:core-data`; the stub check must still pass.
