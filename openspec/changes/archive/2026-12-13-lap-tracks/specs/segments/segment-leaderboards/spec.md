# Spec Delta

## MODIFIED Requirements

### Requirement: Only active segments have leaderboards
`feed.getSegmentLeaderboard` SHALL return a segment's board only while it is `active`, derived or pinned (`segments/segment-pins`), and a `run` or a ranked `track` (`segments/lap-tracks`). Any other segment SHALL return no entries; one not indexed or not served to the viewer SHALL be `NotFound`. An `archived` pin SHALL keep its efforts, so its board returns once it is `active` again; a `duplicate` pin SHALL remove them, so only efforts matched after it is live again rank.

#### Scenario: Proposed segment
- **WHEN** a viewer asks for the leaderboard of a proposed segment that three efforts are on
- **THEN** the AppView returns no entries

#### Scenario: Unknown segment
- **WHEN** a viewer asks for the leaderboard of a segment URI the AppView hasn't indexed
- **THEN** the AppView answers `NotFound`

#### Scenario: Active lift
- **WHEN** a viewer asks for the leaderboard of an active lift that many athletes have ridden
- **THEN** the AppView returns no entries

#### Scenario: Active alpine run
- **WHEN** a viewer asks for the leaderboard of an active `alpine` run
- **THEN** the AppView returns its board like any other segment's, with `ski` and `snowboard` as separate board types

#### Scenario: Pinned active with one rider
- **WHEN** a proposed segment with efforts from one athlete is pinned `active`
- **THEN** its leaderboard lists that athlete's best effort the viewer may see

#### Scenario: Pinned archived and unpinned
- **WHEN** an active segment with 40 athletes on its board is pinned `archived`, and later unpinned
- **THEN** its board returns no entries while pinned, and after the unpin lists again each of the 40 who still has an effort on it

#### Scenario: Pinned duplicate
- **WHEN** an active segment is pinned `duplicate` of another
- **THEN** its board returns no entries, and its efforts no longer rank on any board or count for its Mayors

#### Scenario: Short running track
- **WHEN** a viewer asks for the leaderboard of an active 400 m running track with 300 sessions on it
- **THEN** the AppView returns no entries

#### Scenario: Circuit
- **WHEN** a viewer asks for the leaderboard of an active 3.6 km circuit
- **THEN** the AppView returns no entries

## ADDED Requirements

### Requirement: A ranked track's board ranks best laps
On a ranked track a leaderboard SHALL rank each athlete by their fastest best lap, in milliseconds, among their ranked efforts the viewer may see, with ties judged to the tenth of a second. Each entry SHALL also give that effort's lap count. An effort SHALL NOT be ranked when its best lap's average speed over the lap length is above the sport group's cap. Every other rule of a board (types, periods, scope, brackets, the viewer's own entry, consent and exclusions) SHALL apply unchanged.

#### Scenario: Best laps ranked
- **WHEN** on a 2.1 km cycle circuit A's best laps are 3:02.4 and 2:58.1, B's 2:59.0 and C's 3:05.7
- **THEN** the board lists A (2:58.1) 1st, B 2nd and C 3rd, each once with the lap count of that session

#### Scenario: Tie to the tenth
- **WHEN** two riders' best laps are 2:59.04 and 2:59.08
- **THEN** both are ranked equal, the earlier effort listed first

#### Scenario: Implausible lap
- **WHEN** a rider's best lap on a 2.1 km circuit is 45 s, an average of 168 km/h
- **THEN** it is on no board, and the activity still lists it

### Requirement: The best-lap board on screen
A ranked track's leaderboard screen SHALL be titled "Best laps", show each entry's best lap to the tenth ("52.8", "2:58.1") with "of <n> laps" under it in the muted ink, and give the pinned place's gap behind first to the tenth ("3.4 s behind 1st", "1:05.2 behind 1st"). The native leaderboard SHALL show the same.

#### Scenario: Kart-length laps
- **WHEN** a viewer opens a ranked cycle circuit's board led by a 2:58.1 lap from an 18-lap session
- **THEN** the first row reads "2:58.1" over "of 18 laps", under the title "Best laps"

#### Scenario: Gap in tenths
- **WHEN** the viewer's best lap is 3:01.5 and the leader's 2:58.1
- **THEN** the pinned bar reads "3.4 s behind 1st"
