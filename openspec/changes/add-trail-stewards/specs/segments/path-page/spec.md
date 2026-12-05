## MODIFIED Requirements

### Requirement: The Trail page shows its official status
When a trail or any of its listed segments has an official status or a steward's status, the Trail page SHALL show its Conditions card with the trail's official status first, and SHALL list officially closed segments before the others in it. A segment row SHALL read "Closed by <who sets it>" under its name when it is officially closed, or "Closed per <club>" when a steward closed it. iOS SHALL draw it natively.

#### Scenario: Trail closed
- **WHEN** a viewer opens Oak Vista Trail, officially closed by Draper City
- **THEN** its Conditions card leads with "Closed by Draper City"

#### Scenario: One segment closed
- **WHEN** one of a trail's six segments is officially closed and the others are open
- **THEN** that segment is listed first in the card, and its row reads "Closed by Draper City"

## ADDED Requirements

### Requirement: The Trail page names its steward
A stewarded trail SHALL show "Looked after by <club>" under its name with the club's avatar and domain badge, opening the club; its notice under the status in the Conditions card; and its next work day as a strip with Help out.

#### Scenario: Stewarded trail
- **WHEN** a viewer opens Corner Canyon Trail, closed by Draper Trail Alliance until May 3 with a work day on Apr 26
- **THEN** the page shows the steward line, its Conditions card leads with "Closed until May 3 · Per Draper Trail Alliance" and the notice, and the card has a work day strip with Help out
