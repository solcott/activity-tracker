# sites/summits Specification

## Purpose

Summits and mountain passes as sites: their two kinds, how an activity reaches one by its closest approach, who sees each visit, and how a summit's page and an activity's Summits and passes card show them.

## Requirements

### Requirement: Summits and passes are site kinds
The AppView SHALL know the kinds `summit` and `pass`. Each SHALL have a radius of 10 m to 100 m (30 m by default), a 100 m duplicate distance for `summit` and 50 m for `pass`, the matcher's count of athletes to become active, 180 days to archive, and the approach visit rule. Athletes SHALL NOT create sites of either kind; only the importer's are published.

#### Scenario: Importer's summit
- **WHEN** the importer publishes a `feed.site` of kind `summit` with a 30 m radius
- **THEN** the AppView indexes it as an active summit

#### Scenario: Athlete-made summit
- **WHEN** an athlete's repo holds a `feed.site` of kind `summit`
- **THEN** the AppView indexes it as a proposed summit, and the apps offer no way to create one

#### Scenario: Radius outside the kind
- **WHEN** a `feed.site` of kind `pass` has a 300 m radius
- **THEN** the AppView doesn't index it

### Requirement: Summits and passes admit outdoor travel
A site of kind `summit` or `pass` SHALL admit activities of sport `hike`, `run`, `walk`, `rucking`, `mountaineering`, `snowshoe`, `ski`, `snowboard`, `xcSki`, `ride`, `handcycle`, `climb`, `expedition`, `adventureRace` or `orienteering`, except sub-sports `treadmill`, `indoor`, `indoorTrack` and `virtual`.

#### Scenario: Hike
- **WHEN** an athlete's hike reaches an active summit
- **THEN** it gets a visit

#### Scenario: Virtual ride
- **WHEN** a virtual ride's track passes an active pass
- **THEN** it gets no visit

### Requirement: An activity reaches a site by its closest approach
An activity SHALL visit each `proposed` or `active` summit or pass whose centre lies within its radius of the activity's segment track at its closest, measured to the track's line between consecutive positions of a piece, not only to its positions. It SHALL have at most one visit per site, at the first time it came that close.

#### Scenario: Between two samples
- **WHEN** a track's positions fall 45 m either side of a summit, on a line passing 12 m from it
- **THEN** the activity visits the summit

#### Scenario: Out and back
- **WHEN** a run reaches a summit, turns and passes it again on the way down
- **THEN** it has one visit, at the first time it reached it

#### Scenario: Ridge traverse
- **WHEN** a hike reaches three summits and a pass
- **THEN** it has four visits, one per site

#### Scenario: Near miss
- **WHEN** a track comes no closer than 60 m to a summit with a 30 m radius
- **THEN** it has no visit there

### Requirement: A visit keeps when it was reached
A visit to a summit or pass SHALL keep how long into the activity the site was reached, in whole seconds from the start of the track, and the activity's local date. It SHALL NOT keep a wall-clock time.

#### Scenario: Reached after two hours
- **WHEN** a hike started at 7:00 AM reaches a summit at 8:52 AM
- **THEN** the visit is reached 1h 52m in, on that date

### Requirement: Privacy zones hide reaching
A summit or pass inside an athlete's privacy zone SHALL get no visit from the stretch of track the zone cuts out, since visits come only from the zone-trimmed segment track.

#### Scenario: Summit in a privacy zone
- **WHEN** an athlete's privacy zone covers a summit and their run starts there
- **THEN** that run gets no visit to the summit

### Requirement: An activity lists the summits and passes it reached
`feed.getActivity` and every activity view SHALL list, in the order reached, the summits and passes whose visits the viewer may see, each with its brief view, its elevation when known and how long into the activity it was reached, and whether it was the athlete's first visit (`feed/activity-highlights`). The Summits and passes card SHALL mark a first visit "First time" in muted text under its line, with no badge. A viewer who may not see a visit SHALL learn nothing of it.

#### Scenario: Viewer may see the visits
- **WHEN** a follower opens a Followers hike that reached a pass and then a summit
- **THEN** its view lists the pass, then the summit, each with the time into the hike

#### Scenario: Map hidden
- **WHEN** a Public hike's Map category is Only me
- **THEN** only the athlete's view lists its summits

#### Scenario: One new, one not
- **WHEN** a hike reaches Mount Olympus for the athlete's first time and Guardsman Pass for the third
- **THEN** the card marks Mount Olympus "First time" and leaves Guardsman Pass unmarked

#### Scenario: Earlier visit is Only me
- **GIVEN** the athlete's earlier visit to Mount Olympus is on an Only me hike
- **WHEN** a follower opens a later Followers hike there
- **THEN** it isn't marked "First time", and nothing says that there was an earlier visit

### Requirement: A summit's sign leads with its height
The sign of a summit or pass SHALL be the granite board with a white tile holding the kind's glyph (a peak or a saddle) over the site's elevation and its unit, then the kicker "Summit" or "Pass" over the current name, a status badge unless active, and Stat Blocks of its Visits, This year and Athletes, each left out when zero or unknown.

#### Scenario: Mount Timpanogos
- **WHEN** a viewer opens Mount Timpanogos, 3,582 m, with 412 visits they may see, 96 of them this year, by 38 athletes
- **THEN** the sign shows the peak glyph over 3,582 m in its tile, "Summit" over the name, and 412 Visits, 96 This year and 38 Athletes

#### Scenario: Unknown elevation
- **WHEN** a pass's record has no elevation
- **THEN** its tile shows the saddle glyph alone

#### Scenario: Proposed summit
- **WHEN** a viewer opens a proposed summit
- **THEN** the sign shows a Proposed status badge and no figures

### Requirement: Sign counts follow Regulars
`feed.getSite` SHALL give a summit's or pass's visit counts (visits, visits this calendar year, distinct athletes) only while it is `active`, counting only visits the viewer may see under the Regulars rule (`sites/site-regulars`), so hidden athletes and excluded activities never count.

#### Scenario: Private visits
- **WHEN** a summit has ten visits, four from Only me hikes by other athletes
- **THEN** a signed-out viewer's sign counts six visits

### Requirement: The viewer's own summit log leads the page
A signed-in viewer with visits to a summit or pass SHALL see Your summits as the page's first card: how many times they reached it, the dates of their first and latest visit, and the date of their first visit this calendar year when there is one. `feed.getSite` SHALL serve these only to that viewer. Without visits, the card SHALL be absent.

#### Scenario: Seven times up
- **WHEN** a hiker who reached a summit seven times, first in July 2019, latest and first this year on Aug 14 and Jun 22, opens it
- **THEN** Your summits shows 7 times, Jul 2019 first, Aug 14 latest, and "Your first this year: Jun 22"

#### Scenario: Never been
- **WHEN** a viewer with no visits opens a summit
- **THEN** the page has no Your summits card, and the leader cards come first

### Requirement: A summit page shows its Regulars and visits
The page of a summit or pass SHALL show its leader cards and Regulars board as a dive site does (`sites/site-regulars`) and list its visits the viewer may see, newest first, each opening its activity. It SHALL show no Conditions card and no dive photos.

#### Scenario: Opening a visit
- **WHEN** a viewer taps a visit on a summit's page
- **THEN** that activity's page opens

### Requirement: Summit and pass pages are native on iOS
The iOS app SHALL draw the summit and pass sign, Your summits and the Summits and passes card in SwiftUI, from the same shared state as the other apps.

#### Scenario: iOS summit page
- **WHEN** an iOS user opens a summit
- **THEN** the page shows the granite sign with its elevation tile and Your summits, drawn natively
