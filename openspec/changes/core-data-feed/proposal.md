# Proposal

## Why

Phase 5 (`core-data-activity`) gave `activity`, layer 3, a module of its own. `feed`, layer 4, is the next domain up: it reads the timeline, posts, quotes and the athlete's own activities, imports only `activity`, `feedstate` and the base, and names no higher domain. Five domains in `:core-data` (`clubs`, `gear`, `invites`, `segments`, `sport`) import `feed` today, so a module of its own lets each of them build against the feed's reads without recompiling the rest of `:core-data`, and it lets `profile` and the layer-6 domains move against modules that exist.

## What Changes

- **A new module `:core-data-feed`** (`core/data-feed`), beneath `:core-data`. It depends on `:core-data-base`, `:core-data-feedstate` and `:core-data-activity` (what `feed` imports), and never on `:core-data`.
- **Files move with `git mv`, packages unchanged:** `FeedRepository`, `FeedDiscards`, `OwnActivitySearch`, `QuotePosts` and `ActivityFilter`. No import in any other module changes. `:core-data` declares the module with `api`, so presenters and apps change nothing.
- **Tests move only where they need none of `:core-data`'s fixtures:** `ActivityFilterTest`. The rest of the feed's tests (`FeedStateTest`, `TimelinePostsTest`, `QuotePostsTest` and so on, about 25) need `FakeAthletePds` or the signed-in test session and stay. `TestComments.kt` (`jvmMain`, the `Test*` helper `fakeGetComments`) stays too, under the same package.
- **`DomainLayersTest` reads the new module** and keeps `feed` at layer 4.
- **`checkModuleBoundaries`** gains `:core-data-feed`: forbidden wherever `:core-data` is, never depending on `:core-data`, and not depended on by the base, the bottom-layer modules or `:core-data-activity`.

## Capabilities

### New Capabilities

### Modified Capabilities
- `dev/module-boundaries`: the `feed` domain has a module beneath `:core-data`, and no domain below it depends on that module.

## Impact

- `settings.gradle.kts` and one new `build.gradle.kts`; `core/data/build.gradle.kts` gains one `api` line.
- 5 main files and one test move. No class, package or signature changes outside the data layer except the boundary rules in `build-logic`.
- `internal` declarations that `:core-data` still uses (`clubs`, `gear`, `invites`, `segments`, `sport` and `profile` call into `feed`) become public; the compiler names each.
- The Swift export reaches the data layer through `:iosShell`'s signatures, so no export change is expected; the stub check must still pass.
- Docs: `AGENTS.md`, `.agents/rules/data-and-auth.md` and `build-logic.md`.
