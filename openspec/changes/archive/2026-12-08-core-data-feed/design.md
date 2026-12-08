# Design

## Context

Observed on the code after phase 5 (`core-data-activity`):

| | Files | Lines |
|---|---|---|
| `feed` main (`commonMain`) | 5: `FeedRepository`, `FeedDiscards`, `OwnActivitySearch`, `QuotePosts`, `ActivityFilter` | 1,086 |
| `feed` test helper (`jvmMain`) | 1: `TestComments.kt` | |

- What `feed` imports from `data.*`: `feedstate` (17 imports), `activity` (12), `di` and `db` (the base) and `readPages`, `outcomeOf`, `outcomeFlow` and `cachedOutcomes` (the base). It imports no declaration that `:core-data` still holds and no domain above layer 4; the upward edges are the hooks earlier phases added. `feed` does not import `profile`, though the layer table puts `profile` above it.
- Who calls `feed`: one file each in `clubs`, `invites`, `segments` and `sport`, two in `gear`. They stay in `:core-data` and need the declarations they use public.
- Tests. Moves: `ActivityFilterTest` (no fixture). Stays: the other feed-related tests (`FeedStateTest`, `FeedOutcomesTest`, `FilteredFeedTest`, `OwnActivitySearchTest`, `QuotePostsTest`, `Timeline*Test`, `PostInteractionsTest`, `PostRepostsTest`, `CommentPagesTest` and the rest), because each uses `FakeAthletePds`, `signedInTestSession` or `TestProfiles`. `TestComments.kt` is a `Test*` helper in `jvmMain` that the layer test already treats as test support, and only those tests use it, so it stays.
- Phases 3 to 5 are the model: the build script, the `api` re-export, making `internal` declarations public.

## Goals / Non-Goals

**Goals:**
- `feed` builds and tests apart from `:core-data`.
- No import, package or signature changes outside the data layer.
- The new edge is held by `check`.

**Non-Goals:**
- Moving `profile` or the layer-6 domains (later phases).
- Changing behavior, the schema or the Room database.
- Extracting `FakeAthletePds` or the signed-in test session so the feed's own tests can move (a separate piece of work).

## Decisions

### 1. One module, `:core-data-feed`

`feed` is one domain of five files that call each other. It depends on `:core-data-base`, `:core-data-feedstate` and `:core-data-activity` with `api` (their types appear in its signatures; the compile settles each).

### 2. `:core-data` re-exports it with `api`

As for the other modules, so presenters, the host and the apps keep depending on `:core-data` only.

### 3. `internal` becomes public where `:core-data` uses it

The callers above are in `:core-data`. A declaration marked `internal` that code staying there calls is made public; the compile names each. No other visibility changes.

### 4. Only fixture-free tests move

The test counts of the two modules must sum to today's (`:core-data` 1,018 and `:core-data-activity` 161 and the four lower modules' 57, `:composeApp` 55 unchanged, plus any test this change adds).

### 5. The layer test reads the module

`DomainLayersTest.loadAll` reads every `core/data-*` module but the base, so `core/data-feed` is read without a loader change. A violating-file case from the new module's path is added.

### 6. Boundary rules

`ModuleBoundaries.kt` gains `CORE_DATA_FEED`, which joins `DATA_LAYER` (so the API modules and the design system are kept off it). It is forbidden from declaring `:core-data`; the base, the bottom-layer domain modules and `:core-data-activity` are forbidden from declaring it. `ModuleBoundariesTest` gets a case for each.

### 7. Swift export

`iosExport` reaches the data layer through `:iosShell`'s signatures, so the move changes nothing for Swift if packages and types stay. The iOS build and the stub check confirm it.

## Risks / Trade-offs

- **The module is small.** Five files and one moved test: the gain is `clubs`, `gear`, `invites`, `segments` and `sport` no longer recompiling the feed with the rest, and a clean edge for `profile` and the layer-6 phases. `profile` (12 files, 1,378 lines) does not import `feed`, so it could move in the same phase; it is kept apart here, as planned.
- **Session graph.** `FeedRepository` is injected across the session graph. A missing `api` line would leave a binding out silently. Mitigation: `:composeApp:jvmTest` builds the real graph, and the emulator run uses it.
- **Test coverage in the new module is thin** (one test) until the fixtures are extracted.
- **Build cache.** The first build after the move is cold for `:core-data` and `:core-data-feed`.
