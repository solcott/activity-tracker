## ADDED Requirements

### Requirement: Moderation is staffed before launch
The production checklist SHALL NOT be complete until the app's labeler is configured, Bluesky's moderation labeler is trusted, the triage account is set, and the moderation runbook names an owner and a backup who have the moderator role and have each handled a test report end to end on production.

#### Scenario: No named owner
- **WHEN** everything else on the checklist is done but the runbook names no moderation owner
- **THEN** the checklist is not complete and the app doesn't launch

#### Scenario: A test report
- **WHEN** the owner checks the launch item
- **THEN** they have sent a report from a test account, seen it in the labeler's queue, taken it down, seen it gone from the app, and reversed it
