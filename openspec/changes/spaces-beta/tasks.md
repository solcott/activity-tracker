# Tasks

## 1. Local stack

- [x] 1.1 Pin `ghcr.io/bluesky-social/pds:0.4.600` by digest in `docker/pds.Dockerfile` with a new header. Keep the CSRF patch, and drop the `USER` dance and `platform: linux/amd64`. Verify `docker compose -f docker/compose.yaml build pds` succeeds.
- [x] 1.2 Point `publish-lexicons.sh`, `setup-labeler.sh` and `reindex/gen-fixture.mjs` at `/app/node_modules`. Verify `gen-fixture.mjs` runs in the image.

## 2. Client

- [x] 2.1 Add `Space.GetSpace.withoutParams` and `INVALID_PARAMS`, and drop `DescribeServer.Output.spacesAlpha`.
- [x] 2.2 `probeSpacesSupport` replaces `describedSpacesSupport` in `SessionClients` and `SignUpHosts` (design D1–D3).
- [x] 2.3 Fakes answer the probe (`spacesSupported`, `spacesProbeFailing`, `spacesProbeUnreachable`). `SpacesSupportTest.theProbeReadsEachAnswer` covers the measured answers, and `SignUpHostsTest` covers an entryway. Verify `:core-lexicon:jvmTest`, `:core-data:jvmTest` and the feed and record presenter tests.

## 3. Docs

- [x] 3.1 Update `.agents/rules/docker.md`, `.agents/rules/data-and-auth.md`, `README.md` and the `SpaceMacVectors` provenance. Verify `scripts/check-agent-sync.sh`.

## 4. Integration checks

- [x] 4.1 `./gradlew check` passes (one unrelated flake, `SettingsSearchPresenterTest`, passed on rerun).
- [x] 4.2 On a reset stack, `spaces-smoke.sh alice`, `syncer-smoke.sh alice --blob`, `moderation-smoke.sh` and `clubs-host-smoke.py alice bob` pass.
- [x] 4.3 A signed-in session on the local PDS probes `Supported`, and a non-public save works.

## Workflow follow-up

- Archive the change with `/opsx:archive` once the tasks are done.
