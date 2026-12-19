# Spec Delta

## ADDED Requirements

### Requirement: Clients mint service auth under the AppView permission
Where the deployment uses permission sets, the athlete set's permission to call the AppView's methods SHALL take its audience from the sign-in's `include:` scope, which SHALL name the AppView's service in its DID document. Clients SHALL ask for service auth with that audience and the called method as `lxm`, as they do today. A PDS refusing to mint it for a missing scope SHALL count as a missing scope, not a failed call.

#### Scenario: Token for a query
- **WHEN** an athlete signed in with the athlete set opens an activity
- **THEN** their PDS mints a token for the AppView with `lxm` the method called, and the activity loads

#### Scenario: Another audience
- **WHEN** that session asks its PDS for service auth to a different service for one of the AppView's methods
- **THEN** the PDS refuses it

#### Scenario: Refused for a missing scope
- **WHEN** the PDS refuses to mint a token because the session lacks the AppView permission
- **THEN** the app shows the sign-in-again notice for the feature, not a load error
