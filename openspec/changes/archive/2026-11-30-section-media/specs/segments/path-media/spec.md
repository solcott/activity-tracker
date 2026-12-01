## ADDED Requirements

### Requirement: A section carries its own media
A trail path's section MAY carry a description and a photo. Each SHALL be cleaned, hosted, credited and limited exactly as a path's own (a path's description is plain text; a path's photo is hosted by the importer), with the photo's alt text being the section's name. A section without media SHALL be written as before.

#### Scenario: Limelight section
- **WHEN** Rush Trail's Limelight section takes Draper's Limelight description and photo
- **THEN** the record's Limelight section holds the plain text and a re-encoded JPEG blob with alt text "Limelight", each credited to "Draper City GIS Division" under `CC-BY-4.0`, and the record holds no Draper URL

### Requirement: Publishing paths keeps section media current
`publish-paths` SHALL write each section's description and photo, rewrite the path when a section's description text or photo bytes differ from its record's, and remove them when the paths file's section has none. It SHALL NOT upload a section photo again whose bytes are unchanged, and a section photo that can't be fetched SHALL leave the record's own section photo in place and be reported, naming the path and the section.

#### Scenario: Unchanged section photo
- **WHEN** a newer paths file holds the same Limelight photo bytes
- **THEN** no blob is uploaded for it, and the path isn't rewritten for it

#### Scenario: Section photo unreachable
- **WHEN** Draper's server returns 404 for the Limelight photo, and the record already holds one
- **THEN** the record keeps its Limelight photo, and the run reports "Rush Trail › Limelight"

### Requirement: Path views serve section media
`getPath` SHALL serve each returned section's description, with attribution and licence, and its photo as an `/img` URL with alt text, aspect ratio, attribution and licence, when the record's section has them. Only the segment importer's records' section media SHALL be served, and the AppView's media redirect SHALL serve a section photo as it does a path photo.

#### Scenario: Rush view
- **WHEN** a viewer opens Rush Trail
- **THEN** its Limelight section view carries the description and a photo URL on the AppView's `/img` path, never Draper's server
