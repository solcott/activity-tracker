# Spec Delta

## ADDED Requirements

### Requirement: An event shows the places another calendar app set
When a club's event carries locations other than its geo meeting point (an address, a place, a Foursquare or H3 location), the event page SHALL show the first address or place name under the meeting point, and editing the event in the app SHALL keep them.

#### Scenario: An address from another app
- **WHEN** the club's event, edited in another calendar app, carries the geo meeting point and an address "1 Trailhead Rd, Draper, UT"
- **THEN** the event page shows the meeting point and the address under it

#### Scenario: Editing keeps it
- **WHEN** an admin changes the event's time in the app
- **THEN** the address stays on the event
