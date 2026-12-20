## MODIFIED Requirements

### Requirement: An opted-out athlete is hidden from every query without a viewer
The AppView SHALL serve nothing of an opted-out athlete to a query without a viewer: their activities, posts, comments, profile, their place in lists, and their place in sign-in suggestions. A change to the switch or the label SHALL apply within a minute of the record reaching the AppView. Signed-in viewers SHALL be unaffected.

#### Scenario: Comments elsewhere
- **WHEN** opted-out dan commented for everyone on alice's Public ride
- **THEN** `getComments` without a viewer leaves dan's comment out, and counts it out

#### Scenario: Signed in
- **WHEN** bob, signed in, opens dan's Public ride
- **THEN** he sees it as before

#### Scenario: Sign-in suggestions
- **WHEN** someone on the login screen types `dan`, and dan has opted out by the switch or Bluesky's label
- **THEN** the AppView's suggestions leave dan out
