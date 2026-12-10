## MODIFIED Requirements

### Requirement: The heading names the segment and its trails
The segment's sign SHALL show its kind and its trail rating's level in the kicker line, such as "Ride · Intermediate" or "Ski lift", its status as a status badge unless it is active, its current name, and its original name under it when a community name replaced it. Under the name it SHALL show "on" and the name of each trail or road the segment lies on, each opening that trail's page. A trail whose name hasn't loaded or failed to SHALL be left out.

#### Scenario: Segment on one trail
- **WHEN** a viewer opens Hogback Climb, an active Difficult ride segment on Hogback Ridge Trail
- **THEN** the sign reads "Ride · Difficult", no status badge, "Hogback Climb" and "on Hogback Ridge Trail", and tapping the trail's name opens its Trail page

#### Scenario: Unrated segment
- **WHEN** a viewer opens an athlete's ride segment with no rating
- **THEN** the kicker reads "Ride" and the sign shows no rating tile

#### Scenario: Athlete's segment on no trail
- **WHEN** a viewer opens a segment that lies on no trail or road
- **THEN** the sign shows no "on" line

#### Scenario: Renamed segment
- **WHEN** a viewer opens a segment whose community name replaced its original name
- **THEN** the sign shows the current name and, under it, the original

#### Scenario: Proposed segment
- **WHEN** a viewer opens a proposed ride segment
- **THEN** the sign shows a Proposed status badge, and the page says that proposed segments become active once enough athletes have done them
