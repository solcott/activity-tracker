# segment-paths Specification

## Purpose

Trails and roads as public paths that segments lie on, so athletes find a place by its trail or road and then choose among the segments along it.

## Requirements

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

### Requirement: A labelled path is served to no one
A path that carries `!takedown`, or whose author's account carries it or isn't active (`moderation/labels`), SHALL be served to no viewer, signed out or not, the importer included: `getPath` and `getPathConditions` SHALL answer `NotFound`, `getPaths`, path search and browse SHALL leave it out, no segment SHALL list it among its paths, and its photo and its sections' photos SHALL NOT be redirected. All of these SHALL apply one served-to-all rule.

#### Scenario: Taken-down trail
- **WHEN** the labeler labels the "Oak Vista Trail" path `!takedown`
- **THEN** its Trail page answers not found, it leaves every list and search, and its photo isn't served

### Requirement: A path isn't bound by segment lengths
A path SHALL be indexed whatever its length, as long as each line piece holds at least two positions and the pieces together stay within the record's limits. A path whose kind the AppView doesn't know, or with a blank name, SHALL NOT be indexed.

#### Scenario: Long trail
- **WHEN** the importer publishes a 440 km trail as four line pieces
- **THEN** the AppView indexes it as one path

#### Scenario: Unknown kind
- **WHEN** a path's kind is `river`
- **THEN** the AppView doesn't index it

### Requirement: A segment lies on a path when much of it follows the path

A live run segment SHALL lie on a path when the stretches of its line that follow the path, within the corridor duplicates use, add up to at least a quarter of its length or 1 km, whichever is shorter.

A stretch SHALL count only for the paths nearest it, within 5 m of the nearest. Direction SHALL NOT matter. A segment MAY lie on several paths. Lifts SHALL lie on none.

#### Scenario: Stretch of a trail
- **WHEN** a 1.2 km segment follows Ann's for its whole length
- **THEN** it lies on Ann's

#### Scenario: Two trails combined
- **WHEN** an athlete's 4 km segment follows Ann's for 1.5 km and then Hogback for 2.5 km
- **THEN** it lies on both Ann's and Hogback

#### Scenario: Clip at a junction
- **WHEN** a 3 km road segment follows a crossing trail for 40 m
- **THEN** it doesn't lie on that trail

#### Scenario: Parallel trail
- **WHEN** a segment follows Hog Hollow Road, which runs 20 m from Achtung Baby for a kilometre
- **THEN** it lies on Hog Hollow Road and not on Achtung Baby

#### Scenario: Shared tread
- **WHEN** two trails follow the same ways for a stretch and a segment follows that stretch
- **THEN** it lies on both

#### Scenario: Reverse direction
- **WHEN** a westbound segment follows a path drawn eastbound
- **THEN** it lies on the path

#### Scenario: Athlete's segment along part of a trail
- **WHEN** an athlete's 5 km segment follows Clarks for 2 km
- **THEN** it lies on Clarks

### Requirement: An imported segment lies only on the paths it nearly all follows

A segment in the segment importer's repo SHALL lie on a path only when the stretches of its line that follow the path add up to at least 90% of its length, so an imported segment is listed on the trail it was cut from and on trails sharing its tread, not on trails it only crosses or runs along for part of its length. The exceptions are a path that names the segment (see "An imported segment lies on the imported path that names it") and a path that names its features (see "An imported segment lies on the imported path that names its features").

#### Scenario: Imported segment along part of another trail
- **WHEN** the importer's 5 km Bonneville Shoreline segment follows Clarks for 2 km
- **THEN** it lies on Bonneville Shoreline and not on Clarks

### Requirement: A segment lies only on paths open to its sport
When a path names the sport groups it is open to, a segment of any other sport group SHALL NOT lie on it, nor count when choosing the nearest path.

#### Scenario: Foot path
- **WHEN** a ride segment runs beside Hoof N Boot Path, open to run and hike only
- **THEN** it doesn't lie on Hoof N Boot Path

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

### Requirement: Paths don't change what a segment is
Lying on a path SHALL NOT change a segment's status, duplicate checks, efforts, leaderboards, Mayors, names, matching or segment group.

#### Scenario: Segment on two paths
- **WHEN** a segment lies on two paths
- **THEN** it keeps one leaderboard and one status

