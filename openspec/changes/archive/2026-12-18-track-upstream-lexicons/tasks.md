# Tasks

## 1. The manifest and its offline checks

- [x] 1.1 Write `lexicons/upstream.json` (design decision 1) with today's pins: Lexicon Community `6276dfc7`, for-my.space `8a1a31c3`, the Atmosphere Groups spec `0885261`, the PDS, Ozone and group-host images at the digests `docker/compose.yaml` and `docker/pds.Dockerfile` run, each vendored file's SHA-256, licenses, and each source's watch (whole repository and pull requests for the three Tangled sources). Guides and `bluesky-social/atproto` come in tasks 4.3 and 2.1. Verify the hashes match the files (`shasum -a 256`) and the file parses with `jq`.
- [x] 1.2 Add the offline check to `:tools-lexicon` and wire it into `check`: vendored file hashes, listed files present, no unlisted file under a vendored source's directory, image digests equal to Compose's and the PDS Dockerfile's. Verify unit tests cover each failure named in specs `dev/lexicon-mirror` "Vendored lexicons are verbatim copies" and `dev/upstream-tracking` "Image pins agree with the stack", and that `./gradlew check` passes offline.
- [x] 1.3 Point the READMEs under `lexicons/community/lexicon/` and `lexicons/space/for-my/` to the manifest instead of naming a commit (licenses stay), add one for `lexicons/org/atgrp/` with the spec's license, and drop the commit from `Atgrp.kt`'s KDoc. Verify `rg` finds none of the three pinned commits outside `lexicons/upstream.json`.
- [x] 1.4 `guard-edits.sh`: refuse an Edit or Write to any file the manifest vendors, pointing to the `upstream-lexicon-bump` skill. Verify by trying an edit to `lexicons/space/for-my/activity.json` in a session (refused) and to an `app.activitytracker` lexicon (allowed), and that `scripts/check-agent-sync.sh` passes.

## 2. Vendor the `com.atproto` and `app.bsky` lexicons we use

- [x] 2.1 List every `com.atproto.*` and `app.bsky.*` NSID the hand-written Kotlin describes (`lexicon/atproto/`, the `app.bsky` readers, `external` entries in the overrides) and the defs they reference; pick the `bluesky-social/atproto` commit matching the pinned PDS 0.6.0 for `com.atproto` and a `bluesky-social/bsky` commit for `app.bsky`; add their two manifest entries with `watch.paths` narrowed to those lexicons and no pull requests. Verify the entries list every NSID on that list.
- [x] 2.2 Copy those lexicons verbatim under `lexicons/com/atproto/` and `lexicons/app/bsky/` with their hashes. Verify the offline check from 1.2 passes, and `lintLexicons` passes, with any Bluesky file it rejects excluded by name and reason (spec "Lexicon JSON is linted").
- [x] 2.3 Let the drift check compare the hand-written `com.atproto`/`app.bsky` Kotlin with them, and declare each real difference in the overrides with a reason. Verify `:core-lexicon:jvmTest --tests "*.LexiconMirrorTest"` passes and fails when a field is removed from a hand-written descriptor.
- [x] 2.4 The drift rule that a hand-written `com.atproto.*`/`app.bsky.*` NSID needs a vendored lexicon, and the lint exclusion list's refusal of our own lexicons. Verify tests cover the scenarios of spec "Upstream lexicons the app calls are vendored" and "Lexicon JSON is linted"'s exclusion scenarios.

## 3. The module boundary

