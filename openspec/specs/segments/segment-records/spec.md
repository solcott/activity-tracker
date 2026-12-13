# segments/segment-records Specification

## Purpose

Defines what a segment is: a named, public stretch of route for one sport group. Covers the record that holds it, the rules a segment must meet to count, and how the AppView indexes segments and serves them by URI and by area.

## Requirements

### Requirement: A segment is a public record
A segment SHALL be a `feed.segment` record in its creator's repo, never in a space. It SHALL hold a name, a sport group, its line as an ordered list of positions from start to end, its source, and the licence of the data it came from. It MAY name the activity it was traced from, and MAY name who to credit for its data as an attribution of at most 100 graphemes.

#### Scenario: Segment from an athlete
- **WHEN** an athlete's repo holds a `feed.segment` with a name, the sport group `ride` and a line
- **THEN** the AppView indexes it as a ride segment created by that athlete

#### Scenario: Segment in a space ignored
- **WHEN** a `feed.segment` record appears in an athlete's tier or `self` space
- **THEN** the AppView indexes nothing from it

#### Scenario: Segment with an attribution
- **WHEN** the importer's repo holds a `feed.segment` with `source` `agency` and the attribution "National Park Service"
- **THEN** the AppView indexes it and serves the attribution in the segment's record

#### Scenario: Attribution out of bounds
- **WHEN** a `feed.segment` has a blank attribution, or one over 100 graphemes
- **THEN** the AppView indexes the segment without it

