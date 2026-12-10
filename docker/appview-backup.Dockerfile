# syntax=docker/dockerfile:1
# The production AppView database's daily off-provider dump (dev/production-deploy; docs/runbooks/appview-production.md): pg_dump,
# encrypted with age to the operators' public key before it leaves Fly's network, streamed by rclone to S3-compatible storage at
# another provider. CI publishes it beside the AppView image (`.github/workflows/appview-backup-image.yml`); scripts/fly-setup.sh schedules
# it as a daily Fly Machine. Postgres 17 on Alpine, pinned by digest: its pg_dump must be at least the cluster's major version.
# docker/compose.yaml pins the local Postgres to this digest too (x-postgres-image): bump both together.
FROM postgres:17-alpine@sha256:cc4e2396139bef278ab10859a6c70354cdf388d845381a01ca0aadce12f104c0
RUN apk add --no-cache age rclone curl
COPY --chmod=0755 docker/scripts/appview-backup.sh /usr/local/bin/appview-backup
# postgres is the image's own unprivileged user; the job needs no files of its own.
USER postgres
ENTRYPOINT ["/usr/local/bin/appview-backup"]
