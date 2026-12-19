---
name: local-stack
description: Bring up, seed, smoke-test and troubleshoot the local ATProto network (PLC, PDS, relay, Jetstream, Postgres, the Ozone labeler) plus the AppView. Use when the user wants to run the app end to end, create test accounts, or asks why records aren't showing up in the AppView or feed, or when bumping the relay or Jetstream pin.
argument-hint: "[up | seed <name>... | check | moderate | debug | bump-pin]"
---

# Local stack

Pipeline: client → **PDS** :2583 → **relay** :2470 → **Jetstream** :6008 → **AppView** :8081 (Postgres :5433). PLC is :2582. The labeler, **Ozone** :3010 (`moderation.test`), takes reports the PDS proxies to it and streams labels to the AppView. The `docker.md` rule explains why the relay and Jetstream share the PDS network namespace and carry patches.

Run docker compose as `docker compose -f docker/compose.yaml ...` from the repo root. Mode: `$ARGUMENTS` (default `check`).

## up

Prefer `scripts/dev.sh [--seed <name>]` (run it in the background on a cold start; the first Docker build takes minutes). It brings up Docker, the labeler (`docker/scripts/setup-labeler.sh`), the segment importer's account (`docker/scripts/setup-importer.sh`), the admin site's operator (`docker/scripts/setup-admin.sh`), the cloudflared tunnel, `local.properties`, the AppView, `adb reverse` and, after a tunnel URL change, the Android debug app, skipping whatever is already current. `scripts/dev.sh status` is the quickest health overview. With `activitytracker.deviceHost` set (normally in `~/.gradle/gradle.properties`, which every checkout and worktree reads; `local.properties` works for one) it runs device mode, the normal setup: public HTTPS hostnames through a named tunnel, used by every client including web and desktop (README "Device mode"); the web dev server is on `web-<host>` there too, where the web app signs in from any device as the AppView's hosted web client. Without one it runs localhost mode. `--reset` switches between the modes; `dev.sh` reads the stack's current mode from the PDS container, so a new worktree comes up against a device-mode stack without it. `scripts/dev.sh status` names where the host came from. It also writes what the app's links are verified against (ui/deep-links): the debug keystore's fingerprint as `ANDROID_CERT_SHA256` in `docker/.env`, and with `activitytracker.appleTeamId` set, `APPLE_APP_IDS` and `iosApp/Config/Local.xcconfig` (the iOS app's team and associated domains on the AppView's host); the AppView serves them at `/.well-known/assetlinks.json` and `/.well-known/apple-app-site-association`, 404 while unset. Open a link with `adb shell am start -W -a android.intent.action.VIEW -d "activitytracker://profile/alice.test"` or `xcrun simctl openurl booted "activitytracker://profile/alice.test"`, or load its path on the web app. The AppView logs to `.dev/appview.log` (each start gets a fresh file; the previous run is `.dev/appview.prev.log`). The manual steps:

