# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: What others are served of a joined club goal
A club-kind goal widened beyond Only me SHALL be served to the viewers its tier admits, as any goal is. Such a viewer SHALL be served the club goal's name, and the club's total only when they may be served the club goal itself (`goals/club-goals`). They SHALL never be served the athlete's share.

#### Scenario: A follower outside the club
- **WHEN** a follower who isn't a member of a members-only club opens the athlete's Followers club goal
- **THEN** they see the club goal's name and no total and no share
