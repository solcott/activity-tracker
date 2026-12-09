# Tasks

## 1. Fly configuration

- [x] 1.1 Add `deploy/fly/appview.toml` per design decisions 1 and 2: no `app`, `primary_region = "iad"`, `[env]` with the deployment-independent values, `[http_service]` on 8081 with `force_https`, `auto_stop_machines = "off"`, `min_machines_running = 1`, an `[[http_service.checks]]` GET `/xrpc/_ready` (grace 90 s), `[deploy] strategy = "bluegreen"`, `[[vm]]` shared-cpu-1x 1 GB, `swap_size_mb = 512`, `[metrics]` port 9464 path `/metrics`. Verify: `flyctl config validate --config deploy/fly/appview.toml` passes (or the TOML parses with Taplo in `lintNonKotlin` where flyctl isn't installed) and `scripts/check-public-safety.sh` passes.
- [x] 1.2 Confirm the AppView answers Fly's checks and metrics as configured: run the image locally with `METRICS_HOST=::` and `RATE_LIMIT_FORWARDED_HOPS=1` against the local stack's database and check `/xrpc/_ready` returns 200 on 8081 and `/metrics` answers on 9464. Verify: the two curl results, recorded in the runbook's checks.

## 2. Deploy workflow

- [x] 2.1 Add `.github/workflows/appview-deploy.yml` per design decision 6: `workflow_run` of "AppView image" (completed, success, push to main of this repository) and `workflow_dispatch` with a `sha` input; skip unless `vars.FLY_APP` is set; `setup-flyctl` pinned to a commit; `flyctl deploy --image ghcr.io/${{ github.repository }}/appview:<sha> --config deploy/fly/appview.toml --app ${{ vars.FLY_APP }}`; concurrency `appview-deploy` without cancelling. Verify: `actionlint` passes (`lintNonKotlin`), and the workflow's `if` skips cleanly with `FLY_APP` unset (checked on the first main push after landing).

## 3. Setup script

- [x] 3.1 Add `scripts/fly-setup.sh` per design decision 7: `--app`, `--host`, optional `--org` and repeated `--admin <did>=<role>`, `--importer <did>`; checks `flyctl auth whoami`; confirms before each paid resource; creates the app and the MPG cluster (`iad`, `dev-256`, Postgres 17) only when missing; enables `pg_trgm`; sets the JDBC `DATABASE_URL` for the direct host with user and password, `APPVIEW_PUBLIC_URL=https://<host>`, `APPVIEW_DID=did:web:<host>`, admins and importer, and a newly generated `APPVIEW_SIGNING_KEY` only when the app has none, piped into `flyctl secrets import --stage` so it's never printed or written to disk; deploys the latest published SHA; adds the certificate and prints the DNS records; prints the commands for the deploy token and repository settings. Verify: `shellcheck` and `shfmt` pass (`lintNonKotlin`), `--help` prints usage, and a dry run (`--dry-run`, printing the `flyctl` commands with secrets masked) shows the expected sequence.

## 4. Off-provider backup

- [x] 4.1 Add `docker/appview-backup.Dockerfile` (pinned by digest: Postgres 17 client, `age`, `rclone`, non-root) and `docker/scripts/appview-backup.sh` per design decision 8 (`pg_dump -Fc` | `age -r` | `rclone rcat` to `daily/`, also `monthly/` on the 1st, then the ping; `set -o pipefail` so a failed dump never pings). Verify: Hadolint, ShellCheck and shfmt pass, and the script run against the local stack's database (`DATABASE_*` from the local stack, an `rclone` local-disk remote, a throwaway age key) writes a file that `age -d` and `pg_restore --list` read.
- [x] 4.2 Add the backup machine's creation to `fly-setup.sh` (`--backup-bucket`, `--age-recipient`; the storage keys and ping URL read from the environment into machine secrets, never arguments), `fly machine run --schedule daily` in the app's network. Verify: the dry run prints the machine command with secrets masked.

## 5. Runbooks and docs

- [x] 5.1 Write `docs/runbooks/appview-production.md` per design decision 9, including the launch gate (Postgres Basic, hostname chosen, GHCR package public, dumps verified by a restore drill), expand-then-contract migrations, and how to check MPG's backup retention and point-in-time restore in the dashboard. Verify: every command in it appears in the files above, and `scripts/check-public-safety.sh` passes.
- [x] 5.2 Fill in `docs/runbooks/appview-backup-restore.md` section 8 and the **(host)** marks for Fly (Jetstream US-East v2 with its 36-hour lookback, MPG for PITR, the scheduled dump machine, secrets in Fly, scale-to-zero with `fly scale count 0`), leaving the operators' names and the dashboard-checked retention as blanks the operator fills in. Verify: no **(host)** mark is left without an answer or an explicit blank.
- [x] 5.3 Add the deploy commands to `CLAUDE.md`'s command list and a short deploy note to `.agents/rules/docker.md` (the backup image is built and pinned like the others). Verify: `scripts/check-agent-sync.sh` passes.

## Workflow follow-up

- Follow-ups to record when archiving: API/worker split with a second `api` machine; the Ozone labeler; the clubs group host; web app hosting (Cloudflare Pages); terrain tiles and trail datasets volumes; clients' production AppView URL and app links (`ANDROID_APP_PACKAGE`, `APPLE_APP_IDS`); running our own Jetstream if Bluesky's proves unreliable.
- The operator runs `scripts/fly-setup.sh` once the hostname is chosen; that is outside this change's tracked tasks because it creates paid resources.
