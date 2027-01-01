# AppView in production (Fly.io)

How the AppView runs on Fly.io (dev/production-deploy), what has to be true before the first deploy, and what has to be true before real athletes use it. The database's backups and restores have their own runbook, [appview-backup-restore.md](appview-backup-restore.md).

Placeholders: `<app>` is the Fly app (the `FLY_APP` repository variable), `<host>` the AppView's public hostname, `<cluster>` the Managed Postgres cluster ID. None of them is committed anywhere.

## 1. What runs where

| Piece | Where | Config |
|---|---|---|
| AppView, API and worker in one process | Fly app `<app>`, two shared-cpu-1x machines, 1 GB, 512 MB swap, region `iad`: both serve the API, one runs the workers and the other waits for the worker lock | [`deploy/fly/appview.toml`](../../deploy/fly/appview.toml), secrets |
| Database | Fly Managed Postgres `<cluster>`, Postgres 17, `iad`, Developer plan to start | reached by its `direct.` host |
| Jetstream | Bluesky's public v2, US-East: `wss://jetstream.us-east.bsky.network`, no auth, 36-hour cursor lookback | `JETSTREAM_URL` in the config |
| PLC | `https://plc.directory` | `PLC_URL` in the config |
| Daily encrypted dump | Fly app `<app>-backup`, a scheduled machine (`docker/appview-backup.Dockerfile`) | its secrets |
| Images | `ghcr.io/<owner>/<repo>/appview` and `…/appview-backup`, tagged by commit SHA | `.github/workflows/appview-image.yml`, `appview-backup-image.yml` |
| Deploys | `.github/workflows/appview-deploy.yml`, after each published image on main | `FLY_APP` variable, `FLY_API_TOKEN` secret in the `production` environment |

Secrets on `<app>` (set by `scripts/fly-setup.sh`, listed by `flyctl secrets list --app <app>`): `APPVIEW_PUBLIC_URL`, `APPVIEW_DID`, `APPVIEW_SIGNING_KEY`, `DATABASE_URL` (JDBC, direct host, `sslmode=require`), `DATABASE_USER`, `DATABASE_PASSWORD`, and when given `APPVIEW_ADMINS` and `SEGMENT_IMPORTER_DID`. Anything else the AppView reads (labelers, app links, terrain tiles, trail datasets) is unset, which leaves those features off as they are locally without it.

Cost at this size: about $14 a month for the two machines, $4 for Postgres on the Developer plan ($38 on Basic, plus $0.28 a GB), cents for the backup machine, plus the backup bucket.

## 2. Before the first deploy to Fly

Each item is needed for `scripts/fly-setup.sh` to finish, or for the result to be reachable.

- [ ] **Choose the hostname.** It becomes the AppView's identity (`did:web:<host>`), which every athlete space's policy names and every client build points at, so it can't change later without re-pointing every space. Use a domain the project will keep.
- [ ] **A Fly account and organization**, with a payment method, and `flyctl` installed and logged in (`brew install flyctl`, `flyctl auth login`). The setup also needs the `docker` command, to check an image is published before deploying it, and `gh` unless given `--sha`.
- [ ] **The images are published and public.** `ghcr.io/<owner>/<repo>/appview` is public already. `…/appview-backup` is first published by the image workflow after this change lands on main: check its package settings on GitHub and make it public too, or Fly can't pull it without credentials.
- [ ] **DNS for `<host>`** you can edit, to add the records the setup prints.
- [ ] **For the dump** (can be added later by re-running setup with `--backup-bucket`):
  - an S3-compatible bucket at another provider (Backblaze B2 or Cloudflare R2) with object lock on, a lock and lifecycle of 14 days on `daily/` and 92 days on `monthly/`, and a write key that can't delete or shorten locks;
  - an `age` key pair made by an operator (`age-keygen -o appview-backup.txt`), the identity kept offline by the two key custodians (backup runbook, section 2), only the `age1…` recipient given to setup;
  - a dead-man's-switch check (for example healthchecks.io, period 1 day, grace a few hours) alerting the operators, its ping URL given to setup.
