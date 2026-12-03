# Proposal

## Why

Spaces left alpha on 2026-11-30: bluesky-social/atproto#6031 merged them into `main`, and they ship in the ordinary PDS release, `@atproto/pds` 0.6.0 (the `ghcr.io/bluesky-social/pds` distribution, v0.4.600). There is no migration guide this time, and the `pds-spaces-alpha` image is retired. Diffing our pin (atproto `1f510f8e`, the 2026-11-24 alpha) against the merge (`209184ef`) gives:

| Area | Change | Effect here |
|---|---|---|
| `com.atproto.space`, `memberspace`, `managedspace`, `personalspace` lexicons | Two `description` strings | None |
| `@atproto/space` (commits, MACs, credentials, STAR) | Identical tree | `SpaceMacVectors` stay valid |
| `space:` OAuth scope parser | Refactor, same syntax | Our scope strings are unchanged |
| PDS database migrations | Squashed and renumbered | An alpha volume doesn't upgrade: wipe |
| `describeServer` | **`spacesAlpha: true` removed** | **Every PDS read as `Unsupported`**: athletes locked to Public, no sign-up host shown as keeping private data |
| Image | The standard multi-arch distribution, a new layout | Dockerfile, compose and two scripts change |

## What Changes

- **BREAKING. Spaces support is probed.** `probeSpacesSupport` replaces `describedSpacesSupport`. It calls `com.atproto.space.getSpace` without its required `space` (`Space.GetSpace.withoutParams`), and reads the answer:
  - 400 "`Invalid com.atproto.space.getSpace params`" means Supported. A PDS with Spaces validates against the lexicon first.
  - 501 or another 4xx means Unsupported. A PDS without Spaces forwards the unknown method to its AppView, or answers "No service configured".
  - 401 or 403 means Unknown. An entryway or proxy wants auth before routing, as `bsky.social` does for every method.
  - A 5xx or a network failure also means Unknown.
- `DescribeServer.Output` loses `spacesAlpha`. Club discovery still reads `did` and `availableUserDomains`.
- **Local stack:**
  - The PDS is `ghcr.io/bluesky-social/pds:0.4.600`, pinned by digest. It runs natively on arm64, as root, from `/app`.
  - `publish-lexicons.sh` and `setup-labeler.sh` run `node` from `/app/node_modules/@atproto/pds`.
  - The reindex fixture generator's paths follow the new layout.
  - A stack made under the alpha image needs `scripts/dev.sh --reset`.
- **Docs:** `.agents/rules/docker.md`, `.agents/rules/data-and-auth.md`, `README.md` and the `SpaceMacVectors` provenance.

Not applied, with evidence:
- **Wire format:** the space lexicons and `@atproto/space` are unchanged, so `core/lexicon`, `core/atproto/space`, the Room database and the AppView keep their shapes and data.
- **`PDS_SPACES_MIGRATION*` (#5981):** it gives existing accounts a `#atproto_kem` key. Local accounts are created on the new image and get one at creation.
- **New methods** (`createRecord`, `applyWrites`, `listSpaces`, `importRepo`, memberspace member management): nothing here needs them yet.

## Capabilities

### Modified Capabilities
- `spaces/client-protocol`: support is probed, not read from `describeServer`.
- `auth/create-account`: listed hosts are checked by the same probe; a host that answers only signed-in calls shows as unchecked.
- `dev/local-stack`: the local PDS is the standard 0.6.0 distribution, native on arm64.

## Impact

- **`core/lexicon`:** `atproto/Server.kt`, `atproto/Space.kt`, `SpaceSerializationTest`.
- **`core/data`:** `di/SessionClients.kt`, `auth/SignUpHosts.kt`, the `FakeAthletePds` probe knobs, `SpacesSupportTest`, `SignUpHostsTest`, `GrantStatusTest` and `PrivacyZonesTest`.
- **Presenter tests:** `SessionTestFixture`, `FeedPresenterTest` and `ManualActivityPresenterTest`.
- **Docker:** `pds.Dockerfile`, `compose.yaml`, `publish-lexicons.sh`, `setup-labeler.sh`, and the AppView's `reindex/gen-fixture.mjs`.
- **Data:** nothing stored changes. The local PDS volume is wiped.
