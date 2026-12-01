## ADDED Requirements

### Requirement: An expanded section shows its media
When a section has a photo or a description, the Trail page SHALL show them while the section is expanded, between its section row and its first row, at its rows' indent: the photo as a small square beside the description, which is folded to 3 lines with a control to read all of it, then their credit, worded as the trail's own media's is. Tapping the photo SHALL open the photo viewer with it first. A collapsed section SHALL show neither. A photo that fails to load SHALL leave only its credit. iOS SHALL draw them natively inside the section's disclosure content.

#### Scenario: Limelight on Rush
- **WHEN** a viewer opens Rush Trail and its Limelight section is expanded
- **THEN** Draper's Limelight photo, "Photo and text: Draper City GIS Division · CC BY 4.0" and the folded description show above the Limelight rows

#### Scenario: Collapsed
- **WHEN** the viewer collapses Limelight
- **THEN** its media are hidden with its rows

#### Scenario: Section without media
- **WHEN** the Through the Trees Trail section has no media
- **THEN** it lays out as before

## MODIFIED Requirements

### Requirement: The Trail page folds a section's rows together
When at least two of the page's segment-group rows are in one of the path's sections (`segments/segment-paths`), the Trail page SHALL list them under one collapsible section row, named after the section, with the length of its longest row and the sport groups and direction wording of its rows, as a segment group's row words them. A section with only one listed row SHALL be listed as that plain row, unless the section has a photo or a description, in which case it SHALL be listed as a section row holding that one row. A row is in the section that its shown segment is in.

#### Scenario: Through the Trees
- **WHEN** the Rush page lists "Rush › Through the Trees Trail" (4.16 mi), its spans to Bonneville Shoreline and Canyon Hollow, and "Rush - Through the Trees Trail" (1.07 mi), all in the Through the Trees Trail section
- **THEN** it lists one section row, "Through the Trees Trail", 4.16 mi, holding those four rows

#### Scenario: Rows in no section
- **WHEN** "Rush → Bonneville Shoreline" and an athlete's own segment on Rush are in no section
- **THEN** each is listed as a plain row among the sections, by length

#### Scenario: One row left after the sport filter
- **WHEN** the Rush page lists only ride segments, only one Through the Trees Trail row is ridden, and that section has no media
- **THEN** Through the Trees Trail is listed as a plain row

#### Scenario: One row in a section with media
- **WHEN** the Rush page lists only one Limelight row, and the Limelight section has a description
- **THEN** Limelight is listed as a section row holding that row, so its description can show
