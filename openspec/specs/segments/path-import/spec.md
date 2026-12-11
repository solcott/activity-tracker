# path-import Specification

## Purpose

How the segment importer turns a region's trails and named roads into paths, and publishes only the paths that segments lie on.

## Requirements

### Requirement: Extract writes the region's trails as paths
`extract` SHALL also write a paths file holding one trail path for each trail family: trails of one name, or of one family of sections (the name before " - ", or a parent trail's family), whose ways touch or come within 250 m, across every sport group. It SHALL be named after the family and carry its source, licence, attribution and the sport groups its trails are open to.

#### Scenario: Multi-use trail
- **WHEN** a region holds Ann's as a ride, run and hike trail
- **THEN** the paths file holds one trail path named "Ann's"

#### Scenario: Sectioned trail
- **WHEN** a region holds "Rush Trail - 2112 Section" and "Rush Trail - Mystic Rhythms Section", and the parent trails "Rush Trail via Exit Stage Left Section" and "Rush Trail via Through the Trees Trail Section" through them
- **THEN** the paths file holds one trail path "Rush Trail" covering all of them

#### Scenario: A trail split at forks
- **WHEN** a trail's same-named ways fork, or short unnamed connectors break them, into several chains that touch or come within 250 m
- **THEN** the paths file holds one path for them

#### Scenario: Foot path
- **WHEN** a region holds Hoof N Boot Path, tagged for walking only
- **THEN** its path is open to run and hike only

#### Scenario: Agency trail
- **WHEN** a Forest Service trail is extracted
- **THEN** its path carries the agency's source, licence and attribution

### Requirement: An agency trail that OSM also maps gives one path
When at least 90% of an agency trail path's length follows a single OSM trail path, extract SHALL write only the OSM path. The OSM path SHALL keep its own name, id, source, licence and attribution, its line SHALL keep its own pieces and gain the agency path's stretches it doesn't follow (a path takes the stretches of the paths it stands for), and it SHALL be open to the sport groups of both paths. An agency path that no OSM path covers this way SHALL be written as before.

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

### Requirement: Long trails keep one path
A trail longer than the segment length limit SHALL still be one path, its line split into pieces that each fit a path record's line limit, and a trail family's ways SHALL appear in its pieces once.

#### Scenario: Long trail
- **WHEN** a region holds a 440 km trail
- **THEN** the paths file holds one path for it with several line pieces

### Requirement: Extract writes the region's named roads as paths
The paths file SHALL also hold a road path for each run of same-named, end-to-end OSM road ways that are open to bikes or to people on foot. Motorways, motorway links, and roads where both bikes and people on foot are forbidden SHALL be left out. No candidate SHALL be cut from a road.

#### Scenario: Street
- **WHEN** a region holds "Pine St" as four joined residential ways
- **THEN** the paths file holds one road path "Pine St", and no candidate follows it

#### Scenario: Motorway
- **WHEN** a region holds a named motorway
- **THEN** no path is written for it

### Requirement: Path ids are stable
A path's id SHALL be derived only from its kind, its name and the source features at its two ends, and SHALL be the record key it is published under. Extracting the same data twice SHALL give the same ids, and an edit elsewhere in the region SHALL NOT change one.

#### Scenario: Re-extract unchanged
- **WHEN** an operator extracts a newer extract in which only other trails changed
- **THEN** every unchanged path keeps its id

### Requirement: Only paths that segments lie on are published
`publish-paths` SHALL ask the AppView for the region's live segments. It SHALL publish each path from the paths file that one of them lies on, by the AppView's test among the file's paths, unless it is already published. It SHALL report how many paths it published and how many segments lie on none.

#### Scenario: New trail segments
- **WHEN** the region's import has just published segments of Ann's, and Ann's has no path yet
- **THEN** `publish-paths` publishes Ann's path

#### Scenario: Road with an athlete's segment
- **WHEN** an athlete has made a segment along Pine St, and no other segment lies on any other street
- **THEN** only Pine St's road path is published from the region's roads

#### Scenario: Nothing new
- **WHEN** every path the region's segments lie on is already published
- **THEN** `publish-paths` publishes nothing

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

### Requirement: A published path names its import regions
`publish-paths` SHALL name on each path the import regions whose files list it (`regions`): a held path the region's file lists gains the region, one the region listed that its file no longer holds loses it, and a path is deleted only once no region lists it, never for lying inside another region's area. A path whose record names no regions is never deleted.

#### Scenario: Paths merged
- **WHEN** a newer extract makes one "Rush Trail" path where an older one made ten
- **THEN** the ten older paths are deleted

#### Scenario: Neighbouring region
- **WHEN** us-vermont's paths are published after us-new-hampshire's, and a New Hampshire trail lies inside Vermont's bounding box
- **THEN** the New Hampshire trail stays published

#### Scenario: Border trail
- **WHEN** a trail listed by both us-vermont's and us-new-hampshire's files leaves Vermont's file
- **THEN** its path stays published, naming only us-new-hampshire

### Requirement: The import script publishes paths last
`scripts/segment-import.sh` SHALL run `publish-paths` after publishing and refining a region's segments, writing as the other importer commands do.

#### Scenario: Region import
- **WHEN** an operator runs `scripts/segment-import.sh us-vermont`
- **THEN** the run ends by publishing the paths its segments, and athletes' segments there, lie on

### Requirement: A trail path lists its family's sections
Each trail path in the paths file SHALL list the sections of its family that hold at least one of the extract's kept candidates (after duplicates are dropped) whose ways are on the path. Each section SHALL be named as candidates name it (`segments/trail-candidates`) and hold those candidates' ids. Sections SHALL be ordered by name and their ids sorted. A path with no such candidates SHALL list no sections.

#### Scenario: Rush Trail
- **WHEN** the extract keeps "Rush › Through the Trees Trail", its own spans and "Rush - Through the Trees Trail" in every sport group they're open to
- **THEN** the Rush Trail path lists a section "Through the Trees Trail" holding all their ids

#### Scenario: Duplicate dropped
- **WHEN** a section trail's whole candidate duplicates a parent trail's span and is dropped
- **THEN** only the span's id is listed in the section

#### Scenario: Plain trail
- **WHEN** a trail of one name with no sections is extracted
- **THEN** its path lists no sections

### Requirement: Published sections name only published segments
`publish-paths` SHALL write on each path record only the sections that hold the ids of the importer's published segments, listing only those ids, and SHALL leave out sections with no published segment. It SHALL likewise write in the path's `segments` only the ids of published segments, and leave `segments` out when none is published.

#### Scenario: Unridden branch
- **WHEN** none of the Limelight section's candidates has been published
- **THEN** the published Rush Trail names no Limelight section

#### Scenario: Unpublished member outside sections
- **WHEN** Peacemaker Trail lists two candidates outside any section and only one of them is published
- **THEN** the published Peacemaker Trail's `segments` holds only the published one's id

### Requirement: A path holds its trail attributes
Each path in the paths file SHALL hold its trail attributes when any are known, combined over every way or feature of the path across all its sport groups, by the rules of `segments/trail-attributes`. When a path's line is split into pieces, its attributes SHALL cover the whole path. A road path SHALL hold attributes too. A path `publish-paths` publishes SHALL hold its file entry's attributes in `trail` when it has any.

#### Scenario: Trail path attributes
- **WHEN** extract writes the trail path "Long Trail", whose ways are tagged `sac_scale=mountain_hiking` along 60% of it and `hiking` along the rest
- **THEN** its entry holds `sacScale: mountain_hiking`

### Requirement: An OSM path in place of an agency path combines their attributes
A path that `extract` keeps as an OSM path in place of an agency path that follows it SHALL hold attributes combined from both, by the precedence of `segments/trail-attributes`.

#### Scenario: OSM path filled in from agency
- **WHEN** extract keeps an OSM path that has no trail class in place of a Forest Service path of trail class 3 that follows it
- **THEN** the OSM path's entry holds trail class 3

#### Scenario: Land manager's dog rule over OSM's
- **WHEN** extract keeps the OSM path "Oak Vista Trail", tagged `dog=yes`, in place of the Draper City path of the same trail, whose dog rule is on leash
- **THEN** the OSM path's entry holds `dog: leashed`, with `local` as its source

### Requirement: The paths file names its format version
The paths file header SHALL name a format version newer than any without trail attributes, and `publish-paths` SHALL refuse any other version.

#### Scenario: Older paths file refused
- **WHEN** `publish-paths` is given a paths file written before paths held trail attributes
- **THEN** it refuses the file, naming its version and the version it reads

### Requirement: An agency path covered by an earlier dataset's path is dropped
When at least 90% of an agency trail path's length follows a single agency trail path from a dataset its region preset lists earlier, and no OSM path covers it, extract SHALL write only the earlier dataset's path, open to the sport groups of both.

#### Scenario: Draper and UGRC map the same trail
- **WHEN** `us-utah` lists `us-ut-draper` before `us-ut-ugrc`, both map the Sadler Trail along the same line, and OSM doesn't
- **THEN** the paths file holds only Draper's "Sadler Trail" path, crediting Draper City GIS Division

#### Scenario: UGRC opens a group Draper doesn't
- **WHEN** Draper's path is open to `run` and `hike`, and UGRC's along it to `ride`, `run` and `hike`
- **THEN** Draper's path is open to `ride`, `run` and `hike`

### Requirement: Paths carry their mapped features
Each path in the paths file SHALL list the mapped dataset features its line lies along, as candidates do, including those of an agency path it absorbs, at most 256. `publish-paths` SHALL write them as the path's `features` and refresh them as it refreshes its other fields.

#### Scenario: OSM path absorbs a Draper trail
- **WHEN** the OSM path "Oak Vista Trail" covers Draper's Oak Vista Trail, so only the OSM path is written
- **THEN** the OSM path lists `us-ut-draper:TC_7`

#### Scenario: Features refreshed
- **WHEN** a newer paths file lists a published path's features where its record has none
- **THEN** the path is rewritten under the same key with those `features`

### Requirement: An agency trail OSM maps under an agreeing name gives one path
Extract SHALL also write only the OSM trail path in place of an agency trail path when all of these hold:
- their names agree;
- at least 60% of the agency path's length follows that OSM path, by the same test as the 90% rule;
- the stretches that follow it add up to at least 150 m.

The OSM path SHALL be kept and opened as under the 90% rule.

#### Scenario: Same trail, same name
- **WHEN** Draper's "Spring Hollow Trail" follows the OSM path "Spring Hollow Trail" for 88% of its 1.9 km
- **THEN** the paths file holds only the OSM path, open to the sport groups of both

#### Scenario: A short spur
- **WHEN** Draper's 109 m "Red Rock Access Path" follows the OSM path "Red Rock Trail" for 72% of its length, about 78 m
- **THEN** the paths file holds both paths, since under 150 m follows

#### Scenario: A parallel trail
- **WHEN** Draper's "Creek View Foot Path" follows the OSM path "Creek View Trail" for 50% of its length
- **THEN** the paths file holds both paths

### Requirement: When trail names agree
Names SHALL agree when, after both are normalised, every word of the shorter is among the words of the longer, and the shorter keeps at least one word. Normalising SHALL:
- lowercase the name and remove diacritics and apostrophes;
- drop text in brackets;
- turn other punctuation and hyphens into spaces;
- drop each generic word of the region's language (`segments/trail-candidates`), wherever it stands.

#### Scenario: A longer name
- **WHEN** Draper's "Rattle Off" follows the OSM path "Rattle Off DH Trail" for 89% of its 199 m
- **THEN** the paths file holds only the OSM path

#### Scenario: Qualifiers and punctuation
- **WHEN** Draper's "Jacob's Ladder Trail Foot Path (Forest Service)" follows the OSM path "Jacobs Ladder Trail" for 77% of its length
- **THEN** the names agree and the paths file holds only the OSM path

#### Scenario: A spelling variant
- **WHEN** Draper's "Sadler Trail" follows the OSM path "Saddler Trail"
- **THEN** their names don't agree, and only the 90% rule can fold them

### Requirement: An agency trail's name is compared with sections
The agency path's name SHALL be compared with the OSM path's name and with the name of each section of the OSM path's family.

#### Scenario: Agreeing with a section
- **WHEN** Draper's "Limelight Trail" follows the OSM path "Rush Trail" for 89% of its length, and Rush's family has the section "Rush - Limelight"
- **THEN** the paths file holds only the Rush Trail path

### Requirement: Which OSM path takes an agency trail
When an OSM path covers the agency path by the 90% rule, it SHALL win. Among OSM paths that agree by name, the one the agency path follows furthest SHALL win. Extract SHALL print each fold made on names, with both paths' names, the share followed and its length in metres.

#### Scenario: A fold on names printed
- **WHEN** Draper's "Spring Hollow Trail" is folded into the OSM path "Spring Hollow Trail" on names, following 88% of its 1.9 km
- **THEN** extract prints both paths' names, 88% and the length followed in metres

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

### Requirement: A section takes the media of the trail folded into it
When an agency path is folded into an OSM path and its candidates join a section (an absorbed agency trail's candidates join its section), that section SHALL take the agency path's description and photo, each keeping the agency path's attribution and licence. When several do, the section SHALL take the first description and the first photo in the absorbed paths' id order. The paths file SHALL hold each section's media by section name, with the photo as its source URL.

#### Scenario: Limelight into Rush
- **WHEN** Draper's Limelight Trail, which has a description and a photo, is folded into Rush Trail's Limelight section
- **THEN** Rush Trail's Limelight section carries them credited to "Draper City GIS Division", and Rush Trail itself carries neither

### Requirement: An absorbed trail's media outside sections
An absorbed path whose name agrees with the OSM path's own name SHALL pass its media to the path, never to a section, and one whose name agrees with neither SHALL pass its media to neither.

#### Scenario: Another name by geometry
- **WHEN** Draper's Oak Hollow Trail is folded into Bonneville Shoreline Trail at 90% and no section's name agrees with it
- **THEN** neither the path nor any section carries Oak Hollow's description or photo

### Requirement: A path takes the stretches of the paths it stands for
When extract writes one path in place of an agency trail path, whichever rule folds it (90% of it following an OSM path, an agreeing name, or an earlier dataset's path), the path written SHALL gain as pieces of its line each stretch of the agency path that neither it nor any other path the paths file holds follows, by the same test as the fold, of at least 50 m. A stretch another path already follows SHALL stay that path's alone. A stretch SHALL run on to the nearest point of the path's line at each end where one is within the test's corridor, so it meets the line it continues. Where several agency paths are folded into one path, each SHALL be measured against the path's line with the stretches already taken, in the agency paths' id order, so no stretch is taken twice. The path's length SHALL include the new pieces.

Each new piece whose source, licence or attribution differs from the path's own SHALL be credited to the agency path's source, licence and attribution, in the path's credits. Pieces from one source SHALL share one credit.

A path record holds at most 64 pieces. Over that, the longest stretches SHALL be kept, and extract SHALL print the path's name.

#### Scenario: Name fold at 65%
- **WHEN** the Forest Service's "Beck Hollow" is folded into the OSM "Beck Hollow Trail" by name, with 65% of its 4.7 km followed and the rest in one stretch the OSM trail doesn't reach
- **THEN** Beck Hollow Trail's line holds its own pieces and that stretch, its length grows by the stretch's, and its credits name the stretch's piece with the Forest Service's source, licence and attribution

#### Scenario: Segments on the stretch
- **WHEN** a Forest Service candidate "Beck Hollow (uphill)" lies on that stretch
- **THEN** Beck Hollow Trail lists it as one of its segments, since it now lies on the path's line

#### Scenario: A stretch along another trail
- **WHEN** Draper's Peacemaker, folded into the OSM Peacemaker Trail, runs its last 120 m along the OSM path "Hidden Meadows Foot Path"
- **THEN** Peacemaker Trail doesn't gain those 120 m, which stay Hidden Meadows Foot Path's

#### Scenario: Fully followed
- **WHEN** an agency trail is folded into an OSM path that follows all of it but a 30 m stretch at one end
- **THEN** the OSM path's line and credits are unchanged

#### Scenario: Same source
- **WHEN** a UGRC trail is folded into Draper's path of the same name and a UGRC stretch is added, and both datasets credit the same source, licence and attribution
- **THEN** the stretch is a piece of Draper's path's line, and the path's credits don't list it

#### Scenario: Two agency trails folded into one path
- **WHEN** the Forest Service's and UGRC's lines of one trail are both folded into the OSM path, and both run along the same stretch the OSM path doesn't follow
- **THEN** the OSM path gains that stretch once, from the agency path whose id sorts first

#### Scenario: Too many pieces
- **WHEN** a long OSM path of 60 pieces would gain 9 stretches
- **THEN** it keeps its 60 pieces and the 4 longest stretches, and extract prints the path's name

### Requirement: Published paths carry their credits
`publish-paths` SHALL write a path's credits as its record's `credits`, leaving the field out when there are none, and SHALL rewrite a published path whose credits differ from the paths file's, as it does for its other fields.

#### Scenario: Credits refreshed
- **WHEN** a newer paths file gives a published path a stretch and a credit for it
- **THEN** the path is rewritten under the same key with its new line and `credits`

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
