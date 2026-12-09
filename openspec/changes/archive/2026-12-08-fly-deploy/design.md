# Design

## Context

- The AppView is configured entirely by environment (`AppViewConfig`), already publishes as a GHCR image tagged by SHA and `latest` (`appview-image.yml`, after CI on main), and its image has a healthcheck, JSON logs and `-XX:MaxRAMPercentage=75`.
- Locally it uses about 430 MB resident with 117 MB of heap in use, idle; 1 GB leaves room.
- `DATABASE_URL` is a JDBC URL with `DATABASE_USER` and `DATABASE_PASSWORD` apart. The worker holds a PostgreSQL session advisory lock on a connection of its own (`WorkerLock`, dev/appview-roles), acquired asynchronously, so the HTTP server answers while a second worker waits.
- Flyway migrates on start, so a new version's migrations run while the old version still serves.
- The repository is public: `check-public-safety.sh` and dev/public-repository keep machine details out, and the production hostname isn't chosen yet.
- Fly facts relied on (docs read 2026-12-08): `[processes]`, `[[vm]]`, `swap_size_mb`, `[[http_service.checks]]`, `[deploy] strategy = "bluegreen"` (needs a health check, no volumes); Managed Postgres plans Developer ($4, 256 MB, 5 GB, no pooler) to Performance, `pg_trgm` enabled per database with `fly mpg databases extensions enable`, a `direct.<cluster>.flympg.net` host recommended for advisory locks, Postgres 16–18. MPG backup retention and point-in-time restore are not documented in detail.
- Bluesky's Jetstream v2 public instances: `wss://jetstream.us-east.bsky.network/xrpc/network.bsky.jetstream.subscribeEvents`, no auth, a 36-hour cursor lookback, at most 100 collections (we send 21), `#account` and `#identity` events included.

## Goals / Non-Goals

**Goals:**
- Production reproducible from the repository plus a handful of operator-held values.
- Zero-downtime deploys for `checkAccess` from day one, without a second always-on machine.
- The runbook's **(host)** items answered for Fly.

**Non-Goals:**
- Splitting the API from the worker or replicating it (the config leaves room: add a process group).
- Running Jetstream, the relay, Ozone, the group host or the web app ourselves.
- Terrain tiles and trail datasets volumes (`TERRAIN_TILES_DIR`, `TRAIL_DATASETS_DIR`): their workers stay disabled, as they are when unset today.
- Choosing the hostname, or pointing clients at production.

## Decisions

