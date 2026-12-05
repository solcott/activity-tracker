# Spec Delta

## MODIFIED Requirements

### Requirement: Club feed settings
Settings SHALL have a Clubs page holding:
- the default "Show my activities in club feeds"
- the default "List me in club stats"
- for each club the athlete is in, a strip whose summary names that club's choices, opening to a Feed switch, a Stats switch and, for a club that shows its members, a "Show me to non-members" switch

Each choice SHALL show at once, and when it can't be queued SHALL show the earlier value with what failed.

#### Scenario: Both choices summarised
- **WHEN** an athlete is in a club's feed and not in its stats
- **THEN** that club's strip summary says so

#### Scenario: From the club page
- **WHEN** a member turns off Show my activities here in the Member menu
- **THEN** Settings → Clubs shows that club's Feed switch off

#### Scenario: Changed offline
- **WHEN** an athlete turns a club's Feed switch off while offline
- **THEN** the switch shows off at once, and the choice is published once the device is back online

#### Scenario: Save fails
- **WHEN** a per-club switch can't be queued because the session can't reach the athlete's spaces
- **THEN** it returns to its earlier value and the page says it couldn't save

#### Scenario: Listing offered only where it applies
- **WHEN** an athlete is in one club that shows its members and one that doesn't
- **THEN** only the first club's strip offers Show me to non-members

## ADDED Requirements

### Requirement: Club choices are queued
A choice on the Clubs page SHALL be queued (`data/outbox`), also offline, and published when the device can reach the server. One the server refuses SHALL be listed in the upload queue as the Clubs settings, with Retry and Discard.

#### Scenario: Refused choice
- **WHEN** the server refuses a queued change to a club's Stats switch
- **THEN** the switch keeps its new value and the upload queue lists the refused Clubs settings change
