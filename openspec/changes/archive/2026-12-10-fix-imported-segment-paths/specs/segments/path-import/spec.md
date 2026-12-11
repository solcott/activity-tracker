## MODIFIED Requirements

### Requirement: A published path can be refreshed
`publish-paths` SHALL replace a published path's name, line, sport groups, sections, segments outside sections and trail attributes with the paths file's when they differ, keeping its key, and removing its `trail` when the file's path has none.

#### Scenario: Trail extended in OSM
- **WHEN** a newer extract adds 300 m to the end of a published trail's line, keeping its ends' features
- **THEN** the path is rewritten under the same key with the longer line

#### Scenario: Only sections changed
- **WHEN** a newer extract keeps Rush Trail's name, line and sport groups but newly gives it sections
- **THEN** the path is rewritten under the same key with its sections

#### Scenario: Trail attributes added
- **WHEN** a newer paths file gives a published path `surfaces` of 100% `gravel` where its record has no `trail`
- **THEN** the path is rewritten under the same key with that `trail`

#### Scenario: Only segments outside sections changed
- **WHEN** a newer extract keeps Peacemaker Trail's name, line, sport groups and sections but newly lists six candidates outside any section
- **THEN** the path is rewritten under the same key with those segments

### Requirement: Published sections name only published segments
`publish-paths` SHALL write on each path record only the sections that hold the ids of the importer's published segments, listing only those ids, and SHALL leave out sections with no published segment. It SHALL likewise write in the path's `segments` only the ids of published segments, and leave `segments` out when none is published.

#### Scenario: Unridden branch
- **WHEN** none of the Limelight section's candidates has been published
- **THEN** the published Rush Trail names no Limelight section

#### Scenario: Unpublished member outside sections
- **WHEN** Peacemaker Trail lists two candidates outside any section and only one of them is published
- **THEN** the published Peacemaker Trail's `segments` holds only the published one's id

### Requirement: An absorbed agency trail's candidates join its section
When an agency trail path is written only as an OSM path, each kept candidate of the agency path's family SHALL be listed where the agency path's name agrees:
- **The OSM path's own name:** on the path outside any section.
- **Otherwise, a section's name:** in the first such section, in the order the path lists its sections.
- **Neither:** outside any section.

A candidate SHALL be in at most one section. A section holding only absorbed candidates SHALL be listed like any other. A candidate listed outside any section SHALL be in the path's segments outside sections.

#### Scenario: Limelight into Rush
- **WHEN** Draper's Limelight Trail is folded into Rush Trail, and the extract keeps "Limelight (uphill)", "Limelight (downhill)" and its spans
- **THEN** Rush Trail's "Limelight" section holds their ids beside the OSM "Rush - Limelight" candidates

#### Scenario: Rush into Rush
- **WHEN** Draper's Rush Trail is folded into the OSM Rush Trail
- **THEN** its candidates, such as "Rush: Gas Line (Bike Trail) → Canyon Hollow", are in no section of the path and are listed in its segments outside sections

#### Scenario: Peacemaker into Peacemaker
- **WHEN** Draper's Peacemaker is folded into the OSM Peacemaker Trail, and the extract keeps "Peacemaker: Hidden Meadows → Longview" in ride, run and hike
- **THEN** Peacemaker Trail lists those three candidates' ids, and those of the reverse direction, outside any section

## ADDED Requirements

### Requirement: A trail path lists its candidates outside sections
Each trail path in the paths file SHALL list, as its segments outside sections, the ids of the extract's kept candidates on it (after duplicates are dropped) that none of its sections lists: its own family's candidates whose ways are on the path, and the members of any agency path written only as this path. The ids SHALL be sorted, and at most 1,000 kept, the first by order, printing the path's name when some are left out. A path with none SHALL list none.

#### Scenario: Plain trail
- **WHEN** a trail of one name with no sections is extracted with four kept candidates
- **THEN** its path lists those four ids outside sections

#### Scenario: Sectioned trail
- **WHEN** Rush Trail's "Through the Trees Trail" section lists a candidate
- **THEN** that candidate's id isn't also listed outside sections

#### Scenario: Too many members
- **WHEN** a long trail has 1,200 kept candidates outside sections
- **THEN** its path lists the first 1,000 ids and extract prints the path's name

### Requirement: A path lists only candidates on its line
Every candidate a trail path lists, in a section or outside sections, SHALL lie on the path's own line by the AppView's ordinary membership test (a quarter of its length or 1 km within the corridor, against that path alone). A candidate that doesn't SHALL be left out of the path's lists, wherever it came from; a section left with no candidates SHALL stay in the file, and `publish-paths` leaves it out as it leaves out any section with no published segment.

#### Scenario: Agency trail folded by name, partly followed
- **WHEN** the Ogden River Pkwy agency trail is folded into the OSM Ogden River Parkway by name with 70% of it followed, and one of its candidates lies on the 30% the OSM path doesn't follow
- **THEN** Ogden River Parkway doesn't list that candidate, and lists those of its candidates that lie on its line

#### Scenario: Peacemaker's last stretch
- **WHEN** "Peacemaker: Hidden Meadows → Longview" runs 80% along Peacemaker Trail and the rest along Hidden Meadows Foot Path
- **THEN** Peacemaker Trail still lists it