1. `[[ -f docker/.env ]] || cp docker/.env.example docker/.env`
2. `docker compose -f docker/compose.yaml up -d`. The first run builds PLC, the relay and Jetstream from source and takes minutes, so run it in the background and wait for it rather than polling.
   Then `docker/scripts/publish-lexicons.sh` (creates `lexicons.test` if needed, publishes our space-type and permission-set lexicons, prints its DID). Put that DID in `PDS_LEXICON_AUTHORITY_DID` in `docker/.env` and run `up -d` again; without it, OAuth sign-in fails with `invalid_scope`.
   Then `docker/scripts/setup-labeler.sh` (creates `moderation.test`, `mod.test` and `triage.test` with its app password, the label key and the labeler's DID document entries, writes `OZONE_SERVER_DID`, starts Ozone, prints the labeler DID). Put that DID in `activitytracker.labelerDid` in `local.properties` so the apps send reports to it.
3. Start the AppView: in Claude Code use the `appview` launch config (`preview_start {name: "appview"}`); elsewhere run `scripts/run-appview.sh` as a background command (both build the AppView and run it as a plain JVM with the environment `./gradlew :server-appview:run` sets, without keeping a Gradle daemon busy). **Start it before writing records you want indexed.** On first run it starts at Jetstream's live tip, so earlier records are never indexed. The task sets `APPVIEW_ALLOW_PRIVATE_ADDRESSES=true` (unless the environment sets it), without which the AppView refuses every `localhost` PDS and `did:web` (identity/outbound-requests); the log's first lines warn that it's on.
4. Web client: in Claude Code use the `web` launch config (`preview_start {name: "web"}`); elsewhere run `./gradlew :webApp:wasmJsBrowserDevelopmentRun --continuous` as a background command. Sign in from `127.0.0.1`/`localhost` with a `.test` handle.

## seed

`docker/scripts/create-account.sh <name>` creates `<name>.test` and writes a profile record. The password is `TEST_ACCOUNT_PASSWORD`, which you may read from the tracked `docker/.env.example` (`docker/.env` is a copy of it; leave that file unread); don't echo it into chat. Re-running for an existing name fails with a PDS "handle taken" error, which is harmless.

Segments: athletes create them in the app from their own activity's "…" menu (Create segment). To set one up without the app, `docker/scripts/seed-segment.sh <name> "<segment name>" <ride|run|hike|ski|paddle> <file.gpx> [startIndex endIndex]` writes a `feed.segment` to `<name>.test`'s repo from a GPX's track points (the whole track, or the points between the two indices), refusing a line under its sport group's minimum (500 m for ride, 200 m otherwise), and prints its URI. A new segment is `proposed` until `SEGMENT_ACTIVE_ATHLETES` distinct athletes (default 3; set it to 1 in `docker/.env` to skip seeding riders) have efforts on it, and search lists it only to its creator and riders until then. With the AppView running, `curl -s "localhost:8081/xrpc/app.activitytracker.feed.getSegment?uri=<uri>"` returns it. An athlete's activities are matched against it only while their segment matching is on (Settings), and only once the AppView has a signing key, since the matcher reads segment tracks from their `self` space. To seed efforts without the app, `docker/scripts/seed-effort.sh <name> <file.gpx> [--speed m/s] [--date YYYY-MM-DD] [--sport run] [--sub-sport eMountain] [--hide] [--exclude]` ensures `<name>.test`'s `self` space (managed by the AppView, repointed when the tunnel's DID changed) and announces it, turns matching on (`--hide` hides them from leaderboards), writes a public activity, and writes its segment track timed at the given speed (`--exclude` keeps it off leaderboards); the AppView matches it within seconds. A line over an existing segment's is indexed as its `duplicate` (use the original's URI, `duplicateOf` in `getSegment`). Leaderboards: `curl -s "localhost:8081/xrpc/app.activitytracker.feed.getSegmentLeaderboard?segment=<uri>"` lists the public board of an active segment; seeding three athletes' efforts makes a proposed one active. Candidate segments (segments/segment-candidates): set `SEGMENT_IMPORTER_DID` in `docker/.env` to a test account's DID (`curl -s "localhost:2583/xrpc/com.atproto.identity.resolveHandle?handle=<name>.test"`) so it may stage candidates with `importer.putSegmentCandidates` and list ridden ones with `importer.getRiddenSegmentCandidates` (service auth from that account; anyone else, or everyone when it's unset, gets `403 NotImporter`), and `SEGMENT_CANDIDATE_RIDERS` (default 3; 1 skips seeding riders) to how many distinct athletes' matched tracks make a candidate ridden. The Gradle `run` task reads both from `docker/.env`.

Admin site (admin/admin-site): `scripts/dev.sh` (or `docker/scripts/setup-admin.sh` alone) creates `siteadmin.test` and writes `APPVIEW_ADMINS=<its DID>=operator` to `docker/.env`, which the Gradle `run` task reads, restarting the AppView when it changes. Open `http://localhost:8081/admin` (it moves to `127.0.0.1`, where the loopback OAuth client's redirect lands) and sign in as `siteadmin.test` with `TEST_ACCOUNT_PASSWORD`; in device mode the public AppView host's `/admin` works too, through its hosted client metadata (`/admin/oauth/client-metadata.json`). Any other account is refused before reaching its PDS. With `APPVIEW_ADMINS` empty every `/admin` path is 404. Add a viewer by appending `,<did>=viewer` and restarting the AppView. To repair one account, open `/admin/accounts`, look it up by handle or DID, and use its repairs (re-verify handle, backfill Bluesky blocks, reindex repo, resync spaces); a reindex's run list refreshes until it ends, and every action lands in `/admin/audit`.

Importing OSM segments (segments/segment-import): `scripts/dev.sh` (or `docker/scripts/setup-importer.sh` alone) creates `importer.test`, the service account, with an app password, and writes `SEGMENT_IMPORTER_DID`, `SEGMENT_IMPORTER_IDENTIFIER`, `SEGMENT_IMPORTER_PASSWORD` and `SEGMENT_IMPORTER_PDS_URL` to `docker/.env`, restarting the AppView when the DID changes (leave `APPVIEW_URL`/`APPVIEW_DID` empty for the local AppView: the importer's run task derives its DID as the AppView's does, `did:web:appview-<device host>` in device mode). A region with a preset in `scripts/segment-regions/` (`us-utah`, `us-vermont`) imports by name: `scripts/segment-import.sh us-utah --all` downloads its Geofabrik extract and agency trails (`scripts/segment-fetch.sh`, needing `osmium` and `ogr2ogr`), runs every step, and publishes every staged candidate that duplicates nothing, ridden or not. Otherwise fetch a region from Geofabrik (`curl -LO https://download.geofabrik.de/north-america/us/vermont/vermont-latest.osm.pbf`), then `scripts/segment-import.sh us-vermont vermont-latest.osm.pbf`: `extract` writes `build/segment-import/us-vermont.ndjson` and counts candidates per sport group, `stage` prints `Staged N candidates for us-vermont (revision …)` plus any `Rejected <id>: <reason>`, and `publish` prints `Published N segments for us-vermont; D duplicates, P already published`. Locally nothing is ridden until segment tracks pass a candidate, so a first `publish` without `--all` usually publishes nothing: seed three athletes' rides along one candidate's line with `docker/scripts/seed-effort.sh <name> <file.gpx> --sport ride` (or set `SEGMENT_CANDIDATE_RIDERS=1`) and run `publish` again, or pass `--all`. Published segments are `importer.test`'s, keyed by candidate id (`curl -s "localhost:2583/xrpc/com.atproto.repo.listRecords?repo=<importer DID>&collection=app.activitytracker.feed.segment"`), and are `active` as soon as they're indexed (the AppView's status pass also promotes ones indexed `proposed` earlier). The importer never rewrites or deletes them; every step is safe to re-run. `publish` stops at the first failed call (a PDS rate limit, say) and re-running carries on. `NotImporter` means `SEGMENT_IMPORTER_DID` doesn't name the signed-in account.

## check (smoke test, stop at the first failing stage)

```bash
curl -s localhost:2583/xrpc/_health                                   # PDS:   {"version":...}
curl -s localhost:2470/xrpc/_health                                   # relay: {"status":"ok"}
curl -s localhost:2470/xrpc/com.atproto.sync.listHosts                # relay knows localhost:2583, status "active"
curl -s 'localhost:2470/xrpc/com.atproto.sync.listRepos?limit=5'      # relay sees the accounts
docker compose -f docker/compose.yaml logs --tail 30 jetstream        # no repeated connect/backfill errors
curl -s localhost:8081/xrpc/_health                                   # AppView: {"status":{"ok":true}}
curl -s 'localhost:8081/xrpc/app.activitytracker.actor.getProfile?actor=alice.test'   # indexed end to end
```

The last call returning a profile with the seeded `displayName` proves the whole pipeline.

Labeler:

```bash
curl -s localhost:3010/xrpc/_health                                   # Ozone: {"version":...}
curl -s localhost:2582/$(sed -n 's/^OZONE_SERVER_DID=//p' docker/.env) | jq '.service, .verificationMethod'   # #atproto_labeler, #atproto_label
curl -s 'localhost:3010/xrpc/com.atproto.label.queryLabels?uriPatterns=at://<did>/*'   # {"labels":[...]}; Ozone 0.1.111 refuses a bare *
```

Moderation end to end: `docker/scripts/moderation-smoke.sh` reports, blocks, opens a reported Followers activity as `mod.test`, and applies and negates `!hide` and `!takedown`, checking feeds, lookups (signed in and out) and photos at each step. It prints `PASS` or names the failing check.

## moderate

Ozone's web UI can't sign in to `.test` accounts locally (see the `docker.md` rule), so act through its API as the admin token. `source docker/.env` first; `OZONE=http://localhost:3010`, `ADMIN=(-u "admin:$OZONE_ADMIN_PASSWORD")`.

- **Queue:** `curl -s "${ADMIN[@]}" "$OZONE/xrpc/tools.ozone.moderation.queryStatuses?reviewState=tools.ozone.moderation.defs%23reviewOpen" | jq '.subjectStatuses[] | {subject, reviewState}'`.
- **Label** a record (`!hide`, `!takedown`, `nudity`, …; `negateLabelVals` removes): POST `tools.ozone.moderation.emitEvent` with `{"event":{"$type":"tools.ozone.moderation.defs#modEventLabel","createLabelVals":["!hide"],"negateLabelVals":[]},"subject":{"$type":"com.atproto.repo.strongRef","uri":"<at-uri>","cid":"<cid>"},"createdBy":"$OZONE_SERVER_DID"}`. For an account use `{"$type":"com.atproto.admin.defs#repoRef","did":"<did>"}`.
- **Takedown** (also emits `!takedown`): the same with `{"$type":"tools.ozone.moderation.defs#modEventTakedown"}`; `#modEventReverseTakedown` undoes it.
- **Add a moderator:** create the account with `create-account.sh`, then POST `tools.ozone.team.addMember` with `{"did":"<did>","role":"tools.ozone.team.defs#roleModerator"}` (or `#roleAdmin`, `#roleTriage`). `mod.test` is an admin already.

Spaces: `docker/scripts/spaces-smoke.sh alice` creates (or reuses) a space, writes, reads and deletes a record, and checks that an anonymous read is refused. It exits non-zero and names the failing call. `ProfileNotFound` with everything else healthy means the record was written before the AppView first connected. Seed a fresh account to confirm the live path works.

Club events: a club's events space is a `community.lexicon.calendar.collection` space, whose declaration `publish-lexicons.sh` also publishes from `lexicons.test` (vendored in `lexicons/community/lexicon/`). A club created before events moved to that type has only an old `app.activitytracker.space.clubEvents` space, which nothing reads any more: an owner or admin taps "Turn on events" on its Events tab, or reset (ask first). `curl -s "localhost:2583/xrpc/com.atproto.space.getSpace?space=at:space/<club DID>/community.lexicon.calendar.collection/self"` needs the club's session; the AppView log's sync lines name the space too.

## debug: symptom → cause

| Symptom | Likely cause → fix |
|---|---|
| `listHosts` empty | `relay-crawl` didn't run or failed → `docker compose ... logs relay-crawl`, then `up -d relay-crawl` |
| Relay or Jetstream log `ssrf`/"public IP"/https-only errors | The patch didn't apply (pin drifted) → see bump-pin |
| Jetstream healthy but AppView indexes nothing | AppView not running, wrong `JETSTREAM_URL`, or the collection isn't in `Nsid.indexedCollections` |
| A record type indexes in tests but not live | Missing from `Nsid.indexedCollections` (the Jetstream filter), or the `Indexer` dropped it as undecodable (debug log "Skipping …") |
| AppView fails at startup with a Flyway checksum or validation error | A committed migration was edited → revert it and add a new `V<n+1>`, or (with the user's OK) drop the `appview-db` volume |
| AppView returns 401 | Service-auth JWT issue: `aud` must be the AppView's DID (`did:web:appview-<device host>` in device mode, `did:web:localhost%3A8081` in localhost mode), and `lxm` must be present and match the NSID. A DID whose document couldn't be fetched is refused for 5 minutes. With no warning about private addresses in `.dev/appview.log`, the AppView was started without `APPVIEW_ALLOW_PRIVATE_ADDRESSES=true` and refuses `localhost` identities |
| Native sign-in fails | Tunnel URL changed → update `activitytracker.appviewPublicUrl`, restart the AppView, rebuild the app. On an Android device, run `adb reverse tcp:2582 tcp:2582` (and 2583, 8081) |
| Spaces `authorizeSpaceSync` fails with `UpstreamFailure` for a space that exists, and the AppView log has no `checkAccess` | The PDS can't reach the managing app: no tunnel (`--no-tunnel`), or the space names an old tunnel's `did:web` → run `scripts/dev.sh` and recreate the space. A 404 there means the AppView route is missing |
| The AppView's `authorizeSpaceSync` fails with `RegistrationNotConfirmed` | The PDS couldn't get `confirmRegistration` answered at the `notify` endpoint (`APPVIEW_PUBLIC_URL`): no tunnel, or the AppView answered `InvalidToken` (a token not in `space_sync.notify_token`) |
| OAuth fails with `invalid_scope: Unable to retrieve space declarations` | The PDS can't resolve the `space:` scope's space-type lexicon. Run `scripts/dev.sh`: it publishes the declarations from `lexicons.test` and sets `PDS_LEXICON_AUTHORITY_DID`. A lookup that failed earlier stays cached for 5 minutes, so wait it out or `docker compose ... restart pds` |
| A credentialed Spaces read fails with `InvalidSpaceMac` (400) | The read was sent without a usable `Accept-Signature` (needed on `getRecord`, `listRepoOps`, `getLatestCommit`, `getRepo`) → a code path bypassed `SpaceMember.getRecord`/`listRepoOps` |
| A Spaces read fails with `InvalidToken` | A client still sending the bare `Atproto-Space` scheme → rebuild; the scheme is `Atproto-Space-Credential` |
| `SpaceMacException` (client) or "MAC check failed" (AppView log) | The author's `#atproto_kem` key in its DID document doesn't match what its PDS MACs with, even after a re-resolve, or the account has no `#atproto_kem` (made on an older PDS image) → wipe and reseed after a PDS bump |
| Spaces call fails with `403 ScopeMissingError` | The session was signed in before the `space:` scope (or a space collection) was added → sign out and in again |
| PDS exits with `SQLITE_CANTOPEN` | The `/pds` volume isn't writable by `node` → the volume predates `pds.Dockerfile`'s `chown`; wipe it (ask first) |
| Reporting fails with `could not resolve proxy did service url` | The PDS's DID cache (`/pds/did_cache.sqlite`, an hour before it refreshes) holds `moderation.test`'s document from before its labeler entries → `docker/scripts/setup-labeler.sh` drops that entry |
| A report never reaches Ozone | The app was built without `activitytracker.labelerDid`, or with an old one → run `scripts/dev.sh` (it writes the property) and rebuild. `docker compose ... logs ozone` shows the request if it arrived |
| `ozone` logs `OZONE_SERVER_DID unset` | `setup-labeler.sh` hasn't run on this `docker/.env` → run `scripts/dev.sh` |
| Ozone answers a service-auth call with 500 `Could not parse pds from doc` | The caller's DID document isn't an account document (no handle or `#atproto_pds`), like the AppView's `did:web` |
| Physical iPhone can't sign in | Needs device mode (README): `activitytracker.deviceHost` in `~/.gradle/gradle.properties`, `scripts/dev.sh device-setup` once, then `scripts/dev.sh --reset`. `scripts/dev.sh` refusing to start ("accounts were created for …") means the mode changed: `--reset` wipes the local data. `https://<deviceHost>/xrpc/_health` should answer through the tunnel |

Destructive resets (`down -v`, deleting volumes) wipe every local account and record. Ask the user first.

## bump-pin

For `INDIGO_COMMIT` in `docker/relay.Dockerfile` or `JETSTREAM_COMMIT` in `docker/jetstream.Dockerfile`:
1. Fetch the patched file at the new commit (`cmd/relay/relay/host_checker.go` / `internal/ingest/backfill/run.go`) and confirm the `sed` target text still exists verbatim.
2. If it moved, update both the `sed` expression and the `grep -q` assertion after it. The `grep` is what makes a stale patch fail the build instead of silently doing nothing.
3. Rebuild: `docker compose -f docker/compose.yaml build --no-cache relay` (or `jetstream`), then `up -d` and run **check**.
