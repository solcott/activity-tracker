# Spec Delta

## ADDED Requirements

### Requirement: The Trail page shows its official photo
When a trail has a photo, the Trail page SHALL show it after the conditions card and the trail's summary line, credited directly under it with its attribution and licence, and SHALL open the trail's photos with it first when tapped. A photo that fails to load SHALL leave only its credit. iOS SHALL draw it natively.

#### Scenario: Draper trail
- **WHEN** a viewer opens Oak Vista Trail, which has a photo and a description from Draper City
- **THEN** the page shows its conditions, its summary line, then the photo credited "Photo and text: Draper City GIS Division · CC BY 4.0"

#### Scenario: Photo fails to load
- **WHEN** the photo can't be loaded
- **THEN** no empty box shows, and its credit line stays

### Requirement: The Trail page shows its official description
When a trail has a description, the Trail page SHALL show it after the photo, folded to 4 lines with a control to read all of it, credited after it unless the photo's credit already names its source. With neither a photo nor a description, the page SHALL lay out as before. iOS SHALL draw it natively.

#### Scenario: Long description
- **WHEN** a trail's description runs past 4 lines
- **THEN** it shows folded with a "More" control, and "Less" folds it again

#### Scenario: Short description
- **WHEN** a trail's description fits in 4 lines
- **THEN** it is shown whole, with no control

#### Scenario: Plain OSM trail
- **WHEN** a trail has neither a description nor a photo
- **THEN** the Trail page lays out as before
