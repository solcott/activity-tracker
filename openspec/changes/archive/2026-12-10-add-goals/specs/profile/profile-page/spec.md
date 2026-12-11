## ADDED Requirements

### Requirement: The profile's Goals card
The profile SHALL show a Goals card after the About card when the viewer is served at least one of the athlete's goals that is in progress (`goals/goal-records`):
- on the athlete's own profile, a line with this week's sentence ("This week: 18 km and 1 run to go") when they have a weekly goal in progress;
- a row per goal in progress, at most three, with its name, its progress bar and, on the athlete's own profile, who may see it;
- All goals, opening the Goals page.
Progress SHALL be what the viewer is served (`goals/goal-progress`). Another viewer SHALL see no sentence and no visibility marks, and SHALL see no card when they are served no goal.

#### Scenario: The athlete's own profile
- **WHEN** the athlete with an Only me weekly goal and a Followers December goal opens their profile
- **THEN** the Goals card shows "This week: 18 km and 1 run to go", both goals with their bars marked Only me and Followers, and All goals

#### Scenario: A follower's view
- **WHEN** a follower opens the same profile
- **THEN** the Goals card shows only the December goal with the progress the follower is served, with no sentence

#### Scenario: Nothing to show
- **WHEN** someone who doesn't follow the athlete opens a profile whose goals are all Only me or Followers
- **THEN** there is no Goals card
