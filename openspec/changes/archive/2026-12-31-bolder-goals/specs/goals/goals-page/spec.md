# goals/goals-page

## ADDED Requirements

### Requirement: A goal fills a panel
On the Goals page each weekly goal, each longer goal with a running total and each club goal SHALL be a panel: its name, its figure as the largest text in it, what is left or how it stands against even pace, and a tinted fill from the leading edge as wide as the share done, closed by a solid violet line along the fill's foot. While the goal is counting, two notches SHALL mark where even pace stands, at the panel's top and foot, never through its words. On a phone panels SHALL run edge to edge; from 600dp of width they SHALL keep to the page's column. The whole panel SHALL open the goal and be read as its goal, value and target.

#### Scenario: Midweek
- **WHEN** on Thursday the athlete has run 22 of 40 km
- **THEN** the panel reads "Run 40 km a week", "22 km" and "18 km to go", filled 55% across with the notches a little ahead of the fill

#### Scenario: Nothing yet
- **WHEN** a goal's period has started and nothing has counted
- **THEN** its panel shows "0 km" with no fill and the notches

#### Scenario: Not started
- **WHEN** a goal starts on Jan 1
- **THEN** its panel says so, with no fill and no notches

#### Scenario: Largest text size
- **WHEN** the text is at its largest size
- **THEN** what is left moves under the figure, the panel grows, and nothing is cut off

### Requirement: A met goal's panel turns solid
Once a goal is met its panel SHALL be solid violet with white words, a check and its total against the target ("41 km", "of 40 km"), the same in light and dark, until its period ends. It SHALL be read as met. The page SHALL play no animation for it.

#### Scenario: A met week
- **WHEN** Saturday's run takes "Run 40 km a week" to 41 km
- **THEN** its panel is solid violet with a check, "41 km" and "of 40 km"

### Requirement: A goal set aside has an empty panel
A skipped goal, or one paused until a date, SHALL keep its panel with its figure in muted ink, no fill and no notches, saying "Skipped this week" or "Paused until Jan 4". A skipped goal's Undo SHALL be a control of its own in the panel, for the athlete only.

#### Scenario: Skipped this week
- **WHEN** the athlete skipped "Run 40 km a week" at 22 km
- **THEN** its panel reads "22 km" and "Skipped this week" with Undo, and has no fill

## MODIFIED Requirements

### Requirement: The Goals page leads with this week
The Goals page SHALL open with a This week card when the athlete has a weekly goal in progress:
- a kicker with the week's dates ("THIS WEEK · DEC 7–13");
- one sentence of what's left across the week's goals and the days left ("18 km and 1 run to go, 3 days left"), or that every weekly goal is met ("Both weekly goals met, a day to spare");
- a panel per weekly goal (A goal fills a panel);
- a tile with the last 8 weeks of its first goal as bars, met in the chart colour, missed in grey and this week lighter, with how many were met.
A skipped goal SHALL stay in the card, with an empty panel, and SHALL be left out of the sentence.

#### Scenario: Two weekly goals
- **WHEN** on Thursday the athlete has run 22 of 40 km and 2 of 3 runs
- **THEN** the card reads "18 km and 1 run to go, 3 days left" over both goals' panels and the last 8 weeks

#### Scenario: A skipped goal
- **WHEN** the athlete skipped this week of "Run 40 km a week"
- **THEN** the sentence reads "1 run to go, 3 days left" and the 40 km panel is empty and shows Skipped this week with Undo

### Requirement: A card per kind for longer goals
Under This week the Goals page SHALL show a card per kind that has a goal that isn't weekly, in this order: Distance & time (including sessions over longer periods), then Events. Each goal with a running total SHALL be a panel saying how it stands against even pace ("3 days ahead") and, to the athlete, who sees it; its cumulative chart SHALL be on its own page. An event SHALL show its date block, name, target and weeks to go, and its chart of the sport's distance since the goal was set against the pace to its build. A goal that hasn't started SHALL say when it starts. Goals paused with no end date SHALL be folded into a Paused strip at the foot; a goal paused until a date SHALL stay in its card with an empty panel, "Paused until Jan 4".

#### Scenario: December's ride
- **WHEN** the athlete has "Ride 600 km in December" at 248 km on December 10
- **THEN** the Distance & time card shows a panel with "248 km" and "3 days ahead", filled 41% across

#### Scenario: A goal paused without end
- **WHEN** "Climb 100,000 m in 2027" is paused until resumed
- **THEN** it is listed under the Paused strip, not in its card

### Requirement: A goal's page
Opening a goal SHALL show its page: the kicker (its sport and how often, "RUN · EVERY WEEK") and title, then, for a goal with a running total, this period's progress as one taller panel (A goal fills a panel), then its history:
- a repeating goal: its periods as bars against a dashed target line (met, missed, skipped hatched, paused flat), with a legend and a headline ("Met 7 of 9 counted · 2 skipped · 1 paused · 3 in a row"), and the skipped and paused periods listed under it;
- a one-span goal or an event: its cumulative chart.
Then its average per period, its best period and when it started, then strips for Who sees it, Pause or skip and Change the goal, and last End this goal in a card of its own. Another viewer SHALL see the page without the strips and End.

#### Scenario: The weekly goal's history
- **WHEN** the athlete opens "Run 40 km a week" after twelve weeks with two skipped and one paused
- **THEN** this week's panel is over the history, whose chart shows twelve bars in their outcomes and the headline counts nine

### Requirement: The Club card
After the Marks card the Goals page SHALL show a Club card while the athlete has a club goal that isn't ended. Each club goal SHALL be drawn as a Distance & time goal is:
- a panel headed, inside its top, by the club's avatar, the goal's name, and the club and sport under it;
- in that panel, the club's total and how it stands against even pace ("3,920 km", "1 day ahead");
- a "You gave 214 km" tile, or the not-listed line with List me.

Each goal SHALL open the club goal's page (`goals/club-goals`).

#### Scenario: One club goal
- **WHEN** the athlete joined "10,000 km in December" and has given 214 km of the club's 3,920 km
- **THEN** the Club card shows the goal with a panel reading "3,920 km" and "1 day ahead", and "You gave 214 km", after Marks

#### Scenario: A removed club goal
- **WHEN** a club deletes a goal the athlete joined
- **THEN** the Club card lists it with "This club goal was removed" and Delete, with no panel

### Requirement: Goals are native on every platform
The goal screens SHALL be drawn with the shared Compose UI on Android, desktop and web and natively in SwiftUI on iOS, with the same order, words and taps. Wide windows SHALL keep the Goals page one readable column. Every chart SHALL be read by assistive technology as one sentence ("Last 8 weeks: 40 km met 6 times"), and every panel and tile as its goal, value and target.

#### Scenario: Screen reader on This week
- **WHEN** a screen reader reaches the last 8 weeks tile
- **THEN** it reads "Last 8 weeks: 40 km met 6 times"