- [ ] **Run the setup** (first `--dry-run` to see each command, secrets masked):

  ```bash
  scripts/fly-setup.sh --app <app> --host <host> --admin <your did>=operator --dry-run
  ```

  Without `--cluster` it creates the Postgres cluster and stops; re-run it with `--cluster <cluster>` and `FLY_PG_DIRECT_URL` unset to be asked for the direct connection string (dashboard: Managed Postgres, Connect, the `direct.` host). It enables `pg_trgm`, stages the secrets (generating the signing key straight into Fly, never printed), deploys the last published image, and adds the certificate.
- [ ] **Create the DNS records** it prints, then check `https://<host>/.well-known/did.json` names `did:web:<host>` and `https://<host>/xrpc/_ready` answers 200.
- [ ] **Turn on deploys from CI**:

  ```bash
  flyctl tokens create deploy --app <app> --expiry 8760h | gh secret set FLY_API_TOKEN --env production
  ```

  ```bash
  gh variable set FLY_APP --body <app>
  ```

  Optionally add a required reviewer to the `production` environment in the repository settings, so each deploy waits for approval. Renew the token before it expires in a year.
- [ ] **Record what Fly doesn't document**: the cluster's backup retention and point-in-time restore window (dashboard), and its connection limit. The AppView opens up to 11 connections (Hikari's 10 plus the worker lock), 22 during a blue-green deploy.

## 3. Before releasing to production

The AppView can run on Fly before all of this is done (for testing with a few accounts). Real athletes should not use it until every item is checked. The ones marked **blocker** stop the app from working for anyone outside the local stack.

**Protocol and identity**
- [ ] **blocker:** **Athletes' PDSes support Spaces.** Non-public activities, details, streams, likes, comments, blocks and club spaces all live in atproto Spaces with the AppView as managing app (`checkAccess`). That's in PDS 0.6.0, still beta: the PDSes athletes sign in with (bsky.social and others) must run a release with it. Until then only Public activities work.
- [ ] **blocker:** **Our lexicons resolve.** A PDS grants an OAuth `space:` scope only when it resolves the space type's lexicon (`app.activitytracker.space.athlete` and the others in `lexicons/`). Locally a fake authority serves them (dev/local-stack). In production the `app.activitytracker` NSIDs need a DNS `_lexicon` TXT record under the domain they reverse to, pointing at an account that publishes them as `com.atproto.lexicon.schema` records. That needs control of that domain (or new NSIDs under a domain the project owns, which is a lexicon change everywhere).
- [ ] **Clubs need a group host.** Clubs run on an Atmosphere Groups host; locally that's the reference host in Docker. Production needs a host athletes can use (one we run, a follow-up, or a public one), its `CLUB_HANDLE_DOMAINS` and `HANDLE_RESOLVERS` set, or clubs stay off.

**Database and backups**
- [ ] **Postgres on Basic or bigger** (`flyctl mpg` dashboard, or a new cluster and a restore): the Developer plan has no high availability, 256 MB of memory and a 5 GB cap.
- [ ] **The daily dump runs** and the dead-man's-switch check has seen a week of pings.
- [ ] **A restore drill passed** against a production dump and a point-in-time restore (backup runbook, section 7), timed against the RTO.
- [ ] **Key custody**: the two operators holding the `age` identity are named in the backup runbook, section 8.

**Clients**
- [ ] **Release builds point at `https://<host>`**: pass `-Pactivitytracker.productionHost=<host>` (`NativeOAuthConventionPlugin`). Every client then calls that AppView, its OAuth client ID is the AppView's hosted client metadata, PLC is `plc.directory` and handles resolve through Bluesky's public API, whatever this machine's `local.properties` develops with. Pass `-Pactivitytracker.labelerDid` and `-Pactivitytracker.groupHostUrl` too: without them reports are off and clubs point at a local group host.
- [ ] **Web sign-in** (only once a web app is deployed): set `APPVIEW_WEB_ORIGINS` to the web host's https origin (comma-separated for several), then check `/oauth/web-client-metadata.json` lists `<origin>/` as a redirect URI. Unset, that document answers 404 and the web app signs in only from `127.0.0.1` (auth/web-client).
- [ ] **Link previews** (feed/link-previews): the AppView answers shared links' paths for crawlers on its own, but sends browsers on to the web app only once `APPVIEW_WEB_ORIGINS` is set (the first origin listed); unset, a browser opening a shared link sees a short page naming what it is. After setting it, open a Public activity's link and check it lands on the web app, and fetch it with a crawler user agent to read its `og:` tags and image.
- [ ] **App links verify**: set `ANDROID_APP_PACKAGE` and `ANDROID_CERT_SHA256` (the release signing certificate) and `APPLE_APP_IDS` as secrets on `<app>`, then check `/.well-known/assetlinks.json` and `/.well-known/apple-app-site-association`.
- [ ] **The web app is hosted** (dev/web-hosting). Build the site for the host and pack it into the image that serves it:

  ```bash
  ./gradlew :webApp:wasmJsBrowserDistribution -Pactivitytracker.productionHost=<host>
  ```

  ```bash
  docker build -f docker/web.Dockerfile --build-context site=webApp/build/dist/wasmJs/productionExecutable -t activity-tracker-web .
  ```

  The image listens in plain HTTP on `PORT` (8080) behind the host's HTTPS, keeps nothing and needs no secrets, so it runs on Fly or any container host. Nothing publishes or deploys it yet. A static host works only if it can send the same headers (`deploy/web/Caddyfile`) and takes files over 25 MiB: the app's largest was 26.4 MiB on 2027-01-01, which rules out Cloudflare Pages.

**Moderation and safety**
- [ ] **blocker:** **Moderation is staffed** (moderation/report-handling, [moderation.md](moderation.md)). App stores require a working way to report and remove abusive content, and the report sheet tells athletes their report went to the app's moderators. All of:
  - the app's Ozone labeler is set on the AppView (`LABELER_DID`, `LABELER_URL`) and in release builds (`activitytracker.labelerDid`), so reports reach it;
  - Bluesky's moderation labeler is trusted for account labels (`BSKY_LABELER_DID`, `BSKY_LABELER_URL`; values in moderation.md, section 8);
  - the triage account is on the labeler's team with the triage role only, and set as `APPVIEW_TRIAGE_DID` and `APPVIEW_TRIAGE_PASSWORD`;
  - moderation.md names an owner and a backup, both with the moderator role;
  - each of them has done moderation.md's end-to-end check (section 9) on production: a test report seen in Ozone, taken down, gone from the app, and reversed.
- [ ] **Admins are set** (`APPVIEW_ADMINS`), at least one operator, and the admin site signs in at `https://<host>/admin`.
- [ ] **A privacy policy and terms** say what the AppView stores (the list in the backup runbook, section 1) and how deleting an account removes it.

**Content**
- [ ] **Segments and trails are imported** for the launch regions: create the importer account, set `SEGMENT_IMPORTER_DID`, and run `scripts/segment-import.sh` against the production AppView. Optionally a terrain tiles volume (`TERRAIN_TILES_DIR`) for segment elevation and the trail datasets (`TRAIL_DATASETS_DIR`) for official trail status. With terrain tiles, `SEGMENT_JOB_PARALLELISM` (default 1) lets terrain sampling run beside matching: 1 runs every segment job one at a time, and each step above it adds a terrain runner (dev/segment-job-claims). Raise it when the Queues page shows `elevation` or `path-elevation` jobs waiting behind a backlog. `LAP_TRACK_RANKED_METERS` (default 800) is how long round a running or cycling track must be for its best laps to be ranked (segments/lap-tracks); it is read when boards are, so changing it and restarting needs no rematch.
- [ ] **River gauges have a key** (segments/whitewater-sections): the `river-gauges` worker polls USGS's Water Data API for the gauges whitewater sections link, always on and idle until a `river` path names one. Set `USGS_API_KEY` (a free api.data.gov key, sent as `X-Api-Key`) as a secret for the higher rate limit; unset, it polls unkeyed. `USGS_WATER_URL` (default `https://api.waterdata.usgs.gov/ogcapi/v1`) is only for pointing it at a stub or a new API version. Ship the AppView that knows the `river` path kind and the whitewater amenity kinds before the importer sends any.

**Operations**
- [ ] **Alerts**: an uptime check on `https://<host>/xrpc/_ready` from outside Fly, the dump's dead-man's switch, and a look at Fly's metrics (Grafana) for Jetstream lag (`appview_jetstream_lag`), worker failures and memory.
- [ ] **A load test at expected size** on the production plan (`docs/perf/appview-read-path.md`'s harness against a copy, and `docs/perf/space-sync.md` for `SPACE_SYNC_PARALLELISM`), and the machine size confirmed: it uses about 420 MB idle.
- [ ] **Final RTO and RPO** recorded in the backup runbook, with a quarterly restore drill owner.

## 4. Deploys and rollbacks

Every commit on main whose CI passes publishes its images, and `appview-deploy.yml` deploys `appview:<sha>`. Deploys are blue-green: Fly boots two new machines, waits for `/xrpc/_ready` on both, moves traffic, then stops the old ones. The new machines' workers wait on the worker lock until the old holder stops, so two never index together. A machine that never becomes ready fails the deploy and leaves the old ones serving.

**Two machines** (dev/appview-roles). Both serve the API, so an athlete's private reads (their PDS asks `checkAccess`) survive one machine or its host failing. Both have the worker role: whichever holds the worker lock (a Postgres advisory lock on its own connection) runs every worker, and the other waits, taking over within about 5 seconds of the lock's connection ending (a stopped machine, a lost connection). The admin site is served only by the holder: a standby answers `/admin` with Fly's `fly-replay` header naming the holder's machine (its lock connection's `application_name` is `appview-worker:<FLY_MACHINE_ID>`), and with `503` for the few seconds no machine holds it. Each machine keeps a pool of 10 database connections plus the lock's, so the pair uses about 22 of the plan's connections.

- **Roll back**: Actions, "AppView deploy", Run workflow, with the SHA of an earlier published image. Or by hand:

  ```bash
  flyctl deploy --config deploy/fly/appview.toml --app <app> --image ghcr.io/<owner>/<repo>/appview:<sha>
  ```

- **Migrations are expand-then-contract.** Flyway migrates when the new machine starts, while the old version still serves for a minute against the new schema. A migration that drops or renames something the previous release reads ships one release after the code that stopped reading it. Rolling back past a migration leaves the newer schema in place (Flyway never downgrades), so roll back only to a release that works with it; after a destructive migration, roll forward or restore (backup runbook, section 5).
- **Watch**: `flyctl logs --app <app>` (JSON lines), `flyctl status --app <app>`, and the admin site's Health page.

## 5. Changing things

- **Secrets**: `flyctl secrets set NAME=value --app <app>` restarts the machines with it (blue-green). Rotating the signing key: backup runbook, section 3.
- **Bigger machine**: `flyctl scale memory 2048 --app <app>`, or edit `[[vm]]` in the config so deploys keep it.
- **Which machine is indexing**: the one the admin site answers from (its Health page shows the workers running there); a standby logs "Another AppView worker holds the worker lock". To move the workers, restart the holder (`flyctl machine restart <id> --app <app>`): the standby takes the lock.
- **One machine again** (cost): `flyctl scale count 1 --app <app> --yes`. Nothing else changes, but the API then fails with its machine.
- **Bigger database**: change the plan in the dashboard (check how Fly applies it: in place or by a new cluster and restore), then update the secrets if the host changed.
- **More API machines**: `flyctl scale count 3 --app <app> --region iad`. Each extra one is another standby with the API; only one ever indexes.
- **Stop it** (restore procedure, freeze): `flyctl scale count 0 --app <app> --yes`; start again with `flyctl scale count 2 --app <app> --region iad`.
- **Another Jetstream**: a v2 cursor belongs to its instance. Switching to `jetstream.us-west.bsky.network` starts from the live tail; reindex the accounts active in the gap (admin site, Accounts).
- **The backup machine's image** after a change to it: `flyctl machine update <id> --app <app>-backup --image ghcr.io/<owner>/<repo>/appview-backup:<sha>`.

## 6. Checks this setup was built against

Run before relying on a changed config (2026-12-08, the published image under emulation against a throwaway Postgres 17, with the config's environment):

- `/xrpc/_ready` answered 200 about 5 seconds after start, and `/.well-known/did.json` 200.
- `/metrics` answered on port 9464 bound to `::`, which Fly reaches over the private network only.
- The Jetstream consumer connected to Bluesky's US-East v2 and stored a current cursor.
- The process used about 420 MB resident.
- The backup image's dump of a test database, encrypted to a throwaway `age` key and written through an `rclone` local remote, decrypted and listed with `pg_restore --list`.
