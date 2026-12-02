# Spec Delta

## MODIFIED Requirements

### Requirement: The Moderation page is native on iOS
On iOS the Moderation page SHALL be drawn natively with what the shared page shows: the subject URI field with the page's one-line help and More, Open, which is held while a subject opens, a URI that isn't a record address or a failed open, and the subject card with its notice, or the not under review notice.

#### Scenario: A Followers comment
- **WHEN** a moderator opens the URI of bob's reported Followers comment on the iOS page
- **THEN** the page shows a card with bob's name, the Followers badge and the comment's text, and a notice that this look was recorded

#### Scenario: Not an address
- **WHEN** a moderator types "hello" and taps Open
- **THEN** the page says that isn't a valid record address, and shows no subject

## ADDED Requirements

### Requirement: The Moderation page shows the subject as a card
The Moderation page SHALL show an opened subject as a card: its author, a badge naming who may see it, and the activity's map and figures or the comment's text. Under the card it SHALL show a notice saying who may see it and, for a subject that isn't public, that it's open because it's under review and this look was recorded. A subject that isn't under review SHALL be a notice in the card's place.

#### Scenario: A Followers activity
- **WHEN** a moderator opens bob's reported Followers activity
- **THEN** the card shows bob, the Followers badge, the map and figures, and the notice says this look was recorded

#### Scenario: A public activity
- **WHEN** a moderator opens a public activity
- **THEN** the card shows the Public badge, and the notice says nothing about recording

#### Scenario: Not under review
- **WHEN** the AppView answers not found
- **THEN** the page shows the not under review notice
