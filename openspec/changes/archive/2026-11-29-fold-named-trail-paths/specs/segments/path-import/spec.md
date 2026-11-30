## MODIFIED Requirements

### Requirement: An agency trail that OSM also maps gives one path
When at least 90% of an agency trail path's length follows a single OSM trail path, extract SHALL write only the OSM path. The OSM path SHALL keep its own name, line, id, source, licence and attribution, and SHALL be open to the sport groups of both paths. An agency path that no OSM path covers this way SHALL be written as before.

#### Scenario: Trail in both datasets
- **WHEN** a region holds the OSM trail "Little Cottonwood Creek Trail" and the Forest Service trail "Little Cottonwood Creek" along the same line
- **THEN** the paths file holds only the OSM path "Little Cottonwood Creek Trail", crediting OpenStreetMap

#### Scenario: Agency opens a sport OSM doesn't
- **WHEN** the agency trail is open to ride, run and hike, and the OSM trail it follows only to run and hike
- **THEN** the OSM path is open to ride, run and hike, so the agency's ride segments lie on it

#### Scenario: Agency trail OSM lacks
- **WHEN** a Forest Service trail follows no OSM trail path for most of its length
- **THEN** the paths file holds its agency path

#### Scenario: Agency path already published
- **WHEN** a region's agency path was published by an earlier import, and the region is imported again after OSM maps the same trail
- **THEN** the new paths file no longer lists the agency path, and `publish-paths` deletes it once no region lists it

#### Scenario: Most but not all, under another name
- **WHEN** Draper's "Oak Hollow Trail" follows the OSM path "Bonneville Shoreline Trail" for 80% of its length
- **THEN** the paths file holds Draper's path, since their names don't agree and 80% is under 90%

## ADDED Requirements

### Requirement: An agency trail OSM maps under an agreeing name gives one path
Extract SHALL also write only the OSM trail path in place of an agency trail path when all of these hold:
- their names agree;
- at least 60% of the agency path's length follows that OSM path, by the same test as the 90% rule;
- the stretches that follow it add up to at least 150 m.

Names SHALL agree when, after both are normalised, every word of the shorter is among the words of the longer, and the shorter keeps at least one word. Normalising SHALL:
- lowercase the name and remove diacritics and apostrophes;
- drop text in brackets;
- turn other punctuation and hyphens into spaces;
- drop each generic word of the region's language (`segments/trail-candidates`), wherever it stands.

The agency path's name SHALL be compared with the OSM path's name and with the name of each section of the OSM path's family.

The OSM path SHALL be kept and opened as under the 90% rule. When an OSM path covers the agency path by the 90% rule, it SHALL win. Among OSM paths that agree by name, the one the agency path follows furthest SHALL win. Extract SHALL print each fold made on names, with both paths' names, the share followed and its length in metres.

#### Scenario: Same trail, same name
- **WHEN** Draper's "Spring Hollow Trail" follows the OSM path "Spring Hollow Trail" for 88% of its 1.9 km
- **THEN** the paths file holds only the OSM path, open to the sport groups of both

#### Scenario: A longer name
- **WHEN** Draper's "Rattle Off" follows the OSM path "Rattle Off DH Trail" for 89% of its 199 m
- **THEN** the paths file holds only the OSM path

#### Scenario: Qualifiers and punctuation
- **WHEN** Draper's "Jacob's Ladder Trail Foot Path (Forest Service)" follows the OSM path "Jacobs Ladder Trail" for 77% of its length
- **THEN** the names agree and the paths file holds only the OSM path

#### Scenario: Agreeing with a section
- **WHEN** Draper's "Limelight Trail" follows the OSM path "Rush Trail" for 89% of its length, and Rush's family has the section "Rush - Limelight"
- **THEN** the paths file holds only the Rush Trail path

#### Scenario: A short spur
- **WHEN** Draper's 109 m "Red Rock Access Path" follows the OSM path "Red Rock Trail" for 72% of its length, about 78 m
- **THEN** the paths file holds both paths, since under 150 m follows

#### Scenario: A parallel trail
- **WHEN** Draper's "Creek View Foot Path" follows the OSM path "Creek View Trail" for 50% of its length
- **THEN** the paths file holds both paths

#### Scenario: A spelling variant
- **WHEN** Draper's "Sadler Trail" follows the OSM path "Saddler Trail"
- **THEN** their names don't agree, and only the 90% rule can fold them

### Requirement: An absorbed agency trail's candidates join its section
When an agency trail path is written only as an OSM path, each kept candidate of the agency path's family SHALL be listed where the agency path's name agrees:
- **The OSM path's own name:** on the path outside any section.
- **Otherwise, a section's name:** in the first such section, in the order the path lists its sections.
- **Neither:** outside any section.

A candidate SHALL be in at most one section. A section holding only absorbed candidates SHALL be listed like any other.

#### Scenario: Limelight into Rush
- **WHEN** Draper's Limelight Trail is folded into Rush Trail, and the extract keeps "Limelight (uphill)", "Limelight (downhill)" and its spans
- **THEN** Rush Trail's "Limelight" section holds their ids beside the OSM "Rush - Limelight" candidates

#### Scenario: Rush into Rush
- **WHEN** Draper's Rush Trail is folded into the OSM Rush Trail
- **THEN** its candidates, such as "Rush: Gas Line (Bike Trail) → Canyon Hollow", are in no section of the path
