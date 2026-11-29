# Spec Delta

## ADDED Requirements

### Requirement: The Trail page shows its description and photo
When a trail has a photo, the Trail page SHALL show it at the head of its list, credited with its attribution and licence, opening the photo viewer when tapped. When it has a description, the page SHALL show it below its name, folded to 4 lines with a control to read all of it, credited the same way. With neither, the page SHALL lay out as before. iOS SHALL draw them natively.

#### Scenario: Draper trail
- **WHEN** a viewer opens Oak Vista Trail, which has a photo and a 900-character description
- **THEN** the page shows the photo credited "Draper City GIS Division · CC BY 4.0" and the description folded to 4 lines with a "More" control

#### Scenario: Short description
- **WHEN** a trail's description fits in 4 lines
- **THEN** it is shown whole, with no control

#### Scenario: Plain OSM trail
- **WHEN** a trail has neither a description nor a photo
- **THEN** the Trail page lays out as before
