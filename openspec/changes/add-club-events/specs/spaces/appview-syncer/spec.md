## MODIFIED Requirements

### Requirement: The AppView syncs club spaces it is admitted to by role
The AppView SHALL sync a club's `meta`, `members`, `space.club`, `space.clubDiscussion` and `space.clubEvents` spaces with the credentials, notifications, verification, reconcile and failure containment it uses for tier spaces. The club's host, not the AppView, SHALL decide whether it may read, and the AppView SHALL never write to them. A refused club space SHALL be retried with backoff, and dropped after 24 hours of refusals as clubs/club-records says.

#### Scenario: Refused after access removed
- **WHEN** a club's host starts refusing the AppView's credential for the `members` space
- **THEN** the AppView keeps syncing other spaces, retries this one with backoff, and drops its members after 24 hours

#### Scenario: Discussions turned on later
- **WHEN** an admin turns discussions on for an existing club
- **THEN** the AppView starts syncing its discussion space without waiting for the next reconcile

#### Scenario: Events turned on later
- **WHEN** an admin turns events on for an existing club
- **THEN** the AppView starts syncing its events space without waiting for the next reconcile

### Requirement: Only club records are indexed from club spaces
From a club's `meta`, `members`, club, discussion and events spaces, the AppView SHALL index only the records clubs/club-records names. It SHALL ignore activities, posts and every other collection written there.

#### Scenario: Activity in a club space
- **WHEN** a member writes a `feed.activity` into a club's `members` space
- **THEN** the AppView doesn't index or serve it

#### Scenario: Post in the discussion space
- **WHEN** a member writes a `feed.post` into a club's discussion space
- **THEN** the AppView doesn't index or serve it

#### Scenario: Post in the events space
- **WHEN** a member writes a `feed.post` into a club's events space
- **THEN** the AppView doesn't index or serve it
