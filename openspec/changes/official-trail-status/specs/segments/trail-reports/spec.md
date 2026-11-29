# Spec Delta

## ADDED Requirements

### Requirement: The Conditions card shows an official status
When a segment has an official status (`segments/official-trail-status`), the Segment page SHALL show the Conditions card, with the official status above the riders' conditions: "Closed by <who sets it>" in the error colour with the closed icon, or "Open per <who sets it>", each with since when if known and when it was last checked. An official closure SHALL lead even when riders' reports say otherwise. iOS SHALL draw it natively.

#### Scenario: Closed by Draper City
- **WHEN** a segment is officially closed by Draper City since this morning, and two riders said Dry yesterday
- **THEN** the card leads with "Closed by Draper City", "Since 8:15 AM", in the error colour, followed by the riders' Dry summary

#### Scenario: Officially open, no reports
- **WHEN** a segment is officially open and has no reports
- **THEN** the card shows "Open per Draper City" and says there are no reports in the last 14 days

#### Scenario: No official status
- **WHEN** a segment has no official status
- **THEN** its Conditions card is drawn as before
