# Proposal

## Why

The app builds on lexicons and services it doesn't own: Lexicon Community's calendar and location lexicons, for-my.space's shared activity, the Atmosphere Groups spec, Bluesky's `com.atproto.*` and `app.bsky.*`, and the PDS, Ozone and group-host images. We copy and pin them carefully, but nothing tells us when upstream moves, so every bump so far started because someone happened to look. We're behind right now: Lexicon Community's `main` (`b756f8f4`) has added a place to `calendar.event` and two new lexicons, `location.place` and `location.pin`, since the `6276dfc7` we vendored on 2026-12-06. The pins live in three places (two READMEs, a KDoc comment in `Atgrp.kt`, commit messages), none of which a script can read. The `com.atproto.*` and `app.bsky.*` lexicons we call exist only as hand-written Kotlin, so the drift check can't compare them with anything. The atproto guides we follow (product guidelines, permission sets, Spaces, the lexicon style guide, account lifecycle) can change with no schema change at all.

This comes before the changes from the atproto product guidelines audit, which build on it: they reuse community lexicons, adopt permission sets and add a guidelines review, and each of those needs to know when its upstream changes. It also prepares a later move of the upstream lexicons and the atproto client into a repository of their own to share with other developers. That move isn't part of this change.

## What Changes

- **One manifest of everything upstream.** `lexicons/upstream.json` names each source: its repository or URL, the pinned commit, release or text hash, the files vendored from it, where they live here, and what the weekly watch covers. It is the only place a pin is written. The READMEs keep the licenses and point to the manifest; `Atgrp.kt` no longer names a commit.
- **The `com.atproto.*` and `app.bsky.*` lexicons we use are vendored verbatim.** They're copied unedited under `lexicons/com/atproto/` and `lexicons/app/bsky/`, pinned to a `bluesky-social/atproto` commit. The drift check compares the hand-written Kotlin with them, so it covers them like everything else in `lexicons/`. That Kotlin stays hand-written: the rule against atproto SDKs in client code doesn't change. Every vendored file must match its pinned upstream copy exactly.
- **A weekly watch on GitHub Actions opens an issue.** A scheduled workflow compares each manifest entry with upstream and, when anything moved, opens (or updates) one issue listing:
  - changed lexicons we vendor, each marked additive or breaking;
  - lexicons that are new upstream and not used here;
  - open pull requests, with their merge dates, for Lexicon Community, for-my.space and the Atmosphere Groups spec;
  - new PDS, Ozone and group-host releases, linking their changelogs;
  - atproto guides whose main text changed.

  A week with nothing new opens no issue. It reports only: it never edits the repo. It needs no repository secret.
- **The same check runs by hand.** `./gradlew checkUpstream` produces the same report locally. It needs the network, so it isn't part of `check`.
- **A skill does the bump.** `upstream-lexicon-bump` takes one source to a new pin: it copies the files verbatim, updates the manifest, the overrides, the Kotlin mirror, the AppView indexer and the tests, and does the image bump when the lexicons came with one (the image bump steps in `docker.md` stay where they are).
- **The upstream code gets a boundary.** The vendored lexicons' Kotlin mirror, the shared base types (`Did`, `AtUri`, `Cid`, `Tid`, `AtJson`, the XRPC descriptors) and `:core-atproto` move behind a line: none of them imports the app's code. What `:core-atproto` takes from the app today is passed in or moves to the app: the space types' collections (`AthleteSpaceType`, `ClubSpaceType`, `ClubDiscussionSpaceType`), the AppView's not-found error, the managing app's service name, and our OAuth scope strings (`DEFAULT_SCOPE`, `CLUB_SCOPE`); `Atgrp`'s label views stop naming our `ClubLabelReason`, `Nsid` and `lexicon-overrides.json` split into an upstream half and ours, and the for-my.space sport mapping stays on our side. `checkModuleBoundaries` enforces the line, and a hook refuses edits to vendored lexicon files.
- **First bump: Lexicon Community to `b756f8f4`.** Done with the new skill, this brings `calendar.event`'s place and the location lexicons it uses, and confirms that another calendar app's event with a place still reads.

Out of scope:
- Creating the separate repository, publishing a library, or the `goat`/Gradle plugin that publishing would need.
- Choosing which new community lexicons to adopt (`location.place`, `location.pin`, `calendar.authFull`, `meta.links`, `preference.ai`, a future `rating.*`). That is a later change from the guidelines audit.
- Our own namespace and publishing our lexicons, which wait on the domain choice (BACKLOG).
- Watching all of `bluesky-social/atproto` or its pull requests: only the namespaces we use, and its releases.

## Design round

None. No screen changes; the new place on another app's events isn't shown until a later change decides to show it.

## Capabilities

### New Capabilities
- `dev/upstream-tracking`: the upstream manifest, the weekly watch and its issue, the manual check, what each source's watch covers (whole repository and pull requests, chosen namespaces and releases, or a guide's text), and the bump skill.

### Modified Capabilities
- `dev/lexicon-mirror`: vendored upstream lexicons are copied verbatim and must match their pinned upstream files; their pins live only in the manifest; the `com.atproto.*` and `app.bsky.*` lexicons we use are vendored, so the drift check covers their hand-written Kotlin.
- `dev/module-boundaries`: the upstream lexicon code, the shared base types and the atproto client import nothing of the app's, and the build fails when they do.

## Impact

- **Lexicons:** new `lexicons/upstream.json`; new `lexicons/com/atproto/**` and `lexicons/app/bsky/**` (only the lexicons we call or read); `lexicons/community/**` bumped to `b756f8f4`; the two READMEs point to the manifest.
- **Kotlin:** `:core-lexicon` splits, so the upstream mirror and base types sit in a module of their own beneath it (names in design.md); `Nsid` splits; `:core-atproto` takes the four app types from its callers; the drift check's override entries for `com.atproto`/`app.bsky` defs; `lexicon-overrides.json` splits.
- **Build:** `checkUpstream` (a task in the build logic or `:tools-lexicon`, with TestKit or unit tests over recorded upstream answers); `checkModuleBoundaries` gains the upstream line.
- **CI:** a new scheduled workflow, `.github/workflows/upstream-watch.yml`, with `issues: write` and nothing else; `scripts/ci-code-changed.sh` unchanged.
- **Agent tooling:** the new `upstream-lexicon-bump` skill (with its `.claude` symlink), `lexicons.md` and `docker.md` updated to point at the manifest and the skill, `lexicon-auditor` told about vendored files, and `guard-edits.sh` refusing edits to vendored lexicon files outside a bump.
- **App behaviour:** none, apart from what the first Lexicon Community bump brings to reading other apps' events.
