# Proposal

## Why

Phase 3 (`core-data-base`) gave the data layer's plumbing a module of its own. Phase 4 is meant to move each domain out of `:core-data` into a module of its own, but Gradle refuses cycles between modules, and the domains still import each other in both directions:
- `activity` imports `feed`, `segments`, `profile`, `clubs`, `importsave`, `sport` and `streams`, and each of those reaches `activity` back, directly or through `feed`.
- `auth` imports `activity`, `clubs`, `export`, `importsave`, `profile` and `segments`, so that sign-out and leaving can clean up after each domain, and `clubs` imports `auth` back.
- `feed`'s `FeedRepository` holds both the session's local overlays (pending likes, comments, blocks, rewrites, deletes, held photos), which every domain writes to, and the timeline reads, which depend on `activity`.

This change breaks those cycles inside `:core-data`, so the domains depend on each other in one direction. The next phase can then move them one module at a time.

## What Changes

- **Domain-neutral helpers move down to `:core-data-base`.** These are the photo upload helpers (`NewPhoto`, `HeldPhotos`, `SessionClients.upload`, `mediaViews`) and `undoingOnFailure`. Today they're filed under `activity`, which is why `clubs`, `feed`, `gear`, `profile` and `segments` import `activity` at all. As in phase 3, they move with `git mv` and keep their package, so no import changes.
- **The feed's local overlays get a package of their own, below `activity`.** This is a new `feedstate` package holding:
  - the `Local*` overlays, `CommentCountMoves`, `InteractionSubject` and the cached-view updates;
  - the reads `activity` needs: one activity view, its streams, and the athlete's own views in a time range.

  `FeedRepository` stays in `feed`, above `activity`, and reads the same overlays.
- **`sport` moves above `feed`.** `RecentActivityTypes` reads the athlete's cached activities through `FeedRepository`. `activity` keeps only the call that remembers a published type, through an interface `sport` implements, like the other inversions below.
- **`streams` folds into `activity`.** `StreamAnalytics` (one file) and `CombinedRoute` import each other, and only `activity` uses `StreamAnalytics`.
- **What `activity` calls in higher domains is inverted.** `activity` declares small interfaces, and the higher domains contribute their implementations through Metro:
  - segment tracks: putting, deleting and marking a track, and the stale-track sweep, which `segments` implements;
  - the club feed defaults for a new activity, which `clubs` implements;
  - the import-save rows in the upload queue and cancelling a save, which `importsave` implements;
  - remembering a published activity type, which `sport` implements;
  - the profile's training visibility, which `profile` implements. `TrainingNarrowing` moves to `activity`, which already implements it.
- **`auth` stops naming domains.**
  - Sign-out, the end of a session and leaving the app run a contributed set of per-account cleanups.
  - The sign-out check asks a contributed set whether any work is still pending.
  - A sign-in redirect goes to a contributed handler, so `AuthCoordinator` no longer names `ClubSignIns`.
  - `export`, `importsave`, `clubs`, `profile`, `segments` and `activity` contribute their own parts.
- **A test holds the order.** A JVM test in `:core-data`, with no new dependency, declares the domains' layers and fails when a file imports a domain in its own layer or one above it. It names the file and the import. The order is: base helpers, then `feedstate`, `account`, `auth`, `moderation` and `recording`; then `activity`; then `feed`; then `profile`; then every other domain; then the test-support graphs.
- **Out of scope:**
  - moving any domain into a module of its own (phase 4b and later);
  - any change to behaviour, storage or the screens;
  - the presenters' imports, beyond the package renames above.

## Capabilities

### New Capabilities

(none)

### Modified Capabilities

- `dev/module-boundaries`: adds a requirement that the data layer's domains depend on each other in one direction, enforced by a test, with sign-out cleanup and higher domains' hooks contributed rather than called by name.

## Impact

- **`core/data`:** most of its domain packages change, but only imports, constructor parameters and the bindings in each domain's Metro contributions. `FeedRepository` splits into `feedstate` and `feed`. `streams` folds into `activity`.
- **`core/data-base`:** gains the photo and undo helpers, with their packages unchanged.
- **Presenters, `:app-common-presenter`, the shells and `:app-graph`:** imports change only where they name `TrainingNarrowing`, `StreamAnalytics` or a `Local*` overlay type. `FeedRepository` keeps forwarding its overlay properties, so code that reads them through it doesn't change.
- **Tests:** tests that build `FeedRepository`, `ActivityRepository`, `ActivityManager`, `AuthRepository` or `LeaveJob` by hand pass the new collaborators. The test-support graphs (`TestSession`, `TestClubSessions`) follow.
- **Trail stewards:** that change is in progress on `main` and edits `clubs` (`ClubRepository`, `ClubSpacePolicies`, `ClubTrailRepository`) and `segments/TrailReports.kt`. Merge `main` in before applying this change, and do the `clubs` and `segments` tasks last.
