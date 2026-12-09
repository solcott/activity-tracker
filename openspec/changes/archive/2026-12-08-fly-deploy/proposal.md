# Proposal

## Why

The AppView has never run anywhere but a laptop. CI already publishes a tested image for every main commit (`appview-image.yml`), and the backup runbook waits on a host to fill in its **(host)** steps. Fly.io was chosen (smallest bill that still gives managed Postgres and room to split the API from the worker later), so production can now be described and repeatable before real athletes arrive.

## What Changes

- A Fly configuration for the AppView: one machine in `iad`, shared-cpu-1x with 1 GB and swap, both roles in one process, the GHCR image deployed by commit SHA, a readiness check on `/xrpc/_ready`, blue-green deploys so `checkAccess` keeps answering through a deploy, Prometheus metrics on the private network only.
- Fly Managed Postgres on the Developer plan to start (upgraded to Basic before real athletes), reached by its direct connection, which the worker's session advisory lock needs.
- Bluesky's public Jetstream v2 (US-East) instead of running our own; its 36-hour lookback bounds the restore targets.
- A deploy workflow that runs after the image workflow succeeds on main, and on demand for a given SHA, doing nothing until the repository is configured for Fly.
- A one-time setup script, run by the operator because it creates paid resources, that takes the app name and public hostname as arguments: app, Postgres, secrets (signing key generated on the spot, database credentials, identity), certificate, and the image's first deploy. Neither the hostname nor any secret is committed.
- A daily encrypted logical dump job (a scheduled Fly machine) shipping to S3-compatible storage at another provider with object lock, and the runbook's host-specific sections filled in for Fly.
- Follow-ups recorded, not built: the Ozone labeler, the clubs group host, web app hosting, terrain tiles and trail datasets volumes, splitting the API and worker, and the clients' production AppView URL.

## Capabilities

### New Capabilities
- `dev/production-deploy`: how the AppView reaches production: which builds deploy and when, staying up through a deploy, what is configured outside the repository, what is exposed publicly, and the off-provider backup it keeps.

### Modified Capabilities

## Impact

- New: `deploy/fly/appview.toml`, `.github/workflows/appview-deploy.yml`, `scripts/fly-setup.sh`, `docker/appview-backup.Dockerfile` and its script, `docs/runbooks/appview-production.md`.
- Changed: `docs/runbooks/appview-backup-restore.md` (host sections), `.agents/rules/docker.md` or the README's deploy pointer, `CLAUDE.md` commands list.
- No AppView code changes: everything it needs is already configurable by environment.
- External: a Fly organization and deploy token, a GHCR package made public, an S3-compatible bucket with object lock at another provider, and a DNS record for the hostname once chosen. Monthly cost at this size: about $11 (machine ~$7, Postgres Developer $4) plus a few dollars of backup storage.
