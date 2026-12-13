## ADDED Requirements

### Requirement: Every one of our clients names our app
A shared record written from any of our clients, the web app's hosted client included, SHALL name a client id the AppView counts as ours, so editing, withdrawing and adopting treat it as our app's.

#### Scenario: Written from the web
- **WHEN** an athlete with sharing on saves a Public activity from the web app on a non-loopback origin
- **THEN** its `space.for-my.activity` names the web client id, and the AppView counts it as ours
