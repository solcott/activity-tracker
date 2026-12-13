## ADDED Requirements

### Requirement: On the web a shared activity or post shows while its link waits
On the web, a link to an activity's or post's page that waits for sign-in SHALL first show that page signed out (`feed/signed-out-pages`) when the AppView serves it to a viewer who isn't signed in, and SHALL still open signed in once a session opens. Android, desktop and iOS SHALL keep showing sign-in with the shared-link notice.

#### Scenario: Shared activity on the web
- **WHEN** a visitor who isn't signed in loads `/profile/{did}/activity/{rkey}` for a Public activity on the web, then signs in from it
- **THEN** the activity's page shows signed out, and opens signed in after the redirect

#### Scenario: Shared activity in the apps
- **WHEN** a signed-out athlete opens a link to a Public activity on Android, desktop or iOS
- **THEN** sign-in shows with the shared-link notice, and the activity opens after sign-in