### Requirement: Segment views carry their paths
Every segment view the AppView serves SHALL list the URIs of the paths the segment lies on, empty when it lies on none.

#### Scenario: Combined segment
- **WHEN** a viewer gets a segment that lies on Ann's and Hogback
- **THEN** its view lists both paths

### Requirement: A path's view says what it covers for the viewer
A path view SHALL carry the path's URI, name, kind, length, line pieces, source, licence, attribution, its other credits (a path credits pieces from other sources) and trail attributes, as `segments/trail-attributes` serves them. Counting only the segments on it that the viewer could get from a segment search, it SHALL also carry: their sport groups in the app's order, how many segment groups they form, and, for each sport group whose segments on it are all served one-way and that isn't alpine, the way it goes.

#### Scenario: Multi-use trail
- **WHEN** a viewer gets the view of Ann's, which holds ride, run and hike segments in 3 segment groups
- **THEN** it reads Ride, Run, Hike and 3 segment groups

#### Scenario: Proposed segment someone else made
- **WHEN** a path's only segment is proposed by someone else and the viewer has no effort on it
- **THEN** the view lists no sport groups and no segment groups

#### Scenario: One-way downhill trail
- **WHEN** a viewer gets the view of Rush, whose 21 ride segments are all one-way and served with `climb: "downhill"`
- **THEN** it says ride goes one way only, downhill

#### Scenario: One-way for one sport only
- **WHEN** Clarks holds one-way ride segments and two-way run and hike segments
- **THEN** its view says ride goes one way only and says nothing about run or hike

#### Scenario: Path view with attributes
- **WHEN** a viewer gets the view of a path whose record's `trail` holds `surfaces` of 100% `gravel`
- **THEN** the view carries that surface

#### Scenario: Path view with another source's pieces
- **WHEN** a viewer gets the view of Beck Hollow Trail, an OSM path whose third piece is credited to the Forest Service
- **THEN** the view credits OpenStreetMap as its source and lists the Forest Service's credit for piece 3 in its credits

### Requirement: A path can be looked up with its segments
`feed.getPath` SHALL return a path's view, every segment on it that the viewer could get from a segment search, as segment views, and the path's sections that hold any of those segments. It SHALL answer `NotFound` for a path that isn't indexed. `feed.getPaths` SHALL return the views of up to 25 given paths, leaving out those not indexed.

#### Scenario: Opening a path
- **WHEN** a viewer gets Ann's, which holds its whole-trail segments and two stretches, each for three sports both ways
- **THEN** the AppView returns Ann's and its 18 segment views

#### Scenario: Unknown path
- **WHEN** a viewer gets a path URI the AppView hasn't indexed
- **THEN** it answers `NotFound`

### Requirement: Paths and loose segments can be found by name
`feed.searchPathNames` SHALL list, a page at a time, the paths with a segment the viewer could get from a segment search whose name or whose segments' current names contain the query, ignoring case. It SHALL also list the segment groups whose matching segments lie on no path.

#### Scenario: Trail by its name
- **WHEN** a viewer searches "ann" and Ann's has segments the viewer may see
- **THEN** Ann's is listed once, as a path

#### Scenario: Renamed stretch
- **WHEN** a segment on Hogback has adopted the name "Wiggly Woods"
- **THEN** a search for "wiggly" lists Hogback

#### Scenario: Road segment on no path
- **WHEN** a viewer searches "sprint" and an athlete's "Pine St sprint" lies on no path
- **THEN** its segment group is listed as an item of its own

#### Scenario: Path with no visible segments
- **WHEN** a path's name matches but none of its segments may be seen by the viewer
- **THEN** it isn't listed

### Requirement: Path name results are ranked and paged as items
`feed.searchPathNames` SHALL rank each item by its best match among the path's name and its segments' names: the whole name, then a name starting with the query, then a word starting with it, then the rest. Within a rank, nearest first to a given centre, else by name. The limit and cursor SHALL count items, and following them SHALL return each item once.

#### Scenario: Prefix first
- **WHEN** a viewer searches "hog" and the paths "Hogback" and "Big Hog Loop" match
- **THEN** "Hogback" comes before "Big Hog Loop"

#### Scenario: Paging
- **WHEN** a viewer searches with a limit of 2 and five items match
- **THEN** following the cursors returns all five, each once

