# Spec Delta

## MODIFIED Requirements

### Requirement: Lexicon JSON is linted
The build's `check` SHALL lint every lexicon file under `lexicons/` with a pinned lexicon linter and fail, naming the file and the finding, on any error-level finding. A vendored upstream file MAY be excluded from the lint only by name, with a reason, in one list; the app's own lexicons SHALL NOT be excluded, and a vendored file SHALL NOT be edited to satisfy the linter.

#### Scenario: A malformed lexicon fails the check
- **WHEN** a lexicon file has a def whose `type` is not a lexicon type
- **THEN** `check` fails and names that file and finding

#### Scenario: Clean lexicons pass
- **WHEN** every lexicon file is well formed
- **THEN** the lint step passes and `check` goes on

#### Scenario: An upstream file the linter rejects
- **WHEN** a vendored `com.atproto` lexicon has an error-level finding and is listed in the exclusions with a reason
- **THEN** the lint step passes, and the file is still byte for byte the pinned upstream copy

#### Scenario: Excluding one of ours
- **WHEN** someone lists an `app.activitytracker` lexicon in the lint exclusions
- **THEN** `check` fails and names the file

## ADDED Requirements

### Requirement: Vendored lexicons are verbatim copies
Every lexicon file copied from an upstream source SHALL be byte for byte the file at the source's pin, and the manifest SHALL hold each such file's hash. `./gradlew check` SHALL fail, naming the file, when a vendored file's content differs from its manifest hash, when the manifest lists a file that isn't there, or when a file under a vendored source's directory isn't listed. It SHALL need no network access.

#### Scenario: A hand edit to an upstream lexicon
- **WHEN** someone changes a description in `lexicons/community/lexicon/calendar/event.json`
- **THEN** `./gradlew check` fails, names the file and says vendored files are changed only by a bump

#### Scenario: A file added beside the vendored ones
- **WHEN** someone adds `lexicons/org/atgrp/extra.json` and the manifest doesn't list it
- **THEN** `./gradlew check` fails and names the file

#### Scenario: Untouched copies
- **WHEN** every vendored file matches its manifest hash
- **THEN** the check passes, offline

### Requirement: Upstream lexicons the app calls are vendored
The `com.atproto.*` and `app.bsky.*` lexicons the app uses, with the defs they reference, SHALL be vendored verbatim, each namespace from its canonical repository (`bluesky-social/atproto`, `bluesky-social/bsky`) at one pinned commit. The drift check SHALL compare their hand-written Kotlin with them, and SHALL fail, naming the NSID, when the Kotlin describes a `com.atproto.*` or `app.bsky.*` method, record or type that has no vendored lexicon.

#### Scenario: A field missing from a hand-written atproto type
- **WHEN** the vendored `com.atproto.repo.putRecord` has an input property the hand-written descriptor's input lacks, and no override declares it
- **THEN** the drift check fails and names the method and the property

#### Scenario: Calling a method that isn't vendored
- **WHEN** someone adds a hand-written descriptor for `com.atproto.repo.listMissingBlobs` without vendoring its lexicon
- **THEN** the drift check fails and names `com.atproto.repo.listMissingBlobs`

#### Scenario: The atproto Kotlin stays hand-written
- **WHEN** the `com.atproto` lexicons are vendored
- **THEN** their Kotlin is still written by hand, the generator produces nothing for them, and no atproto SDK is added

### Requirement: Vendored lexicons' pins live only in the manifest
A vendored lexicon directory SHALL keep its source's license and point to the manifest for its pin, and no lexicon README, Kotlin comment or other file SHALL name the upstream commit a vendored lexicon was copied from.

#### Scenario: A pin written in Kotlin
- **WHEN** someone opens the Atmosphere Groups Kotlin mirror
- **THEN** its comment points to the manifest and names no commit

#### Scenario: A pin after a bump
- **WHEN** for-my.space is bumped to a new commit
- **THEN** only the manifest's entry changes to name it, and the README is unchanged