### Requirement: A segment's sport group decides what can match it
Every segment SHALL have exactly one sport group, one of the known values of `feed.defs#segmentSport`. Each activity type SHALL map to at most one sport group, and an activity type without one SHALL never match a segment. E-bike rides SHALL map to `ride` and be marked as e-bike. Lift-served skiing (a `ski` activity that isn't backcountry or indoor) and snowboarding SHALL map to `alpine`. Backcountry skiing SHALL map to `ski`. Cross-country skiing SHALL map to `nordic`.

#### Scenario: Trail run on a run segment
- **WHEN** an athlete's trail run passes a `run` segment
- **THEN** it can match the segment

#### Scenario: Ride on a run segment
- **WHEN** an athlete's road ride passes a `run` segment
- **THEN** it never matches the segment

#### Scenario: Skate ski on a nordic loop
- **WHEN** an athlete's cross-country ski passes a `nordic` segment
- **THEN** it can match the segment, and never a `ski` segment it also passes

#### Scenario: Indoor activity
- **WHEN** an activity type is indoor, such as a treadmill run or an indoor ride
- **THEN** it has no sport group and matches no segment

#### Scenario: E-bike ride
- **WHEN** an athlete's e-mountain-bike ride passes a `ride` segment
- **THEN** it can match the segment, and its effort is marked as e-bike

#### Scenario: Resort ski day
- **WHEN** an athlete's resort ski day or snowboard day passes an `alpine` segment
- **THEN** it can match the segment

#### Scenario: Backcountry ski on a piste
- **WHEN** an athlete's backcountry ski tour passes an `alpine` segment
- **THEN** it never matches the segment, and can match `ski` segments

### Requirement: Only valid segments are indexed
The AppView SHALL index a segment only if its line has at least two positions, its length along the line is at least its minimum (50 m for a `track`; otherwise 500 m for `ride` and 200 m for every other group) and at most 50 km, its name is non-empty after trimming, and its sport group and kind are known. A `track`'s line SHALL also end within 25 m of where it starts. It SHALL drop any other segment record, and SHALL compute a segment's length itself rather than trust a length the record states.

#### Scenario: Too short
- **WHEN** an athlete writes a `feed.segment` whose line is 150 m long
- **THEN** the AppView doesn't index it

#### Scenario: Ride under its minimum
- **WHEN** an athlete writes a `ride` segment whose line is 350 m long
- **THEN** the AppView doesn't index it, though a `run` segment of that length would be

#### Scenario: Unknown sport group
- **WHEN** a `feed.segment` names the sport group `skydive`
- **THEN** the AppView doesn't index it

#### Scenario: Unknown kind
- **WHEN** a `feed.segment` names the kind `tunnel`
- **THEN** the AppView doesn't index it

#### Scenario: Short pump track
- **WHEN** the importer publishes a 120 m `ride` segment of kind `track`
- **THEN** the AppView indexes it

#### Scenario: Track that doesn't close
- **WHEN** the importer publishes a `track` whose line ends 300 m from its start
- **THEN** the AppView doesn't index it

### Requirement: Editing or deleting a segment updates it everywhere
Re-writing a segment record SHALL replace its indexed version. Deleting it SHALL remove the segment, its efforts, proposals, votes and name history, except what a handoff keeps (`segments/segment-handoffs`), but SHALL keep its pins (`segments/segment-pins`), which apply again when its URI is indexed again. Changing its line or sport group SHALL recompute its efforts. A new name SHALL change only its original name (`segments/segment-names`).

#### Scenario: Segment deleted
- **WHEN** a segment's creator deletes its record
- **THEN** the AppView serves neither the segment nor any effort on it, nor any of its name proposals or history

#### Scenario: Active segment deleted
- **WHEN** the creator of an active segment with an adopted name deletes its record
- **THEN** the AppView serves neither it nor its efforts, and holds a handoff with its line, names and history until the importer republishes it

#### Scenario: Line changed
- **WHEN** a segment's creator moves its end further along the trail
- **THEN** its efforts are recomputed, and passes that no longer reach the new end lose their efforts

#### Scenario: Renamed after a community name
- **WHEN** a segment's current name is an adopted "Wiggly Woods" and its creator renames the record
- **THEN** its original name changes and its current name stays "Wiggly Woods"

#### Scenario: Pinned segment deleted and written again
- **WHEN** a segment pinned `archived` is deleted and its record is later written again under the same URI
- **THEN** the AppView indexes it as `archived`

### Requirement: A segment can be looked up by URI
`feed.getSegment` SHALL return a segment's view by its URI, whatever its status: its creator, current and original names, sport group, line, length, source, licence and status, and for a duplicate the segment it duplicates. It SHALL include its name history and open name proposals. For a signed-in viewer it SHALL also give the viewer's own fastest effort on it, if they have one, whether they may propose a name or vote, and their own votes. A URI not indexed or handed off SHALL be `NotFound`.

#### Scenario: Viewer has efforts
- **WHEN** a signed-in athlete with three efforts on a segment opens it
- **THEN** the view includes their fastest effort

#### Scenario: Duplicate
- **WHEN** a viewer asks for a segment marked `duplicate`
- **THEN** the view has the status `duplicate` and the URI of the segment it duplicates

#### Scenario: Unknown segment
- **WHEN** a viewer asks for a segment URI the AppView hasn't indexed
- **THEN** the AppView answers `NotFound`

#### Scenario: Handed-off segment
- **WHEN** a viewer asks for the URI of a deleted segment the importer has republished
- **THEN** the view is the republished segment's, under its own URI

#### Scenario: Renamed segment
- **WHEN** a viewer asks for a segment whose adopted name is "Wiggly Woods" and whose record is named "Trail 214 Connector"
- **THEN** the view's name is "Wiggly Woods", its original name is "Trail 214 Connector", and its history lists the adoption

### Requirement: Segments can be found by area
`feed.searchSegments` SHALL return the indexed segments whose line passes through a bounding box, optionally only those of one sport group, at most 100 per page with a cursor. It SHALL return `active` segments to every viewer, and a `proposed` segment only to its creator and to athletes who have an effort on it. It SHALL never return `duplicate` or `archived` segments. A bounding box wider than 1 degree on either side SHALL be refused as `InvalidRequest`.

#### Scenario: Map area
- **WHEN** a viewer searches a 5 km box around a trail centre for `ride` segments
- **THEN** they get the active ride segments whose lines cross that box and no run segments

#### Scenario: Proposed segment
- **WHEN** a proposed segment lies in the box
- **THEN** its creator and athletes with an effort on it get it, and other viewers don't

#### Scenario: Box too large
- **WHEN** a viewer searches a box 3 degrees wide
- **THEN** the AppView answers `InvalidRequest`

### Requirement: A segment search does bounded work
One `feed.searchSegments` request SHALL examine at most a fixed number of segments, whoever asks and however many lie near the box. A page MAY hold fewer segments than asked for, or none, with a cursor that continues the search. Only a page without a cursor SHALL end the search, and following the cursors SHALL return every matching segment exactly once.

#### Scenario: Many segments near the box but not through it
- **WHEN** more segments than one request examines have a bounding box overlapping the search box but a line that misses it, and one segment indexed after them crosses the box
- **THEN** the first response has no segments and a cursor, and following the cursors returns the crossing segment and then a page without a cursor

### Requirement: Segments for local testing come from a seed script
A development script SHALL write a `feed.segment` to a local test account's repo from a GPX file or a start and end along a sample route, with a name and sport group, so segments can be set up for local testing without the app.

#### Scenario: Seeding a segment
- **WHEN** a developer runs the seed script with `alice`, a sample GPX file and the sport group `run`
- **THEN** `alice.test`'s repo holds a `feed.segment` with that line, and the AppView indexes it

### Requirement: Every segment has a status
The AppView SHALL give each indexed segment one status: `proposed`, `active`, `duplicate` or `archived`. It SHALL derive the status and never read it from the record, unless an operator pinned it (`segments/segment-pins`): then the pinned status SHALL be its status. A new segment SHALL start `proposed`, except the segment importer's (see "The segment importer's segments start active"). It SHALL serve the status in every segment view, and for a `duplicate`, the URI of the segment it duplicates.

#### Scenario: New segment
- **WHEN** the AppView indexes a new segment from an athlete's repo that duplicates nothing
- **THEN** its view shows the status `proposed`

#### Scenario: Status in the record ignored
- **WHEN** a `feed.segment` record in an athlete's repo carries a field claiming it is `active`
- **THEN** the AppView ignores it and the segment starts `proposed`

#### Scenario: Pinned status
- **WHEN** an operator has pinned a proposed segment `active`
- **THEN** its view shows the status `active`

### Requirement: A proposed segment becomes active once ridden
A `proposed` segment without a status pin SHALL become `active` once efforts on it come from at least a configured number of distinct athletes, 3 by default, its creator included. Efforts of every visibility SHALL count, but only the status SHALL be served, never who counted. An `active` segment SHALL stay `active` when efforts are later removed.

#### Scenario: Third athlete
- **WHEN** a proposed segment has efforts from its creator and one other athlete, and a third athlete's run matches it
- **THEN** the segment becomes `active`

#### Scenario: Private efforts count
- **WHEN** the third athlete's effort is on an Only me activity
- **THEN** the segment still becomes `active`, and no one else learns whose effort counted

#### Scenario: Athletes leave
- **WHEN** an active segment's athletes later turn matching off and their efforts are removed
- **THEN** the segment stays `active`

### Requirement: Unridden segments are archived
A segment without a status pin still `proposed` 180 days after the AppView first indexed it SHALL become `archived`. An archived segment, whether archived this way or pinned `archived`, SHALL keep its existing efforts and SHALL be served by URI, but SHALL get no new efforts and SHALL NOT appear in search.

#### Scenario: Never ridden
- **WHEN** a segment created 181 days ago has efforts from only its creator
- **THEN** it becomes `archived` and stops appearing in search

#### Scenario: Pinned active, never ridden
- **WHEN** a segment created 181 days ago with efforts from only its creator is pinned `active`
- **THEN** it stays `active`

### Requirement: Duplicates are detected on indexing
On indexing a new or changed segment, the AppView SHALL mark it `duplicate` of the earliest-indexed `proposed` or `active` segment of its sport group and kind whose line it duplicates, and not match it. One line SHALL duplicate another when they run the same direction, their lengths differ by at most 20%, and they're never more than 30 m apart from start to end. A status pin in effect SHALL keep its status. Its efforts SHALL still be recomputed, and unpinning SHALL start from what was derived.

#### Scenario: Same climb written straight to a PDS
- **WHEN** a client writes a ride segment over an existing ride segment's climb, with endpoints 10 m off
- **THEN** the AppView marks the new one `duplicate` of the existing one, and it gets no efforts

#### Scenario: Opposite direction
- **WHEN** a segment covers an existing segment's climb as a descent
- **THEN** it isn't a duplicate

#### Scenario: Different sport group
- **WHEN** a run segment follows an existing ride segment's line
- **THEN** it isn't a duplicate

#### Scenario: Longer stretch
- **WHEN** a segment covers an existing 1 km segment plus 2 km more of the trail
- **THEN** it isn't a duplicate

#### Scenario: Run beside a lift
- **WHEN** an `alpine` run follows an existing lift's line in the same direction
- **THEN** it isn't a duplicate

#### Scenario: Pinned segment re-lined onto another
- **WHEN** a segment pinned `active` is re-lined so it duplicates an earlier active segment
- **THEN** it stays `active` and its efforts are recomputed against its new line

### Requirement: Duplicates are re-checked when their original changes
When a segment that others duplicate is deleted, archived (by the status pass or by a pin), pinned `duplicate`, or changed so they no longer duplicate it, the AppView SHALL check each of those duplicates again, earliest-indexed first. One that duplicates nothing else SHALL become `proposed` and be matched against past segment tracks. Earliest-indexed SHALL mean first indexed, not last changed. A duplicate whose status is pinned SHALL NOT be re-checked while its pin applies.

#### Scenario: Original deleted
- **WHEN** the creator of a segment that one other segment duplicates deletes theirs
- **THEN** the other segment becomes `proposed`, and past activities that pass it get their efforts

#### Scenario: Original pinned archived
- **WHEN** an operator pins `archived` a segment that one other segment duplicates
- **THEN** the other segment becomes `proposed`, and past activities that pass it get their efforts

#### Scenario: Pinned duplicate kept
- **WHEN** segment A is pinned `duplicate` of B, and B is then pinned `archived`
- **THEN** A stays `duplicate` of B

### Requirement: Segment creation is limited per athlete
The AppView SHALL index at most 10 new segments per creator in any 24 hours and SHALL drop any further new segment from that creator in that window. Re-writing an already indexed segment SHALL NOT count. Segments from the account the AppView is configured to accept as the segment importer SHALL NOT be limited, and `feed.checkSegment` SHALL always report that account's allowance as the full 10.

#### Scenario: Eleventh segment
- **WHEN** an athlete's repo gains an eleventh new segment within 24 hours of their first
- **THEN** the AppView doesn't index it

#### Scenario: Renaming
- **WHEN** an athlete who created 10 segments today renames one
- **THEN** the AppView indexes the new name

#### Scenario: Importer publishes a region
- **WHEN** the segment importer's repo gains 200 new segments in an hour
- **THEN** the AppView indexes all 200

### Requirement: A proposed line can be checked before publishing
`feed.checkSegment` SHALL take a sport group and a line from a signed-in athlete and return every `proposed` or `active` segment the line would duplicate, by the same test as indexing, plus how many more new segments the athlete may create in the current 24 hours. A malformed line or an unknown sport group SHALL be refused as `InvalidRequest`. A viewer who isn't signed in SHALL be refused.

#### Scenario: Duplicate found
- **WHEN** an athlete checks a line over an existing segment's climb
- **THEN** the AppView returns that segment

#### Scenario: Nothing similar
- **WHEN** an athlete checks a line on a trail with no segments, having created 2 today
- **THEN** the AppView returns no segments and an allowance of 8

### Requirement: A segment's data source is credited where its line is drawn
Wherever the app draws a segment's line, it SHALL credit the data the line came from, by the record's `source`: an `osm` segment SHALL show "© OpenStreetMap contributors" linking to OpenStreetMap's copyright page, with its licence; an `agency` segment SHALL credit trail data from the agency its attribution names, or public agency trail data when it names none, and SHALL also name its licence when that is `CC-BY-4.0` or `ODC-By-1.0`.

#### Scenario: OpenStreetMap segment
- **WHEN** a viewer opens a segment whose record has `source` `osm` and `license` `ODbL-1.0`
- **THEN** the segment screen shows "© OpenStreetMap contributors" and the ODbL, and tapping the credit opens OpenStreetMap's copyright page

#### Scenario: Agency segment
- **WHEN** a viewer opens a segment whose record has `source` `agency` and the attribution "USDA Forest Service"
- **THEN** the segment screen credits trail data from the USDA Forest Service

#### Scenario: Agency segment without an attribution
- **WHEN** a viewer opens a segment whose record has `source` `agency` and no attribution
- **THEN** the segment screen credits public agency trail data

#### Scenario: Agency segment under an attribution licence
- **WHEN** a viewer opens a segment whose record has `source` `agency`, `license` `CC-BY-4.0` and the attribution "Draper City GIS Division"
- **THEN** the segment screen credits trail data from Draper City GIS Division under CC BY 4.0

### Requirement: Athlete and other segments are credited by creator or licence
Wherever the app draws a segment's line, an `athlete` segment SHALL show only its creator. Any other source than `osm`, `agency` or `athlete` SHALL show its licence identifier.

#### Scenario: Attribution on another source ignored
- **WHEN** a viewer opens an athlete's segment whose record has an attribution
- **THEN** the segment screen shows "By" and the creator's handle, and not the attribution

#### Scenario: Athlete segment
- **WHEN** a viewer opens a segment an athlete created from their ride
- **THEN** the segment screen shows "By" and the creator's handle, and no data credit

#### Scenario: Unknown source
- **WHEN** a viewer opens a segment whose record has `source` `survey` and `license` `CC-BY-4.0`
- **THEN** the segment screen shows `CC-BY-4.0` as the data's licence

### Requirement: Seeded segments can carry an import source
The development seed script SHALL be able to write a segment with `source` `osm` and `license` `ODbL-1.0`, or `source` `agency`, `license` `CC0-1.0` and the attribution "USDA Forest Service", instead of an athlete segment, so the credit can be tested without an importer.

#### Scenario: Seeding an OSM segment
- **WHEN** a developer runs the seed script for `alice` with a sample GPX file and the OSM source
- **THEN** `alice.test`'s repo holds a `feed.segment` with `source` `osm` and `license` `ODbL-1.0`, and its segment screen shows the OpenStreetMap credit

#### Scenario: Seeding an agency segment
- **WHEN** a developer runs the seed script for `alice` with a sample GPX file and the agency source
- **THEN** `alice.test`'s repo holds a `feed.segment` with `source` `agency` and the attribution "USDA Forest Service", and its segment screen credits the Forest Service

### Requirement: The segment importer's segments start active
A segment in the configured segment importer's repo that duplicates nothing SHALL be `active` when the AppView indexes it, changes it or checks it again, instead of `proposed`, so it is searchable by everyone and never archived for lack of riders. Its duplicate test SHALL be unchanged. An importer segment indexed as `proposed` before this SHALL become `active` when the matcher starts, before any status pass can archive it. Other creators' segments SHALL be unaffected.

#### Scenario: Imported trail indexed
- **WHEN** the AppView indexes a new segment from the segment importer's repo that duplicates nothing
- **THEN** its view shows the status `active`, and any viewer's search over its box returns it

#### Scenario: Imported duplicate
- **WHEN** the AppView indexes a segment from the segment importer's repo whose line duplicates an athlete's active segment
- **THEN** it is `duplicate` of that segment

#### Scenario: Athlete's segment unchanged
- **WHEN** the AppView indexes a new segment from an athlete's repo that duplicates nothing
- **THEN** its view shows the status `proposed`

#### Scenario: Earlier imports promoted
- **WHEN** the importer's segment was indexed `proposed` before this change, and the matcher starts
- **THEN** it becomes `active` before the first status pass

#### Scenario: Never archived
- **WHEN** the importer's segment was first indexed 181 days ago and nobody has ridden it
- **THEN** it stays `active`

#### Scenario: No importer configured
- **WHEN** the AppView has no segment importer configured
- **THEN** every new segment that duplicates nothing starts `proposed`

### Requirement: Every segment has a kind
A segment SHALL have a kind: `run`, a stretch an athlete travels under their own power or by gravity, `lift`, a ski lift (`segments/segment-lifts`), or `track`, a closed lap track (`segments/lap-tracks`). A record that names no kind SHALL be a `run`. The kind SHALL be served in every segment view, and changing it SHALL recompute the segment's status checks and efforts as a change of sport group does.

#### Scenario: Existing segment
- **WHEN** the AppView indexes a `feed.segment` written before kinds existed
- **THEN** it indexes it as a `run`

#### Scenario: Kind changed
- **WHEN** an importer segment's record is rewritten with its kind changed from `run` to `lift`
- **THEN** the AppView checks it for duplicates among lifts and recomputes its efforts

#### Scenario: Track
- **WHEN** the importer publishes a running track
- **THEN** every view of it gives kind `track`, and it is checked for duplicates only among tracks

### Requirement: Segments can be found by name
`feed.searchSegmentNames` SHALL return the segments whose current name contains a query, ignoring case, at most 100 per page with a cursor. It SHALL serve exactly the segments `feed.searchSegments` would serve the same viewer: active ones to everyone, a proposed one only to its creator and riders, never duplicate, archived, hidden or taken down ones. It SHALL never return lifts.

#### Scenario: Current name
- **WHEN** a viewer searches "wiggly" and a segment named "Trail 214" has adopted the name "Wiggly Woods"
- **THEN** the segment is returned, and a search for "214" doesn't return it

#### Scenario: Lift
- **WHEN** a viewer searches "summit" and a chairlift and a piste are both named "Summit"
- **THEN** only the piste is returned

#### Scenario: Proposed segment
- **WHEN** a proposed segment's name matches
- **THEN** its creator and athletes with an effort on it get it, and other viewers don't

#### Scenario: Blank query
- **WHEN** a viewer searches with a query that is blank after trimming
- **THEN** the AppView returns no segments and no cursor

### Requirement: Name results are ranked by match, then distance
`feed.searchSegmentNames` SHALL list segment groups (segments/segment-groups), each ranked by its best-matching listed member: the whole name, then names starting with the query, then a word starting with it, then the rest; within a rank, nearest first to a given centre, else by name. A page SHALL hold together every member of its segment groups the search would serve, matching or not. The limit and cursor SHALL count segment groups, returning each matching one once.

#### Scenario: Prefix before anywhere
- **WHEN** a viewer searches "hog" and segments "Hogback Climb" and "Big Hog Loop" and "Shoghill" match
- **THEN** "Hogback Climb" comes first, then "Big Hog Loop", then "Shoghill"

#### Scenario: Nearest within a rank
- **WHEN** two segments both named "Summit Trail" match and a centre is given near the second
- **THEN** the second comes first

#### Scenario: One route, six segments
- **WHEN** a viewer searches "ann's" with a limit of 2 and the segment group of Ann's holds ride, run and hike segments each way
- **THEN** the first page holds all six of Ann's segments together and the next matching segment group's segments, and Ann's isn't returned again on later pages

#### Scenario: Renamed member
- **WHEN** one member of a segment group has adopted the name "Wiggly Woods" and the others are still "Trail 214"
- **THEN** a search for "wiggly" returns the whole segment group, ranked by "Wiggly Woods"

### Requirement: Name search can be limited to an area and a sport group
`feed.searchSegmentNames` SHALL take an optional bounding box and return only matches whose line passes through it, under the same 1 degree limit as `feed.searchSegments`, answering `InvalidRequest` beyond it. It SHALL take an optional sport group and return only matches of that group.

#### Scenario: Within a box
- **WHEN** a viewer searches "summit" in a box around one of two "Summit Trail" segments
- **THEN** only the one whose line crosses the box is returned

#### Scenario: Box too large
- **WHEN** a viewer searches "summit" in a box 3 degrees wide
- **THEN** the AppView answers `InvalidRequest`

#### Scenario: Sport group
- **WHEN** a viewer searches "summit" for `run` segments and a ride and a run segment match
- **THEN** only the run segment is returned

### Requirement: Snowmobile and sled are sport groups
`feed.defs#segmentSport` SHALL know `sled` and `snowmobile` beside `ride`, `run`, `hike`, `ski`, `alpine`, `nordic` and `paddle`. Snowmobiling SHALL map to `snowmobile`, and snowshoeing to `hike`. No activity type SHALL map to `sled`.

#### Scenario: Snowmobile ride on a corridor
- **WHEN** an athlete's snowmobile ride passes a `snowmobile` segment and a `hike` segment on the same line
- **THEN** it can match the `snowmobile` segment, and never the `hike` one

#### Scenario: Snowshoe on a snowshoe route
- **WHEN** an athlete's snowshoe outing passes a `hike` segment marked as a snowshoe route
- **THEN** it can match the segment

#### Scenario: Nothing matches a sled run
- **WHEN** an athlete's walk passes a `sled` segment
- **THEN** it never matches the segment

### Requirement: Motor is a sport group
`feed.defs#segmentSport` SHALL know `motor` after `paddle`, for circuits. Motorcycling, karting and car track days SHALL map to `motor`, and no other activity type SHALL. A `motor` segment SHALL be of kind `track`, and the AppView SHALL NOT index one of another kind. `motor` efforts SHALL never be ranked (`segments/lap-tracks`).

#### Scenario: Track day on a circuit
- **WHEN** an athlete's car track day passes a `motor` circuit
- **THEN** it can match the circuit, and never a `ride` or `run` segment it also passes

#### Scenario: Motorcycle commute
- **WHEN** an athlete's motorcycle ride follows a road with ride segments on it
- **THEN** it matches none of them

#### Scenario: Motocross
- **WHEN** an athlete's motocross activity passes a `motor` circuit
- **THEN** it never matches it

#### Scenario: Motor run segment
- **WHEN** the importer publishes a `motor` segment of kind `run`
- **THEN** the AppView doesn't index it
