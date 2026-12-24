# AGENTS.md

This file provides guidance to AI coding assistants (Claude Code, Antigravity) when working with code in this repository. Configuration across `.agents/` and `.claude/` is kept synchronized via symbolic links.

## Project

A Kotlin Multiplatform activity tracker for athletes, backed by ATProtocol. Clients target Android, iOS, Web (wasmJs) and Desktop (JVM). Android, desktop and web share a Compose Multiplatform UI; the iOS app draws every screen in SwiftUI over the same presenters and ships no Compose UI. GPS recording is phone-only: desktop and web offer manual entry only. The backend is our own AppView (Ktor + Postgres). User data lives in each user's PDS. See [README.md](README.md) for local setup.

## Commands

```bash
./gradlew check                                   # all tests on all targets + Android lint + ktfmt + detekt + sorted deps + lintNonKotlin
./gradlew fastCheck                               # check without the wasm and iOS compilations and the screenshot suite: run it while working, check before a merge
./gradlew format                                  # format Kotlin/scripts (ktfmt kotlinlang style), sort dependency blocks, and format Swift (swift-format, macOS), shell (shfmt) and TOML (Taplo)
./gradlew lintNonKotlin                           # Swift (swift-format, SwiftLint; macOS only), shell (ShellCheck, shfmt), workflows (actionlint), Dockerfiles (Hadolint), TOML (Taplo); all in check
./gradlew composeStabilityCheck                   # fail on unstable Compose params (and State fields in -api modules); reports in build/compose/stability
./gradlew cpdCheck                                # duplicated Kotlin across modules and Swift in iosApp (PMD CPD), report-only: build/reports/cpd/cpd.txt, cpd-swift.txt; -Pcpd.minTokens=N, -Pcpd.fail=true
./gradlew checkModuleBoundaries                   # fail when a presenter and a UI module depend on each other, or a feature reaches past another's -api
./gradlew detektBaseline                          # regenerate each module's detekt-baseline.xml (config: config/detekt/detekt.yml)
./gradlew :core-atproto:jvmTest --tests "*.OAuthFlowTest"   # single test: fastest on the jvm target
./gradlew :core-lexicon:iosSimulatorArm64Test     # iOS tests run on the simulator
./gradlew generateLexiconModels                  # write each lexicon module's generated namespaces (its overrides' `generated`) into its build/generated/lexicon; compiles run it
./gradlew lintLexicons                            # goat lex lint over lexicons/ (in lintNonKotlin and check); LexiconMirrorTest in :core-lexicon:jvmTest checks the Kotlin mirror against them
./gradlew :server-appview:test                    # AppView tests (H2 in PostgreSQL mode, no Docker needed)
./gradlew -p build-logic :convention:test         # convention plugin TestKit tests
./gradlew generateIosResources                    # rewrite the iOS String Catalog, AppIcon.swift and sport images from strings.xml, AppIcon.kt and the drawables (check fails when they differ)
./gradlew :detekt-rules:test                      # the repo's own detekt rules (UseTextFieldState, UseAppTextFieldState, UseSingleFlight, UseRunSuspendCatching, NoSystemClockInUi, NoPairInApi, NoDirectPdsWrites, NameGeneratedLexiconArguments, NoListRemoveFirstLast, NoSaveInTopBar, ShowHandlesNotDids)
./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest"   # every content-loading screen's samples against ui/content-loading
./gradlew :androidApp:testDebugScreenshotTestDefaultTestSuite     # screenshots vs references (part of check; skipped while what it reads is unchanged since it passed, -PscreenshotTest.rerun runs it anyway); report in androidApp/build/reports/tests/
./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite   # rewrite references in androidApp/src/screenshotTestDefaultDebug/reference after an intended UI change
scripts/ios-test.sh [-n 4] [--no-build]           # the iOS app's Swift tests after one build, as several processes at once, each on its own iOS 26.0 simulator (one process takes over 20 minutes)
scripts/gradlew-queued.sh <tasks>                 # ./gradlew once one of GRADLE_SLOTS (default 2) machine-wide build slots frees, so parallel sessions queue instead of swapping (gradle-runner uses it)
./gradlew :androidApp:testDebugScreenshotTestDefaultTestSuite -PscreenshotTest.forks=2   # screenshot forks sharing a 4g heap budget (default 4 x 1g)
scripts/check-agent-sync.sh                       # Claude Code <-> Antigravity config symlinks (OpenSpec skills included) and hook parity
scripts/check-public-safety.sh                    # no un-noted activity files, openspec/ screenshots or home-folder paths in tracked files (CI runs it)
scripts/ci-code-changed.sh <base> <head>          # CI's build gate: false when only *.md, openspec/, .agents/ or .claude/ changed, so CI skips the Gradle job

./gradlew :webApp:wasmJsBrowserDevelopmentRun     # web app; PORT env overrides 8080
./gradlew kotlinWasmUpgradeYarnLock               # after an npm dependency change: refresh kotlin-js-store/wasm/yarn.lock (Yarn, so the *PackageLock tasks fail)
./gradlew :desktopApp:hotRun --auto               # desktop app with Compose Hot Reload (reloads on save); :desktopApp:run without
./gradlew :desktopApp:buildMacLocationHelper     # macOS only: the helper app map browse asks for the location (run and hotRun build it)
./gradlew :androidApp:installDebug
./gradlew :androidApp:generateReleaseBaselineProfile   # regenerate the committed Baseline Profile on the connected emulator (API 33+) with the local stack up
scripts/compose-trace.sh -t 10                    # Perfetto trace of the debug app with composables and the state writes behind each recomposition (API 29+)
./gradlew :server-appview:run                     # AppView on :8081; defaults target the docker stack; METRICS_PORT=9464 adds Prometheus /metrics there (loopback)
scripts/run-appview.sh                            # the same AppView as a plain JVM, so no Gradle daemon stays busy while it runs (scripts/dev.sh uses it)
scripts/segment-import.sh us-utah --all           # import a preset region's OSM segments and publish them; each importer step, datasets, dive sites, terrain: the segment-import skill
scripts/dev.sh [--seed alice]                     # whole local env: Docker, tunnel, local.properties, AppView, adb reverse (idempotent)
scripts/dev.sh status | down
docker compose -f docker/compose.yaml up -d       # local PLC/PDS/relay/Jetstream/Postgres
docker/scripts/create-account.sh alice            # alice.test on the local PDS; every local .test account's password is TEST_ACCOUNT_PASSWORD in docker/.env.example, which agents may read (not docker/.env)
# production ops: docs/runbooks/appview-production.md (scripts/fly-setup.sh, run by the operator) and appview-backup-restore.md (scripts/appview-restore-drill.sh)
```

