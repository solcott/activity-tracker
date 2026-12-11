## MODIFIED Requirements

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

## ADDED Requirements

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
