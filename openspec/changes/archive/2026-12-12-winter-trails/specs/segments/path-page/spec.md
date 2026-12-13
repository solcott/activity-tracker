# Spec Delta

## ADDED Requirements

### Requirement: A snowshoe route's sign says so
When a path's trail attributes mark a snowshoe route, the Trail page's sign SHALL end its kicker, after the sport groups and any one-way wording, with "Snowshoe route". iOS SHALL draw the same natively.

#### Scenario: Snowshoe route
- **WHEN** an athlete opens Moose Meadow, a trail with hike segments whose `trail` holds `snowshoe: true` and `seasons: [winter]`
- **THEN** the trail sign's kicker reads "Trail · Hike · Snowshoe route", and the folded Trail details line includes "Winter only"

#### Scenario: Native snowshoe route
- **WHEN** alice opens Moose Meadow on her iPhone
- **THEN** the native Trail page's sign reads the same kicker
