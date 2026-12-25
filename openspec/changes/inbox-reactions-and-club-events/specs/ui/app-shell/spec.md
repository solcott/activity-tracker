# Spec Delta

## MODIFIED Requirements

### Requirement: You is marked while the Inbox holds something
While the Inbox entry's count (`graph/people-inbox`) is above zero, You SHALL carry a mark in every shell, whether or not You is selected. A screen reader SHALL read the count with You.

#### Scenario: A mention arrives
- **WHEN** alice is on the feed and has one new mention
- **THEN** You carries the mark, and a screen reader reads "You, 1 in Inbox"

#### Scenario: Read
- **WHEN** nothing waits and she opens the Inbox with that mention
- **THEN** the mark goes

#### Scenario: Something still waits
- **WHEN** a follow request waits and she has seen every mention
- **THEN** the mark stays until she answers the request

#### Scenario: Signed out
- **WHEN** no one is signed in
- **THEN** nothing is marked

#### Scenario: Only likes
- **WHEN** nothing waits and all that is new is likes and reposts
- **THEN** nothing is marked
