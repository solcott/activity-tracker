# Spec Delta

## ADDED Requirements

### Requirement: Set a time goal from the Segment page
On a segment that isn't a lift, the viewer's efforts part SHALL end with Set a time goal for the signed-in athlete, opening the new goal form as a segment time mark for this segment. While the athlete has a current segment time mark for this segment, it SHALL instead show that goal and its current value ("Your goal: under 4:00 · Best 4:05"), opening the goal's page. No other viewer SHALL see the athlete's goal there.

#### Scenario: Setting a goal from the segment
- **WHEN** the athlete taps Set a time goal on Ridge Trail
- **THEN** the new goal form opens as a segment time mark for Ridge Trail with "Your best" under the target

#### Scenario: A goal already set
- **WHEN** the athlete with "Ridge Trail under 4:00" at a best of 4:05 opens Ridge Trail
- **THEN** its efforts part ends with "Your goal: under 4:00 · Best 4:05", opening the goal

#### Scenario: A lift
- **WHEN** the athlete opens a ski lift segment
- **THEN** the page offers no Set a time goal
