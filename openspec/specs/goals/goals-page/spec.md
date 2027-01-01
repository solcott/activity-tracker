# goals/goals-page Specification

## Purpose

Defines the screens for goals: the Goals page, a goal's page, the new goal form, the empty state and the goal tiles at the head of the feed, on Android, desktop, web and iOS.

## Requirements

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

### Requirement: A goal fills a panel
On the Goals page each weekly goal, each longer goal with a running total and each club goal SHALL be a panel: its name, its figure as the largest text in it, what is left and, while the week is counting, how it stands against even pace ("18 km to go · On pace"; a longer goal shows pace alone), and a tinted fill from the leading edge as wide as the share done, closed by a solid violet line along the fill's foot. While the goal is counting, two notches SHALL mark where even pace stands, at the panel's top and foot, never through its words. A week SHALL NOT read as behind for a day that isn't over. On a phone panels SHALL run edge to edge; from 600dp of width they SHALL keep to the page's column. The whole panel SHALL open the goal and be read as its goal, value and target.

#### Scenario: Midweek
- **WHEN** on Thursday the athlete has run 22 of 40 km
- **THEN** the panel reads "Run 40 km a week", "22 km" and "18 km to go · On pace", filled 55% across with the notches a little ahead of the fill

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

### Requirement: Pause or skip from a goal's page
The Pause or skip strip SHALL open to a choice list: Keep counting, Skip this week (or month, or year, naming its dates and that the run carries on), and Pause, which shows an optional Until date. Pause several goals SHALL be offered from the Goals page's menu as a sheet (`goals/goal-pauses`).

#### Scenario: Choosing Pause
- **WHEN** the athlete chooses Pause and sets Jan 4
- **THEN** the goal is paused until Jan 4 and the strip's summary says so

### Requirement: The new goal form
New goal SHALL be offered from the Goals page's bar. The form SHALL show the kind, then the goal's fields for that kind, then for a volume or sessions goal a line comparing the target with the athlete's last 8 periods, then Who sees it as a choice list set to Only me, then a Say when it's met switch, off, whose line says what it shows ("The activity that meets it says "Weekly distance goal met", never the numbers.") and follows the goal's kind, measure and period as they change. It SHALL commit from the save bar, which names the goal and its audience ("Run 40 km a week · Only me") beside Add goal, and Cancel SHALL ask before dropping entered fields.

#### Scenario: Adding a goal
- **WHEN** the athlete enters Run, Distance, 40 km, Week and taps Add goal
- **THEN** the goal is saved as Only me with Say when it's met off, and appears in This week

#### Scenario: The switch's line follows the goal
- **WHEN** the athlete changes the measure from Distance to Moving time with Every set to Month
- **THEN** the switch's line reads "The activity that meets it says "Monthly moving time goal met", never the numbers."

### Requirement: The empty Goals page
With no goals, the Goals page SHALL show "Set your first goal" with a line that goals count activities as they come in and are Only me until the athlete chooses otherwise, then a strip per kind with an example ("Run 40 km a week"), each opening the new goal form at that kind. When the athlete's clubs have goals in progress, a From your clubs card SHALL follow, saying their activities already count and that joining follows their share, with a row per goal (the club's avatar, the goal's name, the club and how far it is, "39% there") and an outlined Join on each.

#### Scenario: First visit
- **WHEN** an athlete with no goals opens Goals
- **THEN** they see the kinds with examples and no This week card

#### Scenario: A club goal to join
- **WHEN** an athlete with no goals is a member of Wasatch Riders, whose "10,000 km in December" is in progress
- **THEN** From your clubs lists it with "Wasatch Riders · 39% there" and Join, and tapping Join puts it in the Club card

