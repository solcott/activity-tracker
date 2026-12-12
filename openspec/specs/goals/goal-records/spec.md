# goals/goal-records Specification

## Purpose

Defines what a goal is: its kinds, periods and targets, where it is stored for its visibility, how it changes and ends, and how the AppView indexes and serves goals per viewer.

## Requirements

### Requirement: Goal kinds
An athlete SHALL be able to set goals of these kinds:
- **volume**: a total of distance, moving time or elevation gain over a period, for chosen sports or every sport;
- **sessions**: a number of activities over a period, for chosen sports or every sport;
- **event**: a named, dated race or trip, with an optional distance and an optional target time;
- **mark**: a best to reach, on a segment, in FTP or over a standard distance (`goals/goal-marks`);
- **club**: a club goal the athlete joined, which it names and follows (`goals/club-goals`).
The kind SHALL be an open value. A client SHALL list a goal of a kind it doesn't know as "A goal from a newer version", with no progress, and SHALL NOT change or drop it.

#### Scenario: A kind from a newer client
- **WHEN** the athlete's Goals page is served a goal of a kind this client doesn't know
- **THEN** it lists "A goal from a newer version" with no progress, and leaves the record unchanged

#### Scenario: Weekly distance
- **WHEN** the athlete sets "Run 40 km a week"
- **THEN** the goal is a volume goal for running, measuring distance, repeating every week, with a target of 40,000 metres

#### Scenario: A race
- **WHEN** the athlete adds Salt Lake Marathon on May 3 with a target of 3:30:00
- **THEN** the goal is an event goal with that name, date, a distance of 42,195 metres and a target time of 12,600 seconds

#### Scenario: An FTP
- **WHEN** the athlete sets "FTP 260 W"
- **THEN** the goal is a mark goal for FTP with a target of 260 watts

#### Scenario: A club goal joined
- **WHEN** the athlete joins Wasatch Riders' "10,000 km in December"
- **THEN** the goal is a club goal naming that club goal, with no target or period of its own, stored in their Only me space

### Requirement: Periods and targets
A volume or sessions goal SHALL either repeat every week, month or year, or cover one span with a start and an end date. A mark goal SHALL cover one span from its start, ending on its date to reach it by when it has one. Targets SHALL be whole numbers in metres, seconds, sessions or watts. Changing a goal's target SHALL apply from the current period on, and past periods SHALL keep the target they had; changing a mark's target SHALL judge the whole mark against the new target.

#### Scenario: Raising a weekly target
- **WHEN** the athlete changes "Run 40 km a week" to 50 km in the week of Dec 7
- **THEN** that week and later ones count against 50 km, and the weeks before keep 40 km in its history

#### Scenario: Lowering a mark's target
- **WHEN** the athlete's best is 4:05 and they change "Ridge Trail under 4:00" to under 4:10
- **THEN** the goal is met by the 4:05 effort

### Requirement: Goals are stored where their visibility says
Each goal SHALL have a visibility of Public, Followers, Mutuals or Only me, and new goals SHALL start at Only me. A Public goal SHALL be stored in the athlete's repo and any other goal in their tier space for its visibility, as activities are (`feed/activity-visibility`). Changing a goal's visibility SHALL move it to its new place under the same key, and SHALL never leave it readable at the old visibility once the move completes.

#### Scenario: Default visibility
- **WHEN** the athlete adds a goal without choosing who sees it
- **THEN** it is stored in their Only me space and no one else is served it

#### Scenario: Widening a goal
- **WHEN** the athlete changes "Ride 600 km in December" from Only me to Followers
- **THEN** it moves to their Followers space, and their followers are served it from the next read

### Requirement: Ending and deleting a goal
An athlete SHALL be able to end a goal, which stops it counting new periods and keeps its history on their Goals page under Ended. They SHALL be able to delete an ended or current goal, which removes it and its history. Delete SHALL say what it removes before it does.

#### Scenario: Ending a weekly goal
- **WHEN** the athlete ends "Run 40 km a week"
- **THEN** it no longer appears in This week, and its page still shows every past week

### Requirement: Who is served a goal
The AppView SHALL index goals from athletes' repos and every tier space and SHALL serve each goal only to viewers its tier admits (`visibleTo`), never to a viewer blocked either way with the athlete, and never a goal of a taken-down account. The athlete SHALL always be served all their own goals.

#### Scenario: A follower and an Only me goal
- **WHEN** a follower opens the athlete's profile, where one goal is Followers and one is Only me
- **THEN** the follower is served the Followers goal only

#### Scenario: Blocked viewer
- **WHEN** someone the athlete blocked opens their profile
- **THEN** they are served none of the athlete's goals

### Requirement: What others are served of a joined club goal
A club-kind goal widened beyond Only me SHALL be served to the viewers its tier admits, as any goal is. Such a viewer SHALL be served the club goal's name, and the club's total only when they may be served the club goal itself (`goals/club-goals`). They SHALL never be served the athlete's share.

#### Scenario: A follower outside the club
- **WHEN** a follower who isn't a member of a members-only club opens the athlete's Followers club goal
- **THEN** they see the club goal's name and no total and no share