iOS: open `iosApp/iosApp.xcodeproj`, or run `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGN_IDENTITY=- build`. Keep the ad-hoc signature: an unsigned build (`CODE_SIGNING_ALLOWED=NO`) can't use the Keychain, so sign-in fails with `-34018`. The app is SwiftUI over the shared presenters through Swift export (`:iosExport` exporting `:iosShell` and every screen contract), and no Compose UI may reach it. Swift export, its stub check, the generated iOS resources and the Swift tests: `ios.md`.

Wasm tests are disabled. Client modules also have a `jvm()` target so tests (Room in-memory, Ktor `MockEngine`, `circuit-test`) run on the JVM.

## Architecture

**Data flow.** Clients write records straight to the user's PDS with `putRecord`, using DPoP-bound OAuth tokens; the AppView never writes to repos or spaces. It tails Jetstream (filtered to `Nsid.indexedCollections`), indexes records into Postgres and serves `app.activitytracker.*` queries, which clients call with short-lived service-auth JWTs the PDS mints (`ServiceAuthAuthenticator`; `ServiceAuthVerifier` requires their `lxm` to be the called method). Privacy invariants every change keeps: every repo record is public, so anything non-public lives in the athlete's spaces (an activity's Followers, Mutuals and Only me tiers, their `self` and `interactions` spaces), never in a record; each detail category is never wider than its activity (`DetailCategory`, `ActivityLayout`); the AppView, the spaces' managing app and syncer, serves non-public data only to viewers its tier admits (`visibleTo`, `SpaceAccess`), and what it derives from private data (efforts, leaderboards, group pairs, segment statuses and elevation, club stats) only at the narrowest tier it came from or as totals and counts; blocks hide two athletes from each other everywhere, mutes hide the muted from the muter; only effective follows count (`effectiveFollow()`); a quote or repost never widens what it shows. The full catalogue of what the AppView stores and serves to whom, per feature, is `privacy-model.md`: read it before changing what a query returns, what an index stores or where a client writes.

**Lexicons.** `lexicons/**.json` is the schema source of truth. Two modules mirror it as `@Serializable` models plus typed `XrpcQuery`/`XrpcProcedure` descriptors, which both the client (`XrpcClient`) and the AppView routes use: `core/lexicon-atproto` the upstream lexicons (`com.atproto`, `app.bsky`, `org.atgrp`, `community.lexicon`, `space.for-my`, vendored verbatim and pinned in `lexicons/upstream.json`) and the base types, and `core/lexicon` ours (`app.activitytracker`, `Nsid`, which aliases the upstream `AtprotoNsid`), each with its own `lexicon-overrides.json` for the namespaces it owns. Both are hand-written, except the namespaces the overrides mark `generated` (`org.atgrp`, `community.lexicon`, `space.for-my`, and `app.activitytracker`'s `actor`, `club`, `gear`, `goal`, `graph`, `importer`, `moderation`, `notification`, `place`, `richtext` and `space`, and `feed`, its records, views and queries), which `:tools-lexicon` generates from the JSON, and checked against the JSON by each module's `LexiconMirrorTest`, with every deliberate difference declared in that module's `lexicon-overrides.json` (dev/lexicon-mirror). `:core-lexicon-atproto` and `:core-atproto` hold no app code (`checkModuleBoundaries`): app scopes, keys and lexicons stay on our side of that line (dev/module-boundaries). A lexicon change updates the JSON, the Kotlin model, and the AppView indexer/views together. Lexicons have no floats, so units are integers. Records carry `$type`. Serialize lexicon data only with `AtJson`. All repo records are public, so never put private data in a record: a non-public profile detail goes to the athlete's tier space for its visibility instead (`ProfileRepository`, `AthleteSpaces`).

**Writes go through the outbox.** `ActivityRepository` enqueues each write into a Room outbox with a client-generated TID rkey. `OutboxProcessor` drains it with idempotent `putRecord`s. The UI updates optimistically, and the AppView catches up via Jetstream. The database, the outbox, `SessionClients` and the own-record helpers are `:core-data-base` (`core/data`'s packages, in `core/data-base`), which names no domain: each queued operation kind and each domain's discard cleanup is contributed into it (`OutboxOperation` into a map by kind, `OutboxDiscards` into a set), and `:core-data`, which holds the repositories, exposes it. The domain packages are layered (dev/module-boundaries, `DomainLayersTest`): the bottom layer is four modules beneath `:core-data`, which re-exports them (`api`) and never the other way: `:core-data-feedstate` (`feedstate`), `:core-data-auth` (`auth`, `account`), `:core-data-moderation` and `:core-data-recording`, each depending on `:core-data-base` and on no other; then `activity` in `:core-data-activity`, `feed` in `:core-data-feed` and `profile` in `:core-data-profile`, then `units` in `:core-data-units`; then `amenities`, `clubs`, `sites`, `export`, `gear`, `importsave`, `invites`, `segments` and `sport`, each in a `:core-data-<domain>` of its own that depends on no other of the nine; then `goals` in `:core-data-goals` and `inbox` in `:core-data-inbox`, above those nine and apart from each other; each module depends only on the modules below it, and `:core-data` holds no domain code, only the `api` re-exports and the `jvmMain` test helpers. The overlays the feed lays over its reads are `FeedState` (`feedstate`), which `activity` writes to, and where a lower domain needs a higher one it declares a hook the higher one contributes (`PublishedTypes`, `TrainingVisibility`, `QueuedSaves`, `SegmentTrackWrites`, `ClubFeedDefaults` in `activity`; `AccountCleanup`, `PendingWorkCheck`, `SignInRedirect` sets in `auth`).

**Screens span three modules, per feature.** A feature lives in `feature/<name>/{api,presenter,ui}`: `Screen`, `State` and `Event` in `-api`, presenters (Compose runtime, no UI; text field state is the app's `TextFieldState` from `:core-textfield`, owned by the presenter) in `-presenter`, UIs in `-ui`. Presenters and UIs never depend on each other, a feature reaches another only through its `-api`, and no `-api` module depends on `:core-data` or `:core-atproto` (`checkModuleBoundaries`, in `check`). Shared homes: `:app-common-api`/`-presenter`/`-ui`, `:ui-designsystem`, `:ui-resources` (every string and drawable), `:core-model` (pure client models and the contracts' value types), `:app-host` (the presenter host a native shell draws), `:app-links` (every screen's URL) and `:app-fixtures` (sample states for UI and screenshot tests). The full module map: `compose-screens.md`.

**DI (Metro) and scopes.** `AppScope` holds app-wide singletons (HTTP, OAuth, Room, `ActivityRecorder`, `AuthCoordinator`). `SessionScope` is one signed-in account: a `SessionGraph` graph extension created with the `OAuthSession` and dropped on sign-out. `AppGraph` and `SessionGraph` live in `:app-graph` and name no UI; `composeApp` contributes `AppCircuits` and `SessionCircuits` (the Circuits, `Ui.Factory` and `SubUiFactory` sets) to the Compose apps' graphs, so the iOS graph (`IosAppGraph`, `:app-graph`'s `iosMain`) binds no UI factory. `App.kt` renders `LoginScreen` on `AppCircuit` when signed out and a `key(did)` `SessionGraph`'s `SessionCircuit` when signed in. Platform pieces (DB builder, `LocationTracker`, `AuthBrowser`) are contributed from each module's platform source sets. Desktop and web bind `UnsupportedLocationTracker` (`nonMobileMain`), whose `isSupported = false` hides Record in the feed. Map browse reads where to open from a one-shot `PlaceLocator` instead (`TrackerPlaceLocator` over the GPS, so none on web); desktop replaces it with `DesktopPlaceLocator` (`desktopApp`), which asks the OS (a Swift helper app built by `buildMacLocationHelper` on macOS, PowerShell's WinRT `Geolocator` on Windows, GeoClue over D-Bus on Linux) and records nothing.

**Theme and adaptive UI.** On Android, desktop and web one shared UI follows each platform's conventions. Screens build from the `ui/adaptive` wrappers (`:ui-designsystem`) (`AppScaffold`, `AppButton`, …), never the Material widgets they wrap; detekt's `UseAdaptiveComponents` enforces this.

**Hard rule:** no Ozone or other atproto SDK in client code. Ozone has no wasmJs target. The XRPC layer is hand-written on Ktor in `core/atproto`. A hook enforces this.

**Prefer libraries.** Before writing general-purpose code (geo and math, parsing and file formats, encodings, compression, date and time, retry and backoff, caching, collections, UI components a Compose library already ships), search for an established library and use it instead. For client code, look it up with the `kotlin-multiplatform-libraries-expert` skill (klibs.io) and confirm it covers every target of the source set it goes in (`commonMain` needs wasmJs). For server or JVM-only code, check Maven Central. A good fit is maintained, permissively licensed and not much heavier than the code it replaces. Add it through `gradle/libs.versions.toml` (and `kotlinWasmUpgradeYarnLock` for an npm package). Write it ourselves only when nothing fits, and say why in the commit. Ask the user when unsure: a library that misses a target, looks unmaintained, pulls in a large dependency tree, covers only part of the need, or would replace code that already exists. Two exceptions stay ours: the hard rule above (no atproto SDK, `core/atproto` stays hand-written), and privacy and visibility logic (`visibleTo`, tiers, `SpaceAccess`). The `reuse-audit` skill finds existing hand-rolled code a library could replace.

## Where the details live

Area rules in `.agents/rules/` (mirrored in `.claude/rules/`) load when you work on matching paths:

| Rule | Covers |
|---|---|
| `atproto-guidelines.md` | Each atproto product guideline as it applies here, and what enforces it |
| `lexicons.md` | Lexicon ↔ Kotlin mirror conventions, `Nsid`, open enums, optional fields |
| `appview.md` | Any AppView file: the privacy inventory, blocks, effective follows, guarded client and identity caches, indexer idempotency, untrusted input, Flyway migrations, H2-portable SQL, routes, workers and roles |
| `privacy-model.md` | The full data-flow and privacy catalogue: what the AppView stores and serves to whom, per feature |
| `appview-visibility.md` | AppView `api/`, `index/`, `db/`: tier filtering, likes, comments, posts, gear, details, streams, `checkAccess`, recordings, combined activities, photos, timeline order |
| `appview-segments.md` | Segments, efforts, leaderboards, Mayors, candidates, names, trail detail suggestions, data quality, pins |
| `appview-trails.md` | Trail reports, official trail status, stewards, path media and membership |
| `appview-sync.md` | Space syncer, repo reindex, clubs' spaces |
| `appview-admin.md` | The admin site |
| `compose-screens.md` | Circuit screen anatomy, scopes, Metro graphs, presenter tests |
| `data-and-auth.md` | Room 3, outbox, XRPC client, OAuth flow and native client config |
| `build-logic.md` | Convention plugins, quality tooling, toolchain, TestKit |
| `docker.md` | Local PDS → relay → Jetstream stack, pinned and patched images |
| `activity-files.md` | FIT/GPX/TCX/Shearwater import, `ActivityFileReader`, per-platform FIT decoders, dive data |
| `hot-reload.md` | Desktop app, Compose Hot Reload, its MCP server (screenshots, semantic tree, clicks) for verifying UI |
| `adaptive-ui.md` | `AppTheme` per platform, the full `ui/adaptive` wrapper list, `AppShell` and per-tab back stacks, the iOS app's SwiftUI shell and design system |
| `ios.md` | The iOS build, Swift export and its guards, generated iOS resources, Swift tests and snapshots |

Use Kotlin explicit backing fields (`val x: StateFlow<T>` + `field = MutableStateFlow(...)`), not `private val _x`; a hook blocks the latter. Hooks in `.agents/hooks/` (configured in `.agents/hooks.json` and `.claude/settings.json`) also guard generated files, committed migrations and Ozone imports.
## Skills & Subagents

Custom skills live in `.agents/skills/` (`.claude/skills/` symlinks each one, the OpenSpec skills included; run `scripts/check-agent-sync.sh` after changing either side). `gradle-runner` and `lexicon-auditor` are subagents in Claude Code (`.agents/agents/`) and skills that point at them in Antigravity: prefer `gradle-runner` for any Gradle run. Before merging a change to records, scopes, sign-in or what the AppView serves, `atproto-guidelines-review` reads it against the atproto guidelines (report-only). Archive an OpenSpec change with `openspec-archive-change`.
