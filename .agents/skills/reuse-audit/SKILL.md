---
name: reuse-audit
description: Audit the codebase (or named modules) for duplicated code, code that belongs in a shared module, and hand-rolled code an established library could replace, across the Kotlin modules, the iOS app's Swift, the Gradle build, the shell, Python and JS scripts, CI workflows, Dockerfiles, lexicon JSON and string resources. Runs PMD CPD (`cpdCheck`, Kotlin and Swift) and a few cheap scans for the rest first, then reads past them for near-duplicates. Report-only; it never edits code. Use when the user asks about duplicate code, reuse, refactoring candidates, or "is there a library for this".
argument-hint: "[module-path…] [--min-tokens N]"
---

# Reuse audit

Arguments: `$ARGUMENTS`. With no module paths, audit the whole repo. A narrower scope is a list of directories (`feature/segment`, `server/appview`, `iosApp`, `scripts`, `build-logic`, `.github`). This skill reports; it never edits code. The fixes are follow-up work the user picks from the report.

## 1. Run CPD and the scans

Run `./gradlew cpdCheck -Pcpd.minTokens=60` through the `gradle-runner` agent/skill (default 100; 60 catches the small UI and presenter repeats). It runs `cpdKotlin` and `cpdSwift`. Read `build/reports/cpd/cpd.txt` (Kotlin) and `build/reports/cpd/cpd-swift.txt` (Swift). Group the clusters by area (client, server, lexicon, iOS, build) and drop the ones outside the scope. CPD covers main source sets only and leaves out tests on purpose (`iosApp/iosAppTests` too), and it skips the Swift that `generateIosResources` writes (`iosApp/iosApp/Design/Generated`). `cpdKotlin` reads `build-logic`'s and `detekt-rules`' Kotlin, but not `*.gradle.kts`.

CPD reads no other language here, so run these scans alongside it (in the scope only) and hand each result to the agent that owns the area. They are leads, not findings.

