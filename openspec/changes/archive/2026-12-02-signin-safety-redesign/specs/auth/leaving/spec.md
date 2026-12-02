# Spec Delta

## MODIFIED Requirements

### Requirement: After leaving, the login screen says so
Once leaving finishes, the app SHALL show the login screen with a notice in place of the promises that the athlete has left Activity Tracker and that their atproto account is unchanged. Signing in again SHALL start the account afresh.

#### Scenario: Left
- **WHEN** alice's leave finishes
- **THEN** the login screen shows a notice that she has left Activity Tracker and her `alice.test` account is unchanged, where the promises would be
