## MODIFIED Requirements

### Requirement: The Clubs tab points to the Inbox
While any club invites are pending, the Clubs tab's Your clubs view SHALL lead with one invite row, in the Inbox's tint, opening the Inbox. With one invite it SHALL name the club with its avatar, sports and member count; with several it SHALL show their count.

#### Scenario: One invite
- **WHEN** Bob has one pending club invite and opens the Clubs tab
- **THEN** the invite row names that club, and tapping it opens the Inbox

#### Scenario: Several invites
- **WHEN** Bob has three pending club invites
- **THEN** the invite row reads "3 club invites" and opens the Inbox