- Identical files (skips symlinks, so the `.claude/` ↔ `.agents/` links don't show):
  ```bash
  git ls-files | grep -vE '(^openspec/|/reference/|\.png$|Generated/)' | while IFS= read -r f; do [ -f "$f" ] && [ ! -L "$f" ] && [ -s "$f" ] && printf '%s\0' "$f"; done | xargs -0 shasum | awk '{n[$1]++; f[$1]=f[$1]" "$2} END{for(h in n) if(n[h]>1) print n[h]":"f[h]}' | sort -rn
  ```
  Feature build scripts that only apply their `activitytracker.feature.*` convention are meant to be identical; skip them. The same `actual` in two platform source sets is a lead for an intermediate source set.
- Shell functions defined in more than one script (`post`, `xrpc`, `set_env`, `json_field`, `die`, `step` turn up today):
  ```bash
  grep -HoE '^[a-z_]+\(\) ?\{' $(git ls-files '*.sh') | sed -E 's/\(\).*//' | awk -F: '{c[$2]++; l[$2]=l[$2]" "$1} END{for(k in c) if(c[k]>1) print c[k], k":"l[k]}' | sort -rn
  ```
- Workflow steps repeated across `.github/workflows/*.yml`: `grep -hE '^\s+(- )?(uses|run):' .github/workflows/*.yml | sort | uniq -c | sort -rn`.
- `ui/resources` strings with the same text under different names: pull `name` and text from `strings.xml` and list texts that occur under two or more names.

## 2. Read past them, in parallel

Launch these subagents in parallel, leaving out any whose area is outside the scope. Hand each one the path to its CPD report and its clusters, and the scan results for its area. Use a read-only exploration subagent (`Explore`, very thorough, in Claude Code; `research` in Antigravity) for the five codebase areas, and a full-capability subagent (`general-purpose` in Claude Code; `self` in Antigravity) for **Libraries** so it can load skills and look up packages.

- **Client** (read-only explorer): `core/*`, `feature/*`, `app/common/*`, `ui/*`, the app shells. It confirms or rejects each cluster, then looks for near-duplicates CPD can't see: the same list-screen scaffold or people row, the same load/refresh/paging state machine, repeated formatting or error mapping. It also flags code that hand-rolls an existing shared helper (`rememberSingleFlight`, `uiErrorOf`, content-state helpers, `Format.kt`, `ui/adaptive`). Resources too: strings in `ui/resources` with the same text under different names (one name, unless the two are meant to diverge by context or translation), and drawables that are the same image twice. The web app's own JS (`web/sqlite-worker`, `webApp/webpack.config.d`) belongs here as well: logic it repeats that Kotlin/Wasm already has. A suggested home must respect the module rules in AGENTS.md: `:app-common-api`, `:app-common-presenter`, `:app-common-ui`, `:ui-designsystem` or `core/*`. A presenter and a UI never share a module, and features meet only through `-api`.
- **Server** (read-only explorer): `server/*`. Privacy-relevant findings come first: visibility or tier logic written inline instead of calling `visibleTo`, `blocked()`, `effectiveFollow()`, `SpaceAccess` or the narrowest-tier helpers. After those: repeated SQL fragments, route/param boilerplate, pagination, and indexer upsert/delete patterns. `.agents/rules/appview.md` and the `appview-*.md` rules apply. It also reads, as lower priority:
  - `lexicons/**.json`: an object shape repeated inline across lexicons that a shared `defs` entry could hold, and query parameters (cursor, limit) spelled differently for the same thing. `.agents/rules/lexicons.md` applies, and a finding names the layers the `lexicon-change` skill would carry it through.
  - SQL outside Kotlin: the load-test seeds (`src/loadTest/resources`) and the server's fixture generators (`*.mjs`). Flyway migrations only as evidence that a later Kotlin query repeats one, never as something to merge.
- **iOS** (read-only explorer): `iosApp/iosApp` (not `Design/Generated`), with `.agents/rules/adaptive-ui.md` as its guide. It confirms or rejects each Swift cluster, then looks for:
  - Swift that re-derives what Kotlin owns: number, stat, label or error text that should come from `StatText`, `LabelText`, `ErrorTexts` or `AppText` (as `Text/Stats.swift` and `Text/AppStrings.swift` read them), and rules or state a presenter already computes. The home is the Kotlin contract (`:app-common-api`, or the feature's `-api` or `-presenter`), so Android, desktop, web and iOS share it, never more Swift.
  - Views that hand-roll what `iosApp/iosApp/Design` has: the `AppButton` family, `AppTextField`, `AppPickerRow`, `AppListRow`, `AppCard`, `AppProgress`, `ContentStateView`/`RefreshStatusView`, `ErrorMessage`, `PagedList`, `pullToRefresh`, `PageBar`/`pageTitle`, `RemoteImage`, `LineChartView`; and in `Screens/`, `ActivityCardView`, `RouteMapView`/`RouteSketch`, `SegmentsMapView`.
  - Near-duplicates across `Screens/`: the same form or sheet section, list-row layout, empty or error state, or toolbar menu. A shared piece drawing the app's types goes in `Screens/`; a generic one in `Design/`.
  - Interop repeated at the Swift export boundary (dates and `LocalDate`, `KotlinByteString`, Kotlin collections and enums, observing presenter state) that a helper in `Kotlin/` (`Observed`, `KotlinCollections`, `KotlinTypes`, `Following`) covers or should.
- **Build** (read-only explorer): the `*.gradle.kts` files, `gradle/libs.versions.toml`, `build-logic/`, `config/detekt`, `detekt-rules`, with `.agents/rules/build-logic.md` as its guide. It looks for configuration several module build scripts repeat that an `activitytracker.*` convention plugin owns or should (the same `kotlin {}`, `android {}`, dependency or task block), a module that sets up by hand what an existing convention already applies, two convention plugins repeating the same wiring, catalog entries that pin one library twice or under two aliases, versions written inline instead of `version.ref`, and tasks or checks that hand-roll what a Gradle plugin already in the catalog does. A suggested home is a convention plugin or a shared function in `build-logic/convention`, never `allprojects`/`subprojects` blocks.
- **Scripts and infra** (read-only explorer): shell in `scripts/`, `docker/scripts/` and `.agents/hooks/`, the Python in `docker/scripts`, `.github/workflows`, the Dockerfiles and `docker/compose.yaml`, with `.agents/rules/docker.md` for the stack. It looks for:
  - Helpers copied between scripts: XRPC and `curl` wrappers, session login, JSON field extraction, `.env` and `local.properties` writing, logging and `die`, wait-for-service loops, argument parsing. The home is a sourced file (say `scripts/lib/*.sh` or `docker/scripts/lib.sh`); it names which scripts would source it and checks they run from places that can reach it (CI, Docker containers, the hooks' working directory).
  - Python smoke tests repeating what a shell smoke test or a Kotlin test already covers, or each other's helpers.
  - A script that redoes what a Gradle task, another script or a documented command in AGENTS.md already does.
  - CI: setup steps several jobs or workflows repeat (checkout, JDK, Gradle, Docker login and metadata) that a composite action in `.github/actions/` or a reusable workflow could hold, and one action pinned at different versions or by tag in one place and by SHA in another.
  - Dockerfiles: the same base image pinned differently, stages two images could share, and the same install or build steps repeated.
- **Libraries** (full-capability, report-only, can load skills): hand-rolled general-purpose code (geo math, time, encodings, compression, retry, caches, CSV, and so on). For Kotlin it checks every candidate with the `kotlin-multiplatform-libraries-expert` skill and reports only verified coordinates, with target support confirmed. For Swift it first checks whether an Apple framework or a package the app already pulls (Nuke, FITSwiftSDK, libwebp; the Xcode project's package references) does it, then Swift Package Index or the package's repository, and reports only maintained, permissively licensed SPM packages that support iOS 18, with the version checked. For scripts it flags JSON handled with `grep`/`sed` where `jq` (already used here) fits, hand-written retry or polling a tool's own flag covers (`curl --retry`, `docker compose up --wait`), and CI steps an official or well-kept action does, checked for a current release and its pinning matching the repo's. For the build, a hand-written task or check a maintained Gradle plugin covers, with the plugin's version and Gradle compatibility checked.

Each agent returns up to ~15 findings, each with a title, file:line, what repeats, the suggested home or library, effort (S/M/L), and whether the repetition is intentional.

## 3. Don't recommend

- An atproto SDK (Ozone etc.), or replacing the hand-written XRPC/OAuth/DPoP layer in `core/atproto`. That is a hard project rule.
- A client library without a wasmJs target, unless the code sits in a platform source set the library covers.
- Merging `expect`/`actual` pairs that differ on purpose (a platform's own API behind one signature), or lexicon mirrors that must match their JSON field for field.
- Merging shapes that look alike but carry different privacy rules. Two queries that differ only in which tier they admit are not duplicates.
- Moving logic from Kotlin into Swift, or sharing a Compose view with iOS: the iOS app ships no Compose UI (`checkIosDependencies`). Logic a SwiftUI view and a Compose UI both repeat moves down into the shared Kotlin contract or presenter.
- Editing generated Swift (`Design/Generated`, the String Catalog). Their sources are `strings.xml`, `AppIcon.kt` and the drawables, through `generateIosResources`.
- A Kotlin signature Swift export can't carry (a Compose type, `Pair`/`Triple`, a parameter named `self`, a type from a module `iosExport/build.gradle.kts` hides) to share code with Swift.
- A Swift wrapper for what stays the system's: sheets, menus, alerts, date and photo pickers, toggles, segmented pickers, `refreshable` (`adaptive-ui.md`).
- Editing a committed Flyway migration, or merging migrations. Migrations are immutable (`appview.md`); repetition between them is history, not debt.
- Changing a published lexicon's wire shape to share a def: a `defs` extraction must keep every record and response byte-for-byte the same (no new `$type` in a union, no renamed field).
- Replacing the pinned and patched Docker images (`docker.md`), or unpinning a CI action pinned by SHA.
- Merging the `.claude/` and `.agents/` copies of a skill, rule or hook: one is a symlink to the other by design (`check-agent-sync.sh`).
- Moving a script that CI, a workflow, a Dockerfile, a hook or AGENTS.md names without listing every place that names it.

Spot-check every finding you keep against the code. An agent's "duplicate" is a claim, not proof.

## 4. Report

Write `build/reports/reuse-audit.md`. It's gitignored, so nothing tracked changes. Use three sections: Duplicates, Shared-home candidates, Library replacements. Within each, rank findings by value against effort, tag each with its area (client, server, iOS, lexicon, build, scripts, CI, Docker), and keep each to a few lines: locations, what repeats, the proposed extraction or library, and effort. End with the CPD clusters and scan leads rejected as false positives, one line each, so the next run doesn't chase them.

In chat, summarize the top items and offer them as follow-up work. Once the remaining CPD clusters are cleaned up, suggest lowering the threshold or wiring `cpdCheck -Pcpd.fail=true` into CI.