1. **Config at `deploy/fly/appview.toml`, app name passed in.** `flyctl` takes `--config` and `--app`, so the file holds no app name or hostname. It sets everything that is the same for any deployment as `[env]`: `APPVIEW_PORT=8081`, `JETSTREAM_URL` (US-East v2), `PLC_URL=https://plc.directory`, `RATE_LIMIT_PER_MINUTE=1200`, `RATE_LIMIT_FORWARDED_HOPS=1`, `METRICS_PORT=9464` with `METRICS_HOST=::`. Everything deployment-specific is a Fly secret: `APPVIEW_PUBLIC_URL`, `APPVIEW_DID`, `APPVIEW_SIGNING_KEY`, `DATABASE_URL`/`USER`/`PASSWORD`, `APPVIEW_ADMINS`, `SEGMENT_IMPORTER_DID`. Alternative: generate the file per deploy from a template; rejected because the shape would then live in a script, not a file Fly's docs describe.
2. **One machine, both roles, blue-green.** `iad`, shared-cpu-1x, 1 GB, `swap_size_mb = 512`, `min_machines_running = 1`, `auto_stop_machines = "off"` (a stopped AppView fails every athlete's private reads). Blue-green boots the new machine, waits for `/xrpc/_ready`, moves traffic and only then stops the old one. Its worker waits on `WorkerLock` until the old connection closes, so two workers never index together. Alternative: rolling, which on one machine stops the old one first and leaves `checkAccess` and `did.json` down for the JVM's start; rejected. Two always-on API machines; rejected for now on cost.
3. **Migrations must be expand-then-contract.** Blue-green runs the old version against the new schema for a minute or so. The AppView rules already forbid editing committed migrations; the runbook adds that a migration dropping or renaming something the previous release reads ships one release after the code stops reading it.
4. **Direct Postgres connection.** The Developer plan has no pooler, and on bigger plans the pooled URL in transaction mode breaks the session advisory lock and named prepared statements; the direct host works on every plan. `fly mpg attach` sets a `postgres://` `DATABASE_URL`, which the AppView doesn't read, so setup sets the three JDBC secrets itself instead of attaching.
5. **Bluesky's Jetstream.** No relay or Jetstream to run or pay for. The 36-hour lookback is far above RTO 1 h + RPO 5 min; a gap past it falls back to per-account reindexes, as the runbook already says. A v2 cursor is tied to its instance, so switching to US-West means a fresh cursor (the consumer already starts at the live tail without one) and reindexes for the gap.
6. **Deploy workflow on `workflow_run` of "AppView image".** It deploys `ghcr.io/<repo>/appview:<head_sha>` with `flyctl deploy --image … --config deploy/fly/appview.toml --app $FLY_APP`, runs only when `vars.FLY_APP` is set and the run succeeded on a push to main of this repository (the image workflow's own guard), and on `workflow_dispatch` takes a `sha` input for rollbacks. `FLY_API_TOKEN` is a deploy token scoped to the app. `flyctl` is installed by `superfly/flyctl-actions/setup-flyctl` pinned to a commit. The GHCR package is made public, so Fly pulls it without registry credentials. Concurrency `appview-deploy`, not cancelled, so deploys land in order. The CI workflow still needs no hand-added secret (dev/continuous-integration): only this deploy workflow reads `FLY_API_TOKEN`, and on a fork, where `FLY_APP` is unset, it skips.
7. **Setup script, not Terraform.** `scripts/fly-setup.sh --app <name> --host <hostname> [--org <org>] [--admin <did>]...` runs the one-time `flyctl` steps idempotently: create the app, create the MPG cluster (`--region iad --plan dev-256 --pg-major-version 17`), enable `pg_trgm`, set the secrets (generating the P-256 key with the same pipeline as `scripts/dev.sh`'s `ensure_signing_key`, piped straight into `fly secrets import`, never printed or written), deploy the current published SHA, add the certificate, and print the DNS records to create and the deploy token to store as `FLY_API_TOKEN`. It refuses to run without `flyctl` logged in and confirms before creating anything that costs money. Alternative: Terraform's Fly provider; rejected as a second toolchain for five commands.
8. **Off-provider dump as a scheduled Fly machine.** `docker/appview-backup.Dockerfile` (Postgres 17 client, `age`, `rclone`) runs `docker/scripts/appview-backup.sh`: `pg_dump -Fc` over the direct connection, piped through `age -r $AGE_RECIPIENT` and `rclone rcat` to `daily/appview-<date>.dump.age`, and on the 1st of the month also to `monthly/`; then it pings `BACKUP_PING_URL`, a dead-man's-switch check (for example healthchecks.io) that alerts when a day passes without a ping. It runs with `fly machine run --schedule daily`, in the same private network, so only ciphertext leaves Fly. The bucket is at another provider with S3 object lock (Backblaze B2 or Cloudflare R2), lock and lifecycle 14 days on `daily/` and 92 days on `monthly/`. Its write key can't delete or shorten locks. Alternative: a GitHub Actions cron through `fly mpg proxy`; rejected because the plaintext stream would leave Fly to reach the runner.
9. **Production runbook.** `docs/runbooks/appview-production.md` covers setup, deploys and rollbacks, scaling up (Postgres plan, machine size, an `api` process group), rotating the signing key and the deploy token, and reading logs and metrics; the backup runbook's section 8 is answered and points to it.

## Risks / Trade-offs

- [The Developer plan has 256 MB of RAM, 5 GB of storage, no HA, and a connection limit we haven't confirmed] → fine for testing with a few accounts. The runbook makes "upgrade to Basic" a launch gate, and setup prints the plan's connection limit so it can be checked against Hikari's 10 plus the lock, doubled during a blue-green deploy.
- [MPG's backup retention and point-in-time restore aren't documented] → setup's last step has the operator check them in the dashboard and record them in the runbook; the off-provider daily dump covers the gap either way.
- [A migration that breaks the previous release] → decision 3. A failed readiness check still leaves the old version serving, but a migration has already run by then; the runbook's rollback section says to roll forward, or restore, when a migration was destructive.
- [Bluesky's public Jetstream is someone else's service with no SLA] → the consumer already reconnects with backoff and rewinds; running our own stays a documented follow-up.
- [One machine and one host region] → a Fly host failure takes the AppView down until Fly reschedules it. Accepted at this size; the runbook's scaling section adds a second `api` machine.
- [`superfly/flyctl-actions` is a third-party action with a deploy token in reach] → pinned to a commit, and the token is scoped to the one app.

## Migration Plan

Nothing runs in production today, so there is nothing to migrate. Order: land the files; make the GHCR package public; the operator runs `fly-setup.sh` once the hostname is chosen; set `FLY_APP` and `FLY_API_TOKEN` in the repository; from then on every main commit that passes CI deploys. Rollback is a `workflow_dispatch` with an earlier SHA. Removing production is `fly apps destroy` plus the cluster, after a final dump.

## Open Questions

- Which S3 provider holds the dumps (B2 or R2): only the setup values differ.
- The hostname: setup takes it as an argument when chosen.