### Requirement: Path name search can be limited to an area and a sport group
`feed.searchPathNames` SHALL take an optional bounding box, listing only items with a matching segment whose line crosses it, under the same 1 degree limit as `feed.searchSegments`, and an optional sport group, counting only segments of that group.

#### Scenario: Sport group
- **WHEN** a viewer searches "ann" for `run` and Ann's has only ride segments
- **THEN** Ann's isn't listed

#### Scenario: Box too large
- **WHEN** a viewer searches in a box 3 degrees wide
- **THEN** the AppView answers `InvalidRequest`

### Requirement: The importer learns the segments in an area
`importer.getSegmentLines` SHALL return, a page at a time, the URI, sport group and line of each live, public run segment crossing a box of at most 1 degree. Only the segment importer's account SHALL call it.

#### Scenario: Athlete road segment
- **WHEN** the importer asks for a box holding an athlete's segment on a street
- **THEN** the segment is returned with its line and sport group

#### Scenario: Another caller
- **WHEN** an athlete calls `importer.getSegmentLines`
- **THEN** the AppView refuses the call

### Requirement: A one-way sport group's way on a path is its longest segment's
A path's way for a one-way sport group SHALL be its longest such segment's direction (`segments/segment-direction`): its served climb, else its served elevation's climb, else its compass heading or turn.

#### Scenario: Trail with no climb data
- **WHEN** a path's one-way ride segments have no served climb or elevation, and the longest heads mostly west
- **THEN** its view says ride goes one way only, westbound

### Requirement: A path names its sections' segments
A path's sections SHALL each hold a name and the record keys of `feed.segment` records in the segment importer's repo. A section SHALL name only that repo's segments, and a record key that names no indexed segment SHALL be ignored. The AppView SHALL replace a path's sections whenever the path is indexed again, and drop them with the path. A record without sections SHALL have none.

#### Scenario: Branch of a sectioned trail
- **WHEN** the importer publishes Rush Trail with a section "Through the Trees Trail" naming four of its segments' record keys
- **THEN** the AppView holds that section for Rush Trail with those four segments

#### Scenario: Sections refreshed
- **WHEN** the importer rewrites Rush Trail with one key moved from Through the Trees Trail to Exit Stage Left
- **THEN** the AppView holds the key only in Exit Stage Left

### Requirement: A path's sections are served for what the viewer sees
In `feed.getPath`, each section SHALL hold its name and the URIs of its segments among those returned, in the order the path record lists its sections. A section holding none of the returned segments SHALL be left out. A segment SHALL be in at most one section of a path, the first that names it. Segment views SHALL be unchanged.

#### Scenario: Archived member
- **WHEN** a section names three segments, and one of them is archived
- **THEN** the section is returned with the other two URIs

#### Scenario: Nothing visible in a section
- **WHEN** none of a section's segments is returned to the viewer
- **THEN** the section isn't returned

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

### Requirement: An imported segment's other paths
A segment in the segment importer's repo SHALL lie on its other paths by the 90% rule. Which paths it lies on SHALL be recomputed whenever the segment or the path is indexed, as path membership is.

#### Scenario: A segment with no features
- **WHEN** an imported OSM segment names no features and follows a path for 89% of its length
- **THEN** it doesn't lie on that path

### Requirement: A path credits pieces from other sources
A `feed.path` record MAY hold credits: each naming one or more of its line pieces by their position in its lines, counted from 0, with the source, licence and optional attribution of those pieces' data. A piece no credit names SHALL be credited to the record's own source, licence and attribution, so a record with no credits reads as before. The AppView SHALL index a path's credits with it, keeping only credits whose pieces are all positions in its lines and that name no piece another credit already names, and dropping any other credit alone, never the path. It SHALL replace them when the path is rewritten and drop them with it.

#### Scenario: Credits indexed
- **WHEN** the segment importer publishes a path of four pieces whose credits name piece 3 as the Forest Service's under its licence
- **THEN** the AppView indexes the path with that credit

#### Scenario: A credit naming a piece the path lacks
- **WHEN** a path of two pieces holds a credit naming piece 5
- **THEN** the AppView indexes the path without that credit

#### Scenario: Old record
- **WHEN** a path record holds no credits
- **THEN** every piece is credited to the record's own source, licence and attribution, as before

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
