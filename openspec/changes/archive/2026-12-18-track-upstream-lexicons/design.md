# Design

## Context

See proposal.md for why. What this builds on:

- **Vendored lexicons today.** `lexicons/community/lexicon/` (Lexicon Community, 7 files, pinned in its README to Tangled `6276dfc7`), `lexicons/space/for-my/` (for-my.space, 2 files, pinned in its README to Tangled `8a1a31c3`), and `lexicons/org/atgrp/` (Atmosphere Groups spec, 25 files plus `mod/`, pinned in a KDoc comment in `lexicon/atgrp/Atgrp.kt` to Tangled `0885261`). All three are generated namespaces (`lexicon-overrides.json`'s `generated`), checked by `LexiconMirrorTest` and linted by `lintLexicons` (`goat lex lint`).
- **Hand-written upstream Kotlin with no JSON.** `lexicon/atproto/` (`Repo.kt`, `Server.kt`, `Space.kt`, `Labels.kt`, `Moderation.kt`, `DidDocument.kt`) describes about 35 `com.atproto.*` methods and types, and `lexicon/app/` holds four `app.bsky.*` readers (`BskyBlockRecord`, `BskyVerificationRecord`, the profile's self-labels, `RichTextFacet`). The overrides' `external` maps some of them for generated code.
- **Images** are pinned by digest in `docker/compose.yaml`, with bump checklists in `.agents/rules/docker.md` (PDS `@atproto/pds` 0.6.0, Ozone, group-host 0.10.0).
- **Coupling across the line we're drawing.** `:core-atproto` reads app code in five places: `SpaceScopes` (the athlete, club and club-discussion space types' collections), `XrpcClient.orNotFound` (`AppViewErrors.NOT_FOUND`), `ManagingApp.FRAGMENT` (`activitytracker_space`), and `AtprotoConfig`, whose `OAuthClientConfig.DEFAULT_SCOPE`/`CLUB_SCOPE` build our scopes from 19 app NSIDs. In `:core-lexicon`, `atproto/Labels.kt` types a label's reason as our `ClubLabelReason`, and `formy/` mixes for-my.space's record handling with our sport mapping (`FormySports`, `FormyMatch` over `ActivityRecord`). `Nsid.kt` holds 44 upstream constants among ours.
- **CI** is GitHub Actions (`ci.yml` on every push; images on `main`). The repository is public (`dev/public-repository`), so a workflow can open issues with the run's own token.

## Goals / Non-Goals

**Goals:**
- Every upstream thing we depend on has one machine-readable pin, and we hear within a week when upstream moves past it.
- Vendored files are provably verbatim, offline in `check` and against upstream in the watch.
- The hand-written `com.atproto`/`app.bsky` Kotlin is checked against real lexicons.
- The upstream code and the atproto client can be lifted out with `git filter-repo` later without untangling anything.

**Non-Goals:**
- Automatic bumps: the watch reports, a person (or an agent through the skill) bumps.
- Generating the `com.atproto`/`app.bsky` Kotlin: it stays hand-written (the hard rule), only checked.
- Renaming packages or modules for the future library; that's the extraction's job.

## Decisions

### 1. One JSON manifest, `lexicons/upstream.json`
Each entry is a source:

```json
{
  "id": "lexicon-community",
  "kind": "git",
  "repo": "https://tangled.org/lexicon.community/lexicons",
  "pin": "b756f8f4a1d3e9a5f313283d7c5008aa2c210b6c",
  "reviewed": null,
  "license": "MIT",
  "vendor": [
    { "from": "community/lexicon/calendar/event.json", "to": "lexicons/community/lexicon/calendar/event.json", "sha256": "…" }
  ],
  "watch": { "paths": ["community/lexicon/"], "newFiles": true, "pullRequests": true }
}
```

Kinds: `git` (a repository of lexicons: Lexicon Community, for-my.space, the Atmosphere Groups spec, `bluesky-social/atproto` with `watch.paths` narrowed to the namespaces we use), `image` (a container image pinned by digest, watched through its GitHub releases: PDS, Ozone, group-host), and `guide` (an atproto guide, see decision 6). `reviewed` records an upstream state someone looked at and deliberately didn't take, so the watch stops repeating it; the report shows only what's newer than both `pin` and `reviewed`.

JSON rather than TOML or YAML: everything else under `lexicons/` is JSON, `AtJson`/kotlinx.serialization reads it in the task, and `jq` reads it in a pinch. The READMEs keep their license texts and replace their commit lines with a pointer to the manifest; `Atgrp.kt`'s comment does the same. `docker/compose.yaml` keeps its digests (Compose needs them there); the manifest's `image` entries repeat them, and the offline check (decision 3) fails when the two differ.

*Alternatives:* pins stay in READMEs with a parseable line (three formats to parse, and images and guides have no README); a manifest per source directory (no single view for the workflow).

### 2. Vendor the `com.atproto`/`app.bsky` lexicons we use, from their canonical repositories
Only the lexicons we call or read, plus the defs they reference, go under `lexicons/com/atproto/` and `lexicons/app/bsky/`, verbatim, each namespace from its canonical repository at one pinned commit: `com.atproto` from `bluesky-social/atproto` at the commit of the `@atproto/pds` release the PDS image runs, and `app.bsky` from `bluesky-social/bsky`, which became its canonical source in October 2026 (atproto's `lexicons/` now holds only `com.atproto` and `tools.ozone`). They are two manifest entries. Their namespaces stay hand-written in the overrides, so the existing drift check compares `lexicon/atproto/*` and the `app.bsky` readers with them field by field; deliberate differences (a method we call with fewer params, a field we don't read) are override entries with reasons, as for any namespace. One more drift rule closes the loop: a hand-written descriptor or record type for a `com.atproto.*` or `app.bsky.*` NSID with no vendored lexicon fails, so the vendored set can't fall behind what the code calls.

`lintLexicons` covers them too. If a Bluesky file trips an error-level `goat` finding we can't fix, the lint task's exclusion list names that file with the reason, rather than our copy being edited.

*Alternatives:* fetch them at build time (the build would need the network); vendor the whole atproto lexicon tree (hundreds of files we'd have to keep checked for nothing).

### 3. Verbatim, checked twice
- **Offline, in `check`:** a task compares each vendored file's SHA-256 with the manifest's and each `image` entry's digest with `docker/compose.yaml`'s, failing with the file or service named. This catches a hand edit without the network.
- **Online, in the watch:** the files at `pin` upstream must hash to the manifest's `sha256`; a mismatch means the pin and the copy disagree and is reported first.
- **At edit time:** `guard-edits.sh` refuses an Edit or Write to any file the manifest vendors, pointing to the skill. The skill doesn't edit them: it runs `./gradlew updateUpstream -Psource=<id> -Pto=<commit>`, which fetches the files verbatim and rewrites the entry's `pin` and hashes. A person editing outside an agent is still caught by the offline check.

### 4. The checker lives in `:tools-lexicon`, run as `checkUpstream`
`:tools-lexicon` is already a JVM tool with the lexicon JSON model (`MirrorCheck` parses every def), which the breaking-or-additive call needs. It gains an `upstream` entry point that reads the manifest, fetches, compares and writes a Markdown report (and a JSON summary for the workflow). `./gradlew checkUpstream` runs it and prints the report; `updateUpstream` is the same tool in write mode. Neither is in `check`.

Fetching: `git` sources by `git fetch --depth 1` of `pin` and the default branch's head over HTTPS (Tangled and GitHub both serve it), then a tree diff over `watch.paths`; GitHub releases through the REST API (with `GITHUB_TOKEN` when set, anonymously otherwise). Each source is fetched and reported on its own: one that fails shows as "couldn't check: <reason>" and the rest of the report still goes out.

Breaking or additive, per changed lexicon, comparing the defs at `pin` and at head: **breaking** is a def or field removed, a field made required, a type or format changed, a union closed or a member removed, a known value removed, a limit tightened, a record key type changed; **additive** is a new def, a new optional field, a new member of an open union, a new known value, a limit loosened; a change only to descriptions is **wording**. If the pinned `goat` has a breaking-change command (`goat lex breaking` or similar), the checker uses its verdict and keeps our rules only for what it doesn't cover, as the repo prefers tools to our own code.

*Alternatives:* a shell script with `git` and `jq` in the workflow (no way to classify changes without re-implementing lexicon parsing in shell); a GitHub Action from the marketplace (none knows lexicons).

### 5. The workflow: weekly, one issue, report-only
`.github/workflows/upstream-watch.yml` runs on a weekly `schedule` and on `workflow_dispatch`. Permissions: `contents: read`, `issues: write`, nothing else; no repository secret. It runs `./gradlew checkUpstream`, then with `gh`:
- something to report and no open issue labelled `upstream-watch`: open one, titled with the date;
- something to report and one open: replace its body and add a comment saying what's new since last week;
- nothing to report and one open: close it with a comment (everything is at its pin or reviewed);
- nothing to report and none open: do nothing.

The body has one section per kind (changed lexicons, new lexicons, pull requests, releases, guides, sources it couldn't check), each line linking upstream. The workflow never pushes, so it can't break `main`, and a failure shows as a failed scheduled run.

### 6. Guides are watched through the site's source, with a text hash as the fallback
The guides we follow are on atproto.com, whose source is a public repository. A `guide` entry names the page's URL and, where found, its source file in that repository; the watch then diffs the source between the reviewed commit and head like any `git` path, and the issue links the commit. Where a page has no findable source, the entry falls back to a SHA-256 of the page's main content (the `<main>` element, whitespace normalized), so navigation and footer changes don't count. We never store a copy of a guide's text in the repository. Initial guides: product-guidelines, permission-sets, permission-requests, spaces, lexicon-style-guide, account-lifecycle.

### 7. The boundary: a new `:core-lexicon-atproto` module beneath `:core-lexicon`, and `:core-atproto` freed of app code
- **`:core-lexicon-atproto`** (`core/lexicon-atproto`) takes the base types (`Identifiers.kt`: `Did`, `AtUri`, `Cid`, `Handle`…; `Tid`, `AtJson`, `LexiconSerializers`, `Graphemes`, `Xrpc`, `XrpcParams`), the hand-written `lexicon/atproto/` and `app.bsky` readers, and the generated `community.lexicon`, `org.atgrp` and `space.for-my` namespaces with for-my.space's record handling (`FormyRecords`, `FormyValues`), and `RichTextFacet`, out of `ClubDiscussions.kt`. Its NSIDs are `AtprotoNsid`'s. What our code reads across the line becomes public (`OpenUnionSerializer`, `KeepUnknownFieldsSerializer`, `graphemeEnds`). Packages stay as they are, so no import changes: the data-layer split did the same.
- **`:core-lexicon`** keeps everything `app.activitytracker`: `Nsid` (its upstream constants become aliases of the new module's own constants object, so `Nsid.CALENDAR_EVENT` keeps working), `AppCollections`, `ClientFeatures`, `ImageSizes`, `lexicon/app/` and our for-my.space mapping (`FormyActivities`, which maps into our `ActivityRecord`, `FormySports`, `FormyMatch`).
- **`:tools-lexicon`** generates each namespace into the module that owns it; `lexicon-overrides.json` splits into `core/lexicon-atproto/lexicon-overrides.json` (upstream namespaces, `external` for the base types) and ours. Each file owns the namespaces in its `packages` and is read joined with its dependencies' files (`Overrides.withDependencies`), so ours can name an upstream type: each module's drift check and generator cover only what its file owns, and an entry in the wrong file is refused. One `registerLexiconModels` convention registers the task in both modules; `:core-lexicon`'s run writes the committed detekt types file, which lists both modules' types.
- **Untangling `:core-atproto`:** `SpaceScopes` takes the space types' collections as a constructor argument (`:core-data-base` passes ours as `AppSpaceScopes`); `nullWhenNotFound` moves to `:core-data-base` (it's about our AppView's error); `ManagingApp` takes the service fragment as a parameter; `AtprotoConfig`'s `DEFAULT_SCOPE`, `CLUB_SCOPE` and their parts move to `AppScopes` in `:core-lexicon`, leaving `OAuthClientConfig` itself generic (its builders take the scope and the declared scopes, and `:core-data-base` adds `appLoopback`/`appForWebOrigin` with ours). Not `:core-data-auth`: the AppView serves `DECLARED_SCOPE` in the web client's metadata and depends on no client module, while both sides use `:core-lexicon`, whose NSIDs the scopes are built from. They move unchanged: `oauth-permission-sets` later replaces them with permission sets in that same place, so the move picks the home both changes use and the scope test written here is the one that change extends. `LabelRecord` keeps the fields it doesn't declare, as calendar events do (`KeepUnknownFieldsSerializer`), and our side reads and writes `ClubLabelReason` under its namespaced key.
- **Also untangled:** `RecordKeys.kt` (the comment hide, segment star and trail vote rkeys) leaves `:core-atproto` as a generic `hashedRkey`; the named keys move to `:core-data-base`, and the AppView's one use calls `hashedRkey` directly. `:core-atproto`'s tests use made-up `com.example` lexicons instead of ours.
- **Enforcement:** `checkModuleBoundaries` treats `:core-lexicon-atproto` and `:core-atproto` as upstream modules: each may depend only on the other, external libraries and two project modules that hold no app code (`:core-coroutines`, the dependency-free `runSuspendCatching` the `UseRunSuspendCatching` rule requires, and `:tools-lexicon`, whose drift check the mirror's tests run), never on `:core-lexicon` or any app module. Its existing TestKit tests gain the failing cases.

*Alternatives:* keep one `:core-lexicon` and police packages with a detekt rule (an import rule can't stop a Gradle dependency, and the extraction needs a module anyway); rename `:core-atproto` now (churn in every build file for no gain until the move); move the vendored JSON out of `lexicons/` (every tool and the PDS publish script assume NSID paths under `lexicons/`, and `filter-repo` can take several paths).

### 8. Pull requests are read per forge
Pull requests matter for Lexicon Community, for-my.space and the Atmosphere Groups spec, all on Tangled. The checker reads each source's open pull requests through Tangled's own interface (decided in the first task, see Open Questions), lists title, author, link and the "do not merge before" date where the description states one, and marks those touching a vendored file or `watch.paths`. A forge it can't read shows under "couldn't check" without stopping the rest.

## Risks / Trade-offs

- [Tangled changes its interface or is down] → Each source fails on its own and the issue says so; the lexicon diff uses plain `git`, which is the least likely part to change.
- [The classifier calls a breaking change additive] → Every line links the upstream diff, and description changes are listed as wording rather than dropped; the bump skill re-reads the diff before taking it.
- [A weekly issue nobody reads] → One issue, updated in place, closed when clean; `reviewed` lets someone silence a change they chose not to take without bumping.
- [Vendored `com.atproto` lexicons make `lintLexicons` fail on Bluesky's style] → Named exclusions with reasons in the lint task, never an edit to the copy.
- [The module split moves many files and could break the iOS export or detekt baselines] → Packages don't change, so imports and Swift names stay; the split lands as its own step with `fastCheck`, then `check` before merge.
- [A Bluesky lexicon in `com.atproto.space` changes weekly while Spaces is in beta] → The watch shows it within a week instead of at the next PDS bump; the bump still goes with the PDS image per `docker.md`.

## Migration Plan

Steps, each leaving `main` green:
1. Manifest with the current pins and hashes, the offline check and the hook; READMEs and `Atgrp.kt` point to it.
2. Vendor the `com.atproto`/`app.bsky` lexicons we use; override entries for real differences; the new drift rule.
3. The module split and `:core-atproto` untangling, with the boundary check.
4. The checker, `checkUpstream`/`updateUpstream`, and the workflow (first run by `workflow_dispatch`).
5. The skill, `lexicons.md`, `docker.md` and `lexicon-auditor` updates.
6. The first bump, Lexicon Community to `b756f8f4`, through the skill.

Rollback: disable the workflow; nothing at runtime depends on the manifest or the checker. The module split is a plain revert.

## Open Questions

Settled while the checker was written:

- **Tangled pull requests** come from its AppView's `org.tangled.repo.listPulls` (open ones, by the repository's DID, which the git redirect at `<repo>/info/refs` names, not the owner's handle). Each revision is an `org.tangled.review.patch` record in its author's PDS (found through PLC), and `org.tangled.git.getDiff` names the files each touches, so a pull request touching a vendored file is marked. A "do not merge before" date in its body is reported with it. No page is scraped.
- **Guides:** all six have a source in `bluesky-social/atproto-website` (`src/app/[locale]/guides/<guide>/en.mdx`), so each is a git source pinned to a commit and watched by path; translations beside it are ignored. A guide with no repository would fall back to the hash of its page's `<main>` text, which the checker keeps. The repository holds no guide text, only the pin.
- **goat** has no comparison of two commits (`goat lex breaking` compares a lexicon with the copy published on the network), so the checker classes changes itself (`LexiconChange`: breaking, additive or wording, from the JSON alone), and a person reads the upstream diff before taking one.
- **Images:** the group host and the PDS publish tags and no GitHub releases, so their versions come from tags, each linking its CHANGELOG at that tag when the repository has one. The PDS image's numbers don't follow the atproto repository's tags, so its entry also pins the source `commit` it was built from, and a newer tag is one GitHub's compare API reports ahead of that commit.
- **Transient failures:** a lazy (blobless) fetch can fail once; reads retry, and a source that still fails is listed as unchecked, never as a failed run.
- **`cid-link`:** the first upstream lexicon to use it (`community.lexicon.location.pin`) came with the first real bump; the generator maps it to `CidLink` (`{"$link": cid}`) through the `cid-link` format.
