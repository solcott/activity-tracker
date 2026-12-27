# feed/activity-highlights Specification

## Purpose

Says what an athlete accomplished on an activity (a PR over a distance or a segment, a new hardest send, a first visit to a summit or pass), how each is judged, which one leads, and who sees them.

## Requirements

### Requirement: The kinds of highlight
An activity's highlights SHALL be only these: a PR over a standard distance, a new hardest send, a segment PR (`segments/personal-marks`), and a first visit to a summit or pass. An activity shown as part of another (a recording, or a member of a combined activity) SHALL neither carry highlights nor be compared with.

#### Scenario: Ordinary ride
- **WHEN** a ride has no PR and reaches no new summit
- **THEN** it carries no highlights

#### Scenario: Combined ride
- **WHEN** alice combines two recordings of a ride with a segment PR
- **THEN** the combined activity carries the PR, and it is counted once

### Requirement: A PR over a distance
A run SHALL be a PR over a standard distance (400 m, 1 km, 1 mile, 5 km, 10 km, half marathon, marathon) when the athlete has an earlier run covering that distance and its best effort is faster than all of theirs. An equal time SHALL NOT be a PR, and the first run to cover a distance SHALL carry no mark for it. A best effort faster than plausible for a run SHALL carry no mark and SHALL NOT be compared with.

#### Scenario: Faster 5 km
- **GIVEN** alice's fastest earlier 5 km is 22:05
- **WHEN** a 10 km run includes 5 km in 21:40
- **THEN** the run is a PR over 5 km, in 21:40

#### Scenario: First marathon
- **WHEN** alice runs her first marathon, and no faster than before over any shorter distance
- **THEN** the run carries no distance PR

#### Scenario: GPS glitch
- **GIVEN** alice has an earlier run whose best 1 km is an implausible 1:10
- **WHEN** she runs 1 km in 3:58, faster than every other earlier run
- **THEN** the run is a PR over 1 km

### Requirement: A new hardest send
A climb SHALL hold a new hardest send when its hardest send is graded harder than every send on the athlete's earlier climbs, and there is one to compare with. Routes and boulders SHALL be judged apart. Grades SHALL be compared only within one grading system: the one strictly most of the athlete's earlier sends of that kind are in, and a send graded in another SHALL NOT be a new hardest send. A send of a route with no known grade order SHALL NOT count. On a climb with several sends of that grade, the first SHALL hold the mark.

#### Scenario: Harder than before
- **GIVEN** alice's hardest earlier send is 5.11a
- **WHEN** she redpoints a 5.11c
- **THEN** that send is her new hardest

#### Scenario: Same grade again
- **GIVEN** alice's hardest earlier send is 5.11c
- **WHEN** she sends another 5.11c
- **THEN** the climb holds no new hardest send

#### Scenario: Attempt
- **WHEN** alice's 5.12a tick is an attempt
- **THEN** it is no new hardest send

#### Scenario: First boulder
- **GIVEN** alice has sent routes and never a boulder
- **WHEN** she sends a V4
- **THEN** it carries no mark, since there is no earlier boulder to compare

#### Scenario: A trip on another scale
- **GIVEN** alice has 40 earlier sends graded in the Yosemite system, the hardest 5.11c, and none in the French one
- **WHEN** she sends a 7a in France
- **THEN** it carries no mark, and a 5.12a at home afterward is still a new hardest send

### Requirement: A first visit to a summit or pass
A visit to a summit or pass SHALL be a first visit when none of the athlete's earlier activities visited it. It SHALL read as a first time and never as a record.

#### Scenario: New summit
- **WHEN** alice's hike reaches Mount Olympus, which none of her earlier activities reached
- **THEN** the hike carries a first visit to Mount Olympus

#### Scenario: Back again
- **WHEN** she reaches it again a month later
- **THEN** that hike carries no highlight for it, and the first one keeps its own

### Requirement: Highlights are judged as of the activity
A highlight SHALL be judged against the athlete's activities that started earlier, never later ones. A better one later SHALL NOT remove it.

#### Scenario: Beaten later
- **GIVEN** a May run is a PR over 5 km
- **WHEN** alice runs a faster 5 km in June
- **THEN** both runs are PRs over 5 km

### Requirement: Highlights follow the athlete's activities
Adding, importing, trimming, combining, editing or deleting an activity, taking one down, or a change to a route's grade SHALL change the highlights that depend on it. A highlight SHALL agree with the page's own segment marks at all times.

#### Scenario: Importing an older, faster run
- **GIVEN** a June run is a PR over 5 km in 21:40
- **WHEN** alice imports an April run with 5 km in 21:10
- **THEN** June's run is no longer a PR over 5 km

#### Scenario: Deleting the only earlier visit
- **WHEN** alice deletes her only earlier hike up Mount Olympus
- **THEN** her next hike there becomes her first visit

### Requirement: A highlight is seen with what it is on
A highlight SHALL be judged over all of the athlete's own activities, Only me ones included, and served to every viewer who may see the activity and the best effort, send, visit or segment effort it is on. Anyone else SHALL be served nothing of it, and SHALL NOT be told that one was left out. No highlight SHALL give an earlier time, grade, date or activity.

#### Scenario: Earlier run is Only me
- **GIVEN** alice's earlier 5 km of 22:05 is on an Only me run
- **WHEN** bob sees her Public run with 5 km in 21:40
- **THEN** he sees the 5 km PR and nothing of 22:05

#### Scenario: Pace hidden
- **WHEN** a Public run's Pace/Speed is Only me
- **THEN** alice sees its 5 km PR, and bob sees no highlight and no sign of one

#### Scenario: Map hidden
- **WHEN** a Public hike's Map is Followers and it is a first visit to Mount Olympus
- **THEN** her followers see the first visit, and other viewers don't

#### Scenario: Ticks hidden
- **WHEN** a viewer isn't admitted to a climb's Ticks
- **THEN** they aren't told of a new hardest send

### Requirement: The leading highlight
Highlights SHALL be ordered: PRs over distances, longest first; new hardest sends, a route before a boulder; segment PRs; first visits, in the order reached. The first the viewer may see SHALL lead. Each distance, send, segment and visit SHALL count as one.

#### Scenario: A fast 10 km
- **WHEN** a run is a PR over 5 km and 1 mile and on two segments
- **THEN** the 5 km leads, with three more

#### Scenario: Leader hidden
- **WHEN** a viewer may see that run's segment efforts and not its best efforts
- **THEN** the segment PRs lead for them, with none more

### Requirement: Runs saved before best efforts
Every run that has the distance and time to work them out from SHALL have its best efforts before distance PRs are shown. A run whose distance or pace data is stored for a narrower audience than its best efforts would be SHALL be left without them, and SHALL NOT be compared with.

#### Scenario: Older run
- **GIVEN** alice ran 5 km in 20:50 in October 2026, saved without best efforts
- **WHEN** she runs 5 km in 21:40 after this ships
- **THEN** that run is no PR over 5 km

#### Scenario: Older run with narrower data
- **GIVEN** an older Public run whose distance data is stored as Only me
- **WHEN** older runs get their best efforts
- **THEN** that run gets none, so nothing of its hidden data becomes public
