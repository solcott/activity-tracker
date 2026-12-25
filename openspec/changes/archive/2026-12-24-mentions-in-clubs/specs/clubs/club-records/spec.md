## ADDED Requirements

### Requirement: A description's mentions are kept beside it
The mentions in a club's description SHALL be kept in its club profile, at most 20, together with a fingerprint of the words they belong to, since the description is the group's own record, to which the app adds nothing. They SHALL be served and shown only while the description reads exactly as it did when they were saved. Otherwise it SHALL be served as plain text.

#### Scenario: Another app changes the description
- **WHEN** an app that knows nothing of our club profile rewrites the group's description
- **THEN** the new description is served with no mentions, and Edit club opens it with none

#### Scenario: Changed back
- **WHEN** the description is then put back word for word
- **THEN** its mentions are links again

#### Scenario: Only the name changes
- **WHEN** another app changes the group's name and leaves its description
- **THEN** the mentions stay links

#### Scenario: The records arrive in either order
- **WHEN** the AppView holds the new profile and not yet the new description
- **THEN** it serves the earlier description as plain text until the other arrives
