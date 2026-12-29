# Spec Delta

## MODIFIED Requirements

### Requirement: Sports here narrows the page
Sports here SHALL list one row per sport with visits counted under the Regulars rule, each with its facility and count, most first. A sport choice of All and each of those sports (for two to four, filter chips on Android, desktop and web and the segmented control on iOS; a menu for more; none for one) SHALL narrow Regulars and Activities to that sport.

#### Scenario: Rec centre, hockey chosen
- **WHEN** a viewer chooses Ice hockey on County Ice & Aquatic Center
- **THEN** Regulars and Activities show only hockey games

#### Scenario: One-sport gym
- **WHEN** a viewer opens a climbing gym whose visits are all climbs
- **THEN** Sports here has one row and there is no sport choice
