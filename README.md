# Activity Tracker

[![CI](https://github.com/solcott/activity-tracker/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/solcott/activity-tracker/actions/workflows/ci.yml)

A social activity tracker for athletes, built on the [AT Protocol](https://atproto.com), the open network behind
Bluesky. Athletes own their data: activities, likes, comments, follows, gear and profiles are records in each
athlete's own repository (their PDS), and this project's AppView indexes them from the network and serves feeds,
segments and leaderboards. One Kotlin Multiplatform codebase runs on Android, iOS, the web and desktop.

<p>
  <img src="androidApp/src/screenshotTestDefaultDebug/reference/io/github/solcott/activitytracker/android/screenshots/FeedScreenshotsKt/FeedLoaded_400x1000_28c0a104_0.png" width="200" alt="Feed">
  <img src="androidApp/src/screenshotTestDefaultDebug/reference/io/github/solcott/activitytracker/android/screenshots/ActivityDetailScreenshotsKt/ActivityDetailLoaded_400x1000_28c0a104_0.png" width="200" alt="Activity">
  <img src="androidApp/src/screenshotTestDefaultDebug/reference/io/github/solcott/activitytracker/android/screenshots/SegmentLeaderboardScreenshotsKt/SegmentLeaderboardLoaded_400x500_323b3034_0.png" width="200" alt="Segment leaderboard">
  <img src="androidApp/src/screenshotTestDefaultDebug/reference/io/github/solcott/activitytracker/android/screenshots/ProfileScreenshotsKt/ProfileLoaded_400x500_323b3034_0.png" width="200" alt="Profile">
</p>

<sub>Screenshots are the app's screenshot-test references, rendered from fixture data.</sub>

## Features

- **Record and import.** GPS recording on phones, with pause, auto-recovery and privacy zones. Import and export of
  FIT, GPX and TCX, plus dive logs (Garmin, Shearwater, UDDF, Subsurface) with gases, tanks and depth profiles.
- **Rich activity pages.** Maps (MapLibre), elevation, heart rate, power curve, zones, laps, multisport legs,
  swim lengths and strength sets, which can also be typed or corrected by hand. Recordings from several devices can
  be combined into one activity.
- **Segments.** Trail segments imported from OpenStreetMap and public agency data or created by athletes, matched
  against tracks in the background, with leaderboards (age, weight and gender brackets), mayors and
  community-voted names.
- **Privacy per detail.** Each activity is Public, Followers, Mutuals or Only me, and each category of detail (map,
  heart rate, power, start time…) can be narrower. Non-public data lives in ATProto *spaces*, and the AppView
  serves each piece only to the viewers its tier admits.
- **Social.** Follows (with approval), likes, comments with audiences, blocks, mutes, reports and labels.
- **Gear.** Bikes, shoes and components with usage totals, and sensors.

## Architecture

```mermaid
flowchart LR
  subgraph Clients["Clients: Android, iOS, Web, Desktop"]
    UI["Compose UI + Circuit presenters"] --> Outbox["Room outbox"]
  end
  Outbox -- "putRecord (OAuth + DPoP)" --> PDS["Athlete's PDS<br/>repo + spaces"]
  PDS --> Relay["Relay"] --> Jetstream["Jetstream"]
  Jetstream --> AppView["AppView (Ktor)"]
  PDS <-- "space sync, access checks" --> AppView
  AppView --> DB[("Postgres")]
  UI -- "XRPC queries (service-auth JWT)" --> AppView
```

Clients write straight to the athlete's PDS through an offline-first outbox. The AppView never writes to a
repository: it tails Jetstream, indexes records into Postgres and answers `app.activitytracker.*` queries. It also
syncs the athletes' non-public spaces as their managing app, and decides who may read what. The lexicons in
`lexicons/` are the schema source of truth, mirrored by hand in `core/lexicon` and shared by clients and server.

## Tech highlights

- **Kotlin Multiplatform** on four targets with a shared **Compose Multiplatform** UI that follows each platform's
  conventions. **Circuit** handles screens, **Metro** handles compile-time DI, and **Room 3** caches on every target
  (SQLite-WASM in a Web Worker on the web).
- A hand-written **ATProto client** on Ktor: XRPC, identity resolution, OAuth with PAR, PKCE and DPoP, and
  service-auth JWTs. No SDK, so it also runs on Kotlin/Wasm.
- A **Ktor + Postgres AppView**: a Jetstream indexer, a spaces syncer, ES256K/ES256 JWT verification, a background
  segment matcher and Flyway migrations.
- Per-platform **FIT decoders** and GPX, TCX, UDDF and Subsurface readers and writers.
- **Quality gates**: tests on the JVM for every module, Android screenshot tests for every screen, ktfmt, detekt with
  the repo's own rules, Compose stability checks, Gradle convention plugins and a local Docker ATProto network for
  end-to-end runs.

## How it was built

This project was developed with AI coding assistants (Claude Code, Antigravity) under a spec-driven workflow with
[OpenSpec](https://github.com/Fission-AI/OpenSpec). Each feature starts as a change with a proposal, a design, delta
specs and tasks. It is then implemented and verified, and archived into the living specs:

- [`openspec/specs`](openspec/specs): what the system does today, by capability
- [`openspec/changes/archive`](openspec/changes/archive): every change, with its reasoning
- [`AGENTS.md`](AGENTS.md), [`.agents/`](.agents) and [`.claude/`](.claude): the project rules, skills, hooks and
  subagents the assistants work under

## Local development

Requires JDK 25, Docker, Android SDK (for Android), Xcode (for iOS), and `cloudflared` for device mode and
native sign-in (`brew install cloudflared`).

The build resolves [kmp-dataresult](https://github.com/solcott/kmp-dataresult) from Maven Central (its
`-SNAPSHOT` versions from the Central snapshot repository). To build against a local checkout instead, name it
in `~/.gradle/gradle.properties` (an absolute path):

```properties
dataresult.dir=/path/to/kmp-dataresult
```

```bash
scripts/dev.sh --seed alice     # Docker stack, tunnel, local.properties, AppView, adb reverse, alice.test
scripts/dev.sh status           # what's running, and whether the tunnel URL, AppView and local.properties agree
scripts/dev.sh down             # stop the AppView, the tunnel and the containers (data is kept)
```

`scripts/dev.sh` is safe to re-run: it checks each piece and only starts, restarts or rewrites what is
missing or stale. When the tunnel URL changes it rewrites `local.properties`, restarts the AppView and
reinstalls the Android debug app on connected devices (`--android` forces the reinstall, `--no-android`
and `--no-tunnel` skip those steps). The AppView and tunnel run in the background with logs in `.dev/`.
The steps below are what it automates.

```bash
cp docker/.env.example docker/.env
docker compose -f docker/compose.yaml up -d      # PLC :2582, PDS :2583, relay :2470, Jetstream :6008, Postgres :5433
docker/scripts/create-account.sh alice          # creates alice.test (password in docker/.env)
./gradlew :server-appview:run                    # AppView on :8081
scripts/run-appview.sh                           # or the same as a plain JVM: no Gradle daemon stays busy while it runs
./gradlew :webApp:wasmJsBrowserDevelopmentRun       # web app on http://127.0.0.1:8080
./gradlew :desktopApp:hotRun --auto                  # desktop app with Compose Hot Reload
```

Segments get their elevation gain and loss from terrain tiles along their line until enough athletes have
ridden them. To have terrain locally, fetch the tiles for the area you test in (a region preset or a
`west,south,east,north` box); `./gradlew :server-appview:run` picks up `build/terrain`:

```bash
scripts/terrain-fetch.sh us-vermont             # Terrarium tiles at zoom 12 into build/terrain
```

Elsewhere, set `TERRAIN_TILES_DIR` (and `TERRAIN_TILES_ZOOM` for another zoom). The tiles are the
[Terrain Tiles](https://registry.opendata.aws/terrain-tiles/) on AWS Open Data, built by Mapzen/Tilezen from
3DEP, SRTM, GMTED2010, ETOPO1 and other open sources; their
[attribution](https://github.com/tilezen/joerd/blob/master/docs/attribution.md) must be shown wherever
derived elevation is credited.

Some land managers publish whether each trail is open right now (segments/official-trail-status). To have the
AppView poll them, set `TRAIL_DATASETS_DIR` in `docker/.env` to a folder of mapping files, such as the repo's
`scripts/segment-datasets`: each mapping with a `status` block is read once per its interval (Draper City's every 15
minutes), keys and status only, and segment and path views carry `officialStatus` while the feed is fresh. Polling
reads the land managers' real servers, so it's off unless set.

To watch the AppView's background work, set `METRICS_PORT` in `docker/.env` (for example `9464`): it then serves
Prometheus metrics at `http://127.0.0.1:9464/metrics` (`METRICS_HOST` to bind elsewhere), never on the public port:
Jetstream lag, segment job queues and failed jobs per kind, space sync failures, labeler cursors, each background
worker's state and restarts, and request timings by route. `/xrpc/_health` says the process answers; `/xrpc/_ready`
answers 503 while the database doesn't.

The first `up` builds PLC, the relay and Jetstream from source, which takes a few minutes. The PDS is
Bluesky's standard PDS distribution at `@atproto/pds` 0.6.0 (the first release with atproto Spaces), pinned by
digest and native on Apple Silicon. It migrates its own databases, but not those of the earlier Spaces alpha image: a
stack made under the alpha needs `scripts/dev.sh --reset`. `docker/scripts/spaces-smoke.sh alice`
checks that it serves Spaces. Spaces' managing-app callouts reach the AppView only through the tunnel below. The relay
and Jetstream are pinned and carry one-line patches that let them reach a plain-HTTP `localhost` PDS in localhost mode
(see `docker/relay.Dockerfile` and `docker/jetstream.Dockerfile`). The AppView starts at Jetstream's
live tip on first run, so records written before it first connects are not indexed.

### Device mode (the normal setup)

Device mode puts the PDS, PLC and the AppView on stable public HTTPS hostnames through a named Cloudflare
tunnel. Every client uses them: a physical phone can sign in and upload from anywhere, on Wi-Fi or cellular, and
web and desktop on the Mac talk to the same hosts. You need a domain whose nameservers are on Cloudflare (the
free plan is enough). Use your own domain: nothing in the repo names one. Without one, everything runs in
localhost mode (below).

1. Pick a host one label below your zone and add it to `~/.gradle/gradle.properties`, so every checkout and
   worktree uses it (`local.properties` works too, for one checkout; the Gradle user home wins when both set
   it). PLC and the AppView get siblings, because Cloudflare's free certificate covers `*.example.com` but not
   `*.dev.example.com`:

   ```properties
   activitytracker.deviceHost=dev.example.com   # PDS; PLC on plc-dev.example.com, AppView on appview-dev.example.com, group host console on groups-dev.example.com, web dev server on web-dev.example.com
   ```

2. Set it up once. This logs `cloudflared` in, creates the `activitytracker-dev` tunnel, adds the five DNS
   records and writes `~/.cloudflared/activitytracker-dev.yml` (rerun it after pulling a change that adds a
   hostname; it only adds what's missing, and restarts a running tunnel when its ingress changes):

   ```bash
   scripts/dev.sh device-setup
   ```

3. Switch the stack over. Accounts' DID documents name their PDS's hostname, so switching modes deletes the
   local data (`--reset` asks first), and `scripts/dev.sh` refuses to start in the other mode without it:

   ```bash
   scripts/dev.sh --reset --seed alice
   ```

4. Rebuild the apps. They read the device host too, and derive the AppView's URL (and so the native
   redirect scheme) from it: `appview-dev.example.com`. A free Personal Team signature is enough on iOS.

The Docker stack is shared by every checkout, and `scripts/dev.sh` reads its mode from the running PDS, so a new
worktree comes up against it without `--reset`. The PDS requires invite codes in device mode, since its hostname
is public. The account scripts mint one through the admin API, so `--seed` and `create-account.sh` work as usual.
Web and desktop now go through the tunnel too, so keep it up (`scripts/dev.sh` starts it). Run
`scripts/dev.sh down` when you aren't using it. With the web dev server running
(`./gradlew :webApp:wasmJsBrowserDevelopmentRun`), `https://web-dev.example.com` opens the web app from any device,
and signing in there works: off `127.0.0.1` the web app signs in as the AppView's hosted web client, whose allowed
origins the local AppView takes from the device host (`APPVIEW_WEB_ORIGINS`). To go back, remove `activitytracker.deviceHost` and run
`scripts/dev.sh --reset`.

Already on device mode with the host in `local.properties`? Move the line to `~/.gradle/gradle.properties` (optional)
and run `scripts/dev.sh`: it moves the ingress file from `.dev/` to `~/.cloudflared/` and restarts the tunnel once,
with no `--reset`. Rebuild web and desktop to pick up the public hosts.

### Localhost mode (no device host)

With no `activitytracker.deviceHost` anywhere, the stack and the clients use the `localhost` ports.

Sign in on the web or desktop app with `alice.test`. Both use the ATProto *loopback* OAuth client in either
mode, so they need no hosted client metadata. The desktop app catches the redirect on `127.0.0.1:8091`.

**Native (Android/iOS) sign-in** needs OAuth client metadata the PDS can fetch over HTTPS, so expose
the AppView through a tunnel. The tunnel URL is set once and everything else (client ID, the redirect
scheme `com.trycloudflare.<name>`, the Android manifest, the AppView's `APPVIEW_PUBLIC_URL`) derives from it:

```bash
brew install cloudflared
cloudflared tunnel --url http://localhost:8081   # prints https://<name>.trycloudflare.com
echo "activitytracker.appviewPublicUrl=https://<name>.trycloudflare.com" >> local.properties
./gradlew :server-appview:run                    # restart so it serves the new URL
```

Then rebuild the apps. Quick tunnels get a new hostname each run, so update the property each time
(or pass `-Pactivitytracker.appviewPublicUrl=...`).

With a tunnel set, the AppView's DID is the tunnel host. `:server-appview:run` also sets
`APPVIEW_EXTRA_AUDIENCES=did:web:localhost%3A8081` so the web and desktop apps keep working against the same
AppView. Device mode doesn't need it: every client addresses the AppView by its public DID.

`:server-appview:run` also sets `APPVIEW_ALLOW_PRIVATE_ADDRESSES=true` unless the environment sets it. Outside local
dev the AppView refuses to fetch from private, loopback or link-local addresses it learns from DID documents and handles,
and every PDS and `did:web` on the local stack is `localhost`. It logs a warning at startup while the flag is on.

An operator can rebuild one account's indexed state from its repo and spaces when the AppView missed events (admin/repo-reindex;
the admin site's account page offers it). `REINDEX_MAX_CAR_BYTES`, `REINDEX_MAX_BLOCKS`, `REINDEX_TIMEOUT`, `REINDEX_WATCH_GRACE`
and `REINDEX_PARALLELISM` bound it; `docker/.env.example` lists their defaults.

- **Android** (emulator, or a device over USB/wireless adb): run `adb reverse tcp:2582 tcp:2582` (and 2583,
  8081) so the device's `localhost` reaches the stack. Repeat after the emulator/device reconnects.
- **iOS Simulator** shares the Mac's network, so it needs nothing extra.
- **Physical iPhone or iPad** (or any device off your Mac) needs **device mode**, above: in localhost mode the
  PDS identifies itself as `http://localhost:2583` (in DID docs and as the OAuth issuer), which a phone can't
  reach, and iOS has no `adb reverse`.

### Tracing recompositions (Android)

Debug builds of `:androidApp` carry `androidx.compose.runtime:runtime-tracing`, so a system trace shows each composable
as a slice and links every state write to the recomposition it caused. Release builds don't: the library's broadcast
receiver is exported without a permission. To see why a screen recomposes, install the debug app on an API 29+ device
or emulator, open the screen, then run `scripts/compose-trace.sh -t 10` (or stop it with Ctrl+C) while you use it. Open
the zip it writes to `build/compose-trace/` in [Perfetto](https://ui.perfetto.dev). Recomposition tracing slows
composition, so use the trace to find causes, not to time them. Android Studio's profiler (CPU timeline, then System
Trace) shows the composables too. Find unstable parameters first with `./gradlew composeStabilityCheck`.

## Layout

| Path | What |
|---|---|
| `lexicons/` | Lexicon JSON (`app.activitytracker.*`), the schema source of truth |
| `core/lexicon` | Kotlin models + typed XRPC method descriptors, shared by clients and AppView |
| `core/atproto` | XRPC client, identity resolution, OAuth (PAR/PKCE/DPoP), service auth |
| `core/data` | Room 3 cache + outbox, repositories, Metro bindings |
| `core/location` | GPS trackers per platform, recording engine, polyline/GPX |
| `core/activityfile` | FIT, GPX, TCX, UDDF, Subsurface and Shearwater readers and writers, per-platform FIT decoders |
| `core/textfield` | The text field state a screen's `State` holds: Compose's own class everywhere but iOS, where Swift can read and set it |
| `feature/<name>/{api,presenter,ui}` | One feature each: its Circuit contracts (`Screen`, `State`, `Event`), presenters (Compose runtime, no UI) and UIs |
| `app/common/{api,presenter,ui}` | What several features share: contracts, presenter helpers, domain widgets |
| `ui/designsystem`, `ui/resources` | Adaptive components, theme and charts; every string and drawable |
| `app/fixtures` | Sample states for every screen, used by UI tests, previews and screenshot tests |
| `app/host` | The presenter host: runs screens' presenters and their navigation with no UI, for a shell that draws them natively, and holds the session logic both shells share |
| `composeApp` | The app shell: `App`, navigation, Metro graphs and scopes, platform actuals |
| `androidApp`, `iosApp`, `webApp`, `desktopApp` | Thin platform shells (entry points, graph roots); `androidApp` also holds the screenshot tests |
| `iosShell`, `iosExport` | The Kotlin entry points `iosApp`'s Swift calls, and the Swift export build that hands them, every feature's contracts and the text field state to Xcode |
| `web/sqlite-worker` | SQLite-WASM Web Worker backing Room on the web |
| `server/appview` | Ktor AppView: Jetstream indexer, spaces syncer, XRPC queries, segment matcher, did:web |
| `server/segment-importer` | CLI that turns OSM and agency trails, downhill pistes and ski lifts into candidate segments and publishes ridden ones, and publishes OSM dive sites |
| `docker/` | Local ATProto network |
| `build-logic`, `config/` | Gradle convention plugins and the detekt config |
| `detekt-rules` | The repo's own detekt rules, run by every module's detekt |
| `samples/` | Third-party sample files for trying imports by hand |
| `scripts/` | Local environment, segment import and repository checks |
| `openspec/` | Specs and the change history (see [How it was built](#how-it-was-built)) |

## Known gaps

- A recording goes on with the screen off or the app in the background, but if the system kills the app it doesn't restart on its own: the next launch offers it back to resume, save or discard. Restarting by itself would need "Allow all the time" location access, which the app doesn't ask for.
- The recording notification on Android shows distance in the device region's units, not the athlete's chosen ones.

## License

[Apache License 2.0](LICENSE). Third-party sample and test files keep their own licenses, which sit beside them in
[`samples/dive-logs/`](samples/dive-logs) and [`core/activityfile/src/jvmTest/resources/dives/`](core/activityfile/src/jvmTest/resources/dives).
