# Spec Delta

## MODIFIED Requirements

### Requirement: The page lists checked hosts
The Create an account page SHALL list the app's listed hosts and Another host. When the page opens, it SHALL probe each listed host, without auth, for whether it keeps private data (`SpacesSupport`). Each host SHALL say "Keeps private data", "Public only", or that it couldn't be checked. A host that couldn't be checked SHALL stay usable. The page SHALL say that creating an account happens at the host, and that the account can be used with other ATProto apps.

#### Scenario: A host with Spaces
- **WHEN** a listed host refuses the probe's missing `space` parameter
- **THEN** its row says "Keeps private data"

#### Scenario: A public-only host
- **WHEN** a listed host answers the probe `MethodNotImplemented`
- **THEN** its row says "Public only"

#### Scenario: A host that answers only signed-in calls
- **WHEN** a listed host answers the probe `AuthMissing`, as an entryway does
- **THEN** its row says it couldn't be checked, and Sign up is still offered

#### Scenario: Unreachable host
- **WHEN** a listed host doesn't answer the probe
- **THEN** its row says it couldn't be checked, and Sign up is still offered
