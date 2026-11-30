## ADDED Requirements

### Requirement: A section takes the media of the trail folded into it
When an agency path is folded into an OSM path and its candidates join a section (an absorbed agency trail's candidates join its section), that section SHALL take the agency path's description and photo, each keeping the agency path's attribution and licence. When several do, the section SHALL take the first description and the first photo in the absorbed paths' id order. An absorbed path whose name agrees with the OSM path's own name SHALL pass its media to the path, never to a section, and one whose name agrees with neither SHALL pass its media to neither. The paths file SHALL hold each section's media by section name, with the photo as its source URL.

#### Scenario: Limelight into Rush
- **WHEN** Draper's Limelight Trail, which has a description and a photo, is folded into Rush Trail's Limelight section
- **THEN** Rush Trail's Limelight section carries them credited to "Draper City GIS Division", and Rush Trail itself carries neither

#### Scenario: Another name by geometry
- **WHEN** Draper's Oak Hollow Trail is folded into Bonneville Shoreline Trail at 90% and no section's name agrees with it
- **THEN** neither the path nor any section carries Oak Hollow's description or photo
