# Spec Delta

## MODIFIED Requirements

### Requirement: Spaces-capable local PDS
The local PDS SHALL run the standard atproto PDS distribution at `@atproto/pds` 0.6.0 or later, which serves the `com.atproto.space.*`, `com.atproto.memberspace.*` and `com.atproto.managedspace.*` XRPC methods of the Spaces beta. The image SHALL be pinned to an exact digest, so a rebuild never picks up an unreviewed release.

#### Scenario: PDS serves simplespace
- **WHEN** a signed-in local account calls `com.atproto.space.createSpace` on the local PDS with a `com.atproto.managedspace.policy`
- **THEN** the PDS creates the space and returns its `at:space/{did}/{type}/{skey}` URI as `space`

#### Scenario: Rebuild is reproducible
- **WHEN** the PDS image is rebuilt
- **THEN** it uses the same pinned digest, not whatever the moving `latest` tag points to now

### Requirement: Runs on Apple Silicon
The local PDS SHALL start natively on arm64 macOS hosts, with no amd64 emulation.

#### Scenario: Start on an arm64 Mac
- **WHEN** a developer brings the stack up on an Apple Silicon Mac
- **THEN** the PDS container runs its arm64 image and becomes healthy
