# Spec Delta

## ADDED Requirements

### Requirement: The Marks card
After the Events card the Goals page SHALL show a Marks card while the athlete has a mark that isn't ended. Each mark SHALL show its name, its current value against the target ("Best 4:05 · 5 s to go"), its date to reach it by when it has one ("by Jan 31"), and its current value at the trailing end, with a check once met.

#### Scenario: Two marks
- **WHEN** the athlete has "Ridge Trail under 4:00 by Jan 31" at a best of 4:05 and "FTP 260 W" at 248 W
- **THEN** the Marks card lists "Best 4:05 · 5 s to go · by Jan 31" and "Now 248 W · 12 W to go", after Events

### Requirement: A mark's page
A mark's page SHALL show its subject as the kicker ("SEGMENT TIME"), its title and current value, then its attempts over time as dots against a dashed target line, the met attempt marked, headed by the count and the best ("4 attempts · best 4:05"). It SHALL show the strips for Who sees it, Say when it's met (not for an FTP) and Change the goal, and End this goal, but no Pause or skip. Another viewer SHALL see only the attempts they are served (`goals/goal-marks`).

#### Scenario: A mark's attempts
- **WHEN** the athlete opens "Ridge Trail under 4:00" after efforts of 4:20, 4:12, 4:05 and 4:08
- **THEN** the chart shows four dots over the 4:00 line, headed "4 attempts · best 4:05", with no Pause or skip strip

### Requirement: A mark in the new goal form
Choosing the mark kind SHALL show its subject, then for a segment time the segment, chosen from the athlete's starred segments and the segments they have efforts on, and for a distance time the distance, then the target and an optional By date. Under the target a segment time or FTP SHALL show the athlete's current best ("Your best: 4:12"). The form SHALL offer the Say when it's met switch for a segment time or distance time, reading "The activity that meets it says "Segment time goal met", never the numbers.", and none for an FTP.

#### Scenario: Adding a segment time
- **WHEN** the athlete chooses Mark, Segment time, Ridge Trail from their starred segments, 4:00 and Jan 31
- **THEN** the form shows "Your best: 4:12" under the target and the Say when it's met switch, off, and saves "Ridge Trail under 4:00 by Jan 31 · Only me"

## MODIFIED Requirements

### Requirement: Goal tiles at the head of the feed
The athlete's own feed SHALL open with a Your goals heading and a row of goal tiles that scrolls sideways, while they have a goal in progress: one tile per goal in progress, this week's first, each with its kind and period (a mark's subject), its value against the target and its bar or session marks (a mark has neither). All SHALL open the Goals page and each tile its goal. No other feed SHALL show them.

#### Scenario: Feed with goals
- **WHEN** the athlete with three goals in progress opens their feed
- **THEN** it starts with three tiles before the first card

#### Scenario: A mark's tile
- **WHEN** the athlete has "FTP 260 W" in progress at 248 W
- **THEN** its tile reads FTP and "248 of 260 W", with no bar
