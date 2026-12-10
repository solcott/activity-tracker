## ADDED Requirements

### Requirement: Event states are status badges
An event's Cancelled, Time changed or Full SHALL be a status badge, on its card and on the event page, tinted apart from the member's own answer, which stays a quiet badge.

#### Scenario: Full and going
- **WHEN** a member who is going views a full event
- **THEN** Full shows as a tinted status badge with its icon, and "You're going" as the quiet answer badge

#### Scenario: Cancelled on the event page
- **WHEN** a member opens a cancelled event
- **THEN** Cancelled under its title is the same status badge the card shows