### Requirement: Goal tiles at the head of the feed
The athlete's own feed SHALL open with a Your goals heading and a row of goal tiles that scrolls sideways, while they have a goal in progress: one tile per goal in progress, this week's first, each with its name (a club goal's club), its value against the target and its bar or session marks. A mark SHALL have neither, since its best is not a share of its target: its tile SHALL show its best alone ("Now 248 W", "Best 4:05") over what is left ("12 W to go"), "Met" once reached, or "No attempt yet". A club goal's tile SHALL show the club's total against the club goal's target. Every tile SHALL be the same height. A goal met SHALL keep its tile until its period ends, a club goal until its last day. The feed's grey band SHALL split the tiles from what follows them. All SHALL open the Goals page and each tile its goal. No other feed SHALL show them.

#### Scenario: Feed with goals
- **WHEN** the athlete with three goals in progress opens their feed
- **THEN** it starts with three tiles before the first card

#### Scenario: A mark's tile
- **WHEN** the athlete has "FTP 260 W" in progress at 248 W
- **THEN** its tile reads "FTP 260 W", "Now 248 W" and "12 W to go", with no bar, as high as the tiles beside it

#### Scenario: A club goal's tile
- **WHEN** the athlete joined "10,000 km in December", at 3,920 km
- **THEN** its tile reads Wasatch Riders and "3,920 of 10,000 km" over its bar

### Requirement: A met goal's moment plays once a period
A met goal's tile SHALL show a full bar or every session mark, and a check, and SHALL be read as met. The first time the athlete sees a goal met in its period, its tile SHALL play a short moment while on screen: the bar fills to its end, or the last session's mark fills, then the check (a mark's with its "Met") lands, with one light haptic on a phone. After that the tile SHALL go straight to its met state for the rest of that period. With reduced motion it SHALL show the met state at once. Goals already met when a device first loads the athlete's goals SHALL NOT play it.

The device SHALL remember only which goals have played, with the start of the period each last played for, one entry per goal, and SHALL never send it anywhere. An entry SHALL be dropped once a successful load no longer serves its goal, never after a failed load, and all of them when the athlete signs out or leaves.

#### Scenario: Meeting the week's goal
- **WHEN** the athlete's run takes "Run 40 km a week" to 41 km and they open their feed twice
- **THEN** the first time its bar fills and a check lands, and the second time the tile is still, with a full bar and a check

#### Scenario: The next week
- **WHEN** the athlete meets the same goal the week after
- **THEN** its tile plays its moment once more

#### Scenario: Met again in the same week
- **WHEN** the athlete deletes the run that met the goal, then records another that meets it that week
- **THEN** the tile shows its bar short of the end between them, and the moment does not play again

#### Scenario: A tile out of view
- **WHEN** a goal was met but its tile is scrolled out of view
- **THEN** its moment waits until the tile is on screen

#### Scenario: Offline
- **WHEN** the athlete's goals fail to load
- **THEN** what has played is kept, and no moment plays again for it

### Requirement: Goals are native on every platform
The goal screens SHALL be drawn with the shared Compose UI on Android, desktop and web and natively in SwiftUI on iOS, with the same order, words and taps. Wide windows SHALL keep the Goals page one readable column. Every chart SHALL be read by assistive technology as one sentence ("Last 8 weeks: 40 km met 6 times"), and every panel and tile as its goal, value and target.

#### Scenario: Screen reader on This week
- **WHEN** a screen reader reaches the last 8 weeks tile
- **THEN** it reads "Last 8 weeks: 40 km met 6 times"

### Requirement: Say when it's met on a goal's page
A goal's page SHALL show the athlete a Say when it's met switch after Who sees it, with the line "On the activity that meets it, without numbers". Changing it SHALL save at once, and SHALL say that it applies to every met period, past ones included. Another viewer SHALL NOT see it.

#### Scenario: Turning it on
- **WHEN** the athlete turns on Say when it's met for "Run 40 km a week", met in seven past weeks
- **THEN** it saves, and the run that met each of those weeks shows the mark from the next read

### Requirement: The Goals page names the marked activity
When a goal in the This week card with Say when it's met on is met, the card SHALL say which activity shows its mark and to whom: its day and sport ("Saturday's run said so"), then that the mark shows on the activity's title to whoever can see it while the goal and its numbers keep the goal's visibility. Tapping it SHALL open the activity. Only the athlete SHALL be shown it.

#### Scenario: A met week
- **WHEN** alice's Only me "Run 40 km a week" is met by Saturday's run "Frosty river loop"
- **THEN** This week reads "Saturday's run said so", with ""Weekly distance goal met" shows on Frosty river loop to whoever can see that run. The goal and its numbers stay Only me."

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
