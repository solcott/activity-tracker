## MODIFIED Requirements

### Requirement: Trusted labelers
The AppView SHALL honor labels from exactly two sources, set in its configuration: the app's own labeler, and Bluesky's moderation labeler. From the app's labeler it SHALL honor labels on any subject. From Bluesky's labeler it SHALL honor only labels whose subject is an account DID. It SHALL also honor a club's labels, only for subjects in that club's own spaces (`clubs/club-moderation`). Labels from any other source SHALL be ignored.

#### Scenario: Bluesky label on a record ignored
- **WHEN** Bluesky's labeler labels a record URI
- **THEN** the AppView stores nothing from it

#### Scenario: Bluesky account label honored
- **WHEN** Bluesky's labeler labels bob's DID `spam`
- **THEN** the AppView applies `spam` to bob's account

#### Scenario: Club label inside the club
- **WHEN** Lone Peak Riders labels a thread in its discussion space `!hide`
- **THEN** the AppView applies `!hide` to that thread for its members
