# Spec Delta

## ADDED Requirements

### Requirement: The Club card
After the Marks card the Goals page SHALL show a Club card while the athlete has a club goal that isn't ended. Each club goal SHALL be drawn as a Distance & time goal is:
- the club's avatar, the goal's name, and the club and sport under it;
- its total and how it stands against even pace ("3,920 km · 1 day ahead");
- its cumulative chart against the dashed pace line with a Today rule;
- a "You gave 214 km" tile, or the not-listed line with List me.

Each goal SHALL open the club goal's page (`goals/club-goals`).

#### Scenario: One club goal
- **WHEN** the athlete joined "10,000 km in December" and has given 214 km of the club's 3,920 km
- **THEN** the Club card shows the goal with "3,920 km · 1 day ahead", its month chart and "You gave 214 km", after Marks

#### Scenario: A removed club goal
- **WHEN** a club deletes a goal the athlete joined
- **THEN** the Club card lists it with "This club goal was removed" and Delete, with no chart

## MODIFIED Requirements

### Requirement: The empty Goals page
With no goals, the Goals page SHALL show "Set your first goal" with a line that goals count activities as they come in and are Only me until the athlete chooses otherwise, then a strip per kind with an example ("Run 40 km a week"), each opening the new goal form at that kind. When the athlete's clubs have goals in progress, a From your clubs card SHALL follow, saying their activities already count and that joining follows their share, with a row per goal (the club's avatar, the goal's name, the club and how far it is, "39% there") and an outlined Join on each.

#### Scenario: First visit
- **WHEN** an athlete with no goals opens Goals
- **THEN** they see the kinds with examples and no This week card

#### Scenario: A club goal to join
- **WHEN** an athlete with no goals is a member of Wasatch Riders, whose "10,000 km in December" is in progress
- **THEN** From your clubs lists it with "Wasatch Riders · 39% there" and Join, and tapping Join puts it in the Club card

### Requirement: Goal tiles at the head of the feed
The athlete's own feed SHALL open with a Your goals heading and a row of goal tiles that scrolls sideways, while they have a goal in progress: one tile per goal in progress, this week's first, each with its kind and period (a mark's subject, a club goal's club), its value against the target and its bar or session marks (a mark has neither). A club goal's tile SHALL show the club's total against the club goal's target. All SHALL open the Goals page and each tile its goal. No other feed SHALL show them.

#### Scenario: Feed with goals
- **WHEN** the athlete with three goals in progress opens their feed
- **THEN** it starts with three tiles before the first card

#### Scenario: A mark's tile
- **WHEN** the athlete has "FTP 260 W" in progress at 248 W
- **THEN** its tile reads FTP and "248 of 260 W", with no bar

#### Scenario: A club goal's tile
- **WHEN** the athlete joined "10,000 km in December", at 3,920 km
- **THEN** its tile reads Wasatch Riders and "3,920 of 10,000 km" over its bar
