# Spec Delta

## MODIFIED Requirements

### Requirement: Spaces used only where the PDS supports them
A session SHALL use spaces only when its OAuth scope grants space access and the athlete's PDS serves Spaces. At session start, the client SHALL probe the PDS once, as the athlete, by calling `com.atproto.space.getSpace` without its required `space`. When the probe can't tell, the session SHALL decide from the scope alone.

#### Scenario: Supported PDS
- **WHEN** an athlete signs in with the `space:` scope on a PDS that refuses the probe's missing `space` parameter
- **THEN** non-public visibilities are available as before

#### Scenario: PDS without Spaces
- **WHEN** an athlete signs in on a PDS that answers the probe `MethodNotImplemented`
- **THEN** the session writes nothing to spaces, and public features work as before

#### Scenario: Other client errors
- **WHEN** the athlete's PDS answers the probe with a client error other than 401 or 403
- **THEN** the session treats the PDS as without Spaces

#### Scenario: Lookup fails
- **WHEN** the athlete's PDS doesn't answer the probe at session start, or answers it 401, 403 or with a server error
- **THEN** the session's spaces access follows its scope alone
