# Spec Delta

## ADDED Requirements

### Requirement: The Trail page shows its official status
When a trail or any of its listed segments has an official status, the Trail page SHALL show its Conditions card with the trail's official status first, and SHALL list officially closed segments before the others in it. A segment row SHALL read "Closed by <who sets it>" under its name when it is officially closed. iOS SHALL draw it natively.

#### Scenario: Trail closed
- **WHEN** a viewer opens Oak Vista Trail, officially closed by Draper City
- **THEN** its Conditions card leads with "Closed by Draper City"

#### Scenario: One segment closed
- **WHEN** one of a trail's six segments is officially closed and the others are open
- **THEN** that segment is listed first in the card, and its row reads "Closed by Draper City"
