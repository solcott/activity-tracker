## MODIFIED Requirements

### Requirement: A path is a public importer record
A `feed.path` record SHALL hold a name, a kind (`trail` or `road`), one or more line pieces as encoded polylines, a source, a licence, an optional attribution, optionally the sport groups it is open to, optionally its sections, optionally the record keys of its segments outside any section, optionally its trail attributes (`segments/trail-attributes`), and optionally the import regions whose files list it, which only the importer reads. The AppView SHALL index paths only from the segment importer's repo and ignore a path in any other repo or in any space.

#### Scenario: Importer's trail
- **WHEN** the segment importer publishes a `feed.path` of kind `trail` named "Long Trail"
- **THEN** the AppView indexes it

#### Scenario: Athlete's path
- **WHEN** an athlete publishes a `feed.path` in their own repo
- **THEN** the AppView doesn't index it

#### Scenario: Path with trail attributes
- **WHEN** the segment importer publishes a `feed.path` whose `trail` holds `lit: yes`
- **THEN** the AppView indexes it with that attribute

### Requirement: An imported segment lies only on the paths it nearly all follows

A segment in the segment importer's repo SHALL lie on a path only when the stretches of its line that follow the path add up to at least 90% of its length, so an imported segment is listed on the trail it was cut from and on trails sharing its tread, not on trails it only crosses or runs along for part of its length. The exceptions are a path that names the segment (see "An imported segment lies on the imported path that names it") and a path that names its features (see "An imported segment lies on the imported path that names its features").

#### Scenario: Imported segment along part of another trail
- **WHEN** the importer's 5 km Bonneville Shoreline segment follows Clarks for 2 km
- **THEN** it lies on Bonneville Shoreline and not on Clarks

### Requirement: Path membership follows segments and paths
When a segment is indexed, re-lined, deleted or changes status, and when a path is indexed, re-lined or deleted, the AppView SHALL work out again which paths each nearby segment lies on. When the segments a path names change, the AppView SHALL also work out again the paths of each segment it named before or names now. Segments indexed before paths existed SHALL be given their paths.

#### Scenario: New path
- **WHEN** the importer publishes a road path under three existing athlete segments
- **THEN** all three lie on it

#### Scenario: Segment re-lined
- **WHEN** a segment on Ann's is re-lined onto Hogback
- **THEN** it lies on Hogback and no longer on Ann's

#### Scenario: Path names a segment
- **WHEN** the importer rewrites Peacemaker Trail so that it names "Peacemaker: Hidden Meadows → Longview", which lay on no path
- **THEN** that segment lies on Peacemaker Trail

#### Scenario: Segment indexed after its path
- **WHEN** a path names a segment's record key before the segment is indexed, and the segment is then indexed
- **THEN** the segment lies on the path

### Requirement: An imported segment lies on the imported path that names its features
A segment in the segment importer's repo SHALL also lie on a path in that repo when all of these hold:
- the segment names at least one mapped feature (`features`);
- every feature it names is among the path's `features`, or among the `features` of another path near the segment that the segment follows for some stretch, whichever sport groups that other path is open to;
- at least one feature it names is among the path's `features`;
- the path is open to the segment's sport group;
- the segment follows the path as far as any segment must (a quarter of its length or 1 km, whichever is shorter).

#### Scenario: Cut from a folded trail
- **WHEN** the importer's "Rush: Gas Line (Bike Trail) ↔ Canyon Hollow" names `us-ut-draper:TC_41`, the Rush Trail path names `us-ut-draper:TC_41` among its features, and 89% of the segment lies within 5 m of Rush Trail's line
- **THEN** the segment lies on Rush Trail

#### Scenario: A feature the path only touches
- **WHEN** a path names a Draper feature that the segment's line follows for 100 m of its 2 km, along another path
- **THEN** the segment doesn't lie on that path by its features

#### Scenario: A rider's segment
- **WHEN** a rider's segment follows Rush Trail for 85% of its length
- **THEN** it lies on Rush Trail by the quarter-length rule, as before, and features don't apply to it

#### Scenario: Junction end along a neighbouring trail
- **WHEN** the importer's 600 m ride segment "Peacemaker: Hidden Meadows → Longview" names `us-ut-draper:TC_133`, `us-ut-ugrc:{efdcf39d…}` and `us-ut-ugrc:{c9b51423…}`, Peacemaker Trail names the first two, and the segment's first 120 m follow Hidden Meadows Foot Path, which names the third and is open to run and hike only, and its other 480 m follow Peacemaker Trail
- **THEN** the segment lies on Peacemaker Trail and not on Hidden Meadows Foot Path

#### Scenario: A feature no path it follows names
- **WHEN** an imported segment names a feature that neither the path nor any other path it follows names
- **THEN** it doesn't lie on the path by its features

## ADDED Requirements

### Requirement: A path names its segments outside sections
A path's `segments` SHALL hold record keys of `feed.segment` records in the segment importer's repo that lie on it outside any section. A record key naming no indexed segment SHALL be ignored until such a segment is indexed. The AppView SHALL replace a path's named segments whenever the path is indexed again, and drop them with the path. A record without `segments` SHALL name no segments outside sections.

#### Scenario: Unsectioned members
- **WHEN** the importer publishes Peacemaker Trail with `segments` holding the record keys of its six Hidden Meadows ↔ Longview segments
- **THEN** the AppView holds those six as named by Peacemaker Trail

#### Scenario: Named segments refreshed
- **WHEN** the importer rewrites Peacemaker Trail without one of those keys
- **THEN** the AppView no longer holds that segment as named by Peacemaker Trail

### Requirement: An imported segment lies on the imported path that names it
A segment in the segment importer's repo SHALL lie on a path in that repo that names it, in a section or in `segments`, when the path is open to the segment's sport group and the segment follows the path as far as any segment must (a quarter of its length or 1 km, whichever is shorter), counting only the stretches nearest the path.

#### Scenario: Cut from an agency trail folded into an OSM path
- **WHEN** Peacemaker Trail names the 600 m "Peacemaker: Hidden Meadows → Longview", whose last 480 m follow it
- **THEN** the segment lies on Peacemaker Trail

#### Scenario: Named but far away
- **WHEN** a path names a segment that follows it for 40 m of its 2 km
- **THEN** the segment doesn't lie on that path

#### Scenario: Named but closed to its sport
- **WHEN** Hidden Meadows Foot Path, open to run and hike only, names a ride segment
- **THEN** the ride segment doesn't lie on it

#### Scenario: Named in a section
- **WHEN** Rush Trail's section "Through the Trees Trail" names a segment that follows Rush Trail for 70% of its length
- **THEN** the segment lies on Rush Trail and is served in that section

### Requirement: Imported segments are repathed once under the new rules
When the AppView first runs with the rules for named segments and excused features, it SHALL work out once again which paths each live segment in the importer's repo lies on.

#### Scenario: Existing loose segment
- **WHEN** an AppView holding "Peacemaker: Hidden Meadows → Longview" on no path is upgraded
- **THEN** after the one-off repath the segment lies on Peacemaker Trail
