# segments/personal-marks Specification

## Purpose

Defines the marks that say what an effort was to its own athlete on the day (a PR, a first time, a 2nd or 3rd best), who sees them and the time gained, and how they follow the athlete's activities.

## Requirements

### Requirement: Marks are judged as of the activity
An effort's personal mark SHALL be judged against the athlete's efforts on the same segment from activities that started earlier, and never against later ones. A later, faster effort SHALL NOT remove or change it.

#### Scenario: Beaten later
- **GIVEN** alice rode Rattler in 15:20 in May and 15:08 in June
- **WHEN** she rides it in 14:50 in July
- **THEN** June's effort is still marked as a PR, and so is July's

### Requirement: A PR beats every earlier effort
An effort SHALL be a PR when the athlete has an earlier effort to compare it with and it is faster than all of them. An equal time SHALL NOT be a PR.

#### Scenario: Faster than before
- **GIVEN** alice's earlier times on Rattler are 15:40 and 15:20
- **WHEN** she rides it in 15:08
- **THEN** the effort is marked as a PR

#### Scenario: Same time
- **GIVEN** alice's fastest earlier time on Rattler is 15:08
- **WHEN** she rides it in 15:08 again
- **THEN** the effort isn't marked as a PR

### Requirement: A first attempt is a first time
When the athlete has no earlier effort of any kind on the segment, the effort SHALL be marked as a first time, and SHALL NOT be a PR.

#### Scenario: New trail
- **WHEN** alice rides seven segments she has never ridden
- **THEN** all seven efforts are marked as first times, and the ride has no PRs

#### Scenario: Earlier ride on an e-bike
- **GIVEN** alice's only earlier effort on Rattler was on an e-bike
- **WHEN** she rides it on a regular bike
- **THEN** the effort carries no mark, since it isn't her first time there and there is no earlier time to compare

### Requirement: Second and third best
An effort that isn't a PR SHALL be marked 2nd best or 3rd best when exactly one or two earlier activities were as fast or faster, and only when it was faster than at least one earlier activity.

#### Scenario: Second best of four
- **GIVEN** alice's earlier times on Rattler are 15:08, 15:40 and 16:02
- **WHEN** she rides it in 15:20
- **THEN** the effort is marked 2nd best

#### Scenario: Second attempt, slower
- **GIVEN** alice's only earlier time on Rattler is 15:08
- **WHEN** she rides it in 15:20
- **THEN** the effort carries no mark

### Requirement: One mark per segment and activity
An activity with several efforts on one segment SHALL have a mark on at most one of them: the fastest, or the first of them on a tie. Each earlier activity SHALL count once, by its fastest effort.

#### Scenario: Three laps
- **GIVEN** alice's best on a loop is 5:00
- **WHEN** a ride does it in 4:58, 4:52 and 4:55
- **THEN** only the 4:52 effort is marked as a PR, compared with 5:00

#### Scenario: First visit with laps
- **WHEN** alice's first ride on the loop does it three times
- **THEN** one effort is marked as a first time and none as a PR

### Requirement: What marks compare
E-bike efforts SHALL be compared only with e-bike efforts, and others only with others. An effort faster than plausible for its sport SHALL carry no mark and SHALL NOT be compared with, though it SHALL count as having been there. A ranked track SHALL compare best laps to the tenth of a second. Lifts, snowmobile rides and unranked tracks SHALL carry no marks.

#### Scenario: GPS glitch
- **GIVEN** alice has an implausibly fast effort on Rattler and a real one of 15:20
- **WHEN** she rides it in 15:08
- **THEN** the 15:08 effort is marked as a PR

#### Scenario: Track laps
- **GIVEN** alice's best lap on a ranked track is 3:02.4
- **WHEN** a session's best lap is 3:02.1
- **THEN** the session is marked as a PR

#### Scenario: Hidden from leaderboards
- **WHEN** an athlete who hides from leaderboards beats their best
- **THEN** the effort is marked as a PR and carries no leaderboard place

### Requirement: Everyone sees the same mark
A mark SHALL be judged over every effort the athlete can see of their own, Only me ones included, and SHALL be served with its effort to every viewer who may see that effort. An effort a viewer may not see SHALL stay hidden from them, with its mark.

#### Scenario: Earlier ride is Only me
- **GIVEN** alice's earlier effort on Rattler, 15:20, is on an Only me ride
- **WHEN** bob opens her Public ride with a 15:08 effort on it
- **THEN** he sees the effort marked as a PR, as she does

#### Scenario: Faster hidden ride
- **GIVEN** alice has an earlier Only me effort of 14:50 and a Public one of 15:20
- **WHEN** bob opens her Public ride with a 15:08 effort
- **THEN** he sees it marked 2nd best, and nothing of the 14:50 effort

### Requirement: Time gained only beside a visible effort
A PR SHALL carry how much faster it was than the previous best, only for a viewer who may see an earlier effort holding that previous best. Any other viewer SHALL be served the PR without it, and SHALL NOT be told that it was left out.

#### Scenario: The athlete
- **GIVEN** alice's previous best on Rattler was 15:20
- **WHEN** she opens her 15:08 ride
- **THEN** its PR carries a gain of 12 seconds

#### Scenario: Previous best is hidden
- **GIVEN** alice's previous best of 15:20 is on an Only me ride
- **WHEN** bob opens her Public 15:08 ride
- **THEN** its PR carries no gain

### Requirement: Marks follow the athlete's activities
Marks SHALL always reflect the athlete's efforts as they are now. Adding, importing, trimming, combining or deleting an activity SHALL change the marks of the activities after it from the next read.

#### Scenario: Importing an older, faster ride
- **GIVEN** alice's June effort of 15:08 is marked as a PR
- **WHEN** she imports a ride from April with an effort of 14:55
- **THEN** June's effort is no longer marked as a PR

#### Scenario: Deleting the only earlier ride
- **WHEN** alice deletes her only ride on Rattler before June's
- **THEN** June's effort is marked as a first time
