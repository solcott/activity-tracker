## ADDED Requirements

### Requirement: A water spot's Conditions card shows people's reports
A surf or swim spot's screen SHALL show, in place of the dive conditions, the Conditions strip of people's reports and official advisories (`sites/water-spots`), with no visibility or depth. `feed.getSiteConditions` SHALL return no conditions for a spot.

#### Scenario: Swim spot
- **WHEN** a viewer opens a swim spot
- **THEN** its Conditions card shows the Water, Surface and Hazards cells from swimmers' reports, with no visibility or depth