- [x] 3.1 Free `:core-atproto` of app code: `SpaceScopes` takes the space types' collections, `ManagingApp` the service fragment, `orNotFound` moves to the app side, `DEFAULT_SCOPE`/`CLUB_SCOPE` and their parts move to `AppScopes` in `:core-lexicon` (the AppView serves `DECLARED_SCOPE` too). Verify `OAuthScopeTest` (or a new test) shows the scope strings are unchanged, and `./gradlew fastCheck` passes.
- [x] 3.2 `LabelRecord` keeps the fields it doesn't declare, and `ClubLabelReason` is read and written under its key on the app side. Verify a test reads a known and an unknown reason (spec `dev/module-boundaries` "Upstream modules import nothing of the app's").
- [x] 3.3 Create `:core-lexicon-atproto` (`core/lexicon-atproto`) and move the base types, `lexicon/atproto/`, the `app.bsky` readers, `atgrp/` and for-my.space's record handling into it, packages unchanged; keep `FormySports`/`FormyMatch` in `:core-lexicon`; `:core-lexicon` exposes it as `api`. Verify `./gradlew fastCheck` passes with no import changed outside the moved files, and the iOS export check shows no new stubs.
- [x] 3.4 Split `Nsid` (upstream constants in the new module, app aliases kept) and `lexicon-overrides.json` (one per module), and have `:tools-lexicon` generate each namespace into its module. Verify `generateLexiconModels` writes `community.lexicon`, `org.atgrp` and `space.for-my` under the new module, `LexiconMirrorTest` passes, and a test covers a departure declared in the wrong file.
- [x] 3.5 `checkModuleBoundaries`: `:core-lexicon-atproto` and `:core-atproto` may depend only on each other (the client on the lexicons) and external libraries. Verify new TestKit cases in `build-logic` fail for each forbidden dependency and `./gradlew check` passes.
- [x] 3.6 Update `CLAUDE.md`/`AGENTS.md` (Lexicons, Architecture), `.agents/rules/lexicons.md` and `build-logic.md` for the new module and the line. Verify `scripts/check-agent-sync.sh` passes.

## 4. The checker

- [x] 4.1 `:tools-lexicon`'s upstream entry point: read the manifest; fetch `git` sources (pin and head over HTTPS, shallow), diff `watch.paths`, report changed vendored lexicons (breaking, additive or wording by the rules in spec "Changed lexicons are reported with how they changed"), new lexicons, and copies that don't match their pin (first); honour `reviewed`; isolate a failing source. First check whether the pinned `goat` classifies breaking changes and use it if so. Verify unit tests over recorded upstream trees cover each classification, `reviewed`, the mismatch-first ordering and one source failing.
- [x] 4.2 Pull requests on Tangled: settle how to read them (its API, its atproto records or the page), then list title, author, link, any "do not merge before" date, and whether it touches a vendored file or watched path. Verify tests over recorded answers, and record the choice in design.md's Open Questions.
- [x] 4.3 Images and guides: GitHub releases newer than the pin with changelog links; the six guides' `guide` entries, using each guide's source file in the atproto website repository where one exists and a hash of the page's `<main>` text otherwise. Verify tests cover a new release, a guide's content change, and a navigation-only change that reports nothing, and that the repository stores no guide text.
- [x] 4.4 `./gradlew checkUpstream` (prints the Markdown report, writes the JSON summary to `build/`) and `./gradlew updateUpstream -Psource=<id> -Pto=<commit>` (fetches the files verbatim, rewrites the entry's pin and hashes). Neither is in `check`. Verify `checkUpstream` leaves `git status` clean and prints a report against live upstream, and `updateUpstream` on a scratch branch produces files equal to upstream's.

## 5. The weekly workflow

- [ ] 5.1 `.github/workflows/upstream-watch.yml`: weekly `schedule` and `workflow_dispatch`, `contents: read` and `issues: write` only, runs `checkUpstream`, then opens, updates (body plus a "new since last week" comment), closes or leaves the `upstream-watch` issue (design decision 5). Verify `actionlint` passes in `lintNonKotlin`, and a `workflow_dispatch` run on GitHub opens the issue with today's backlog (Lexicon Community `b756f8f4` and the open pull requests).
- [x] 5.2 Document the watch and the manifest in `.agents/rules/lexicons.md` and `docker.md` (image bumps update the manifest too). Verify `scripts/check-agent-sync.sh` passes.

## 6. The bump skill

- [x] 6.1 `.agents/skills/upstream-lexicon-bump/SKILL.md` with its `.claude/skills` symlink: read the issue or `checkUpstream`, run `updateUpstream`, update overrides, the Kotlin mirror, the AppView indexer and tests for what changed, the image bump per `docker.md` when it ships with one, and record `reviewed` for what isn't taken. Tell `lexicon-auditor` that vendored files are never edited. Verify `scripts/check-agent-sync.sh` passes.
- [x] 6.2 First bump through the skill: Lexicon Community to `b756f8f4` (`calendar.event`'s place, `location.place`, `location.pin`). Verify `./gradlew check` passes, a test decodes another app's `calendar.event` with a place, the AppView indexes it as before, and the next `checkUpstream` no longer lists that commit.

## 7. Integration

- [ ] 7.1 Run `./gradlew check` and `scripts/ios-test.sh`, start the local stack, sign in and sign in to a club on Android, and confirm the OAuth scopes requested and the spaces read and written are as before.

## Workflow follow-up

- Archive the change once the first scheduled run has posted (or found nothing).
