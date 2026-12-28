# feed/effort-pictures Specification

## Purpose

Gives an activity with no route to show a picture drawn from its own data, the same on its feed card and its page, and says what each picture draws, what small summaries it is drawn from and who may see them.

## Requirements
### Requirement: One effort picture per activity
An activity SHALL have at most one effort picture, the first it has data for in this order: sets, pool lengths, climbed routes, a ski day's runs, depth, splits, power, heart rate. The feed card, the activity page and the import preview SHALL choose it by the same rule.

#### Scenario: Strength session with heart rate
- **WHEN** a strength session has sets and heart rate
- **THEN** its effort picture is its sets, on its card and on its page

#### Scenario: Yoga with heart rate
- **WHEN** a yoga session has only heart rate
- **THEN** its effort picture is its heart rate

#### Scenario: Indoor ride with power
- **WHEN** an indoor ride has power and heart rate and no laps
- **THEN** its effort picture is its power

### Requirement: Only real data is pictured
An effort picture SHALL be drawn only from data recorded for that activity. An activity with none SHALL have no picture, and SHALL NOT show stock art, a sport illustration or an empty tile in its place.

#### Scenario: Manual entry
- **WHEN** a mobility session entered by hand has only a time
- **THEN** neither its card nor its page shows a picture

### Requirement: A viewer's picture uses only what they may see
The effort picture SHALL be chosen from the data the viewer was served. When the first kind is hidden from them, the next kind they may see SHALL be shown, with no sign that another was hidden.

#### Scenario: Hidden power
- **WHEN** bob opens alice's Public indoor ride whose Power is Only me and whose Heart rate is Public
- **THEN** he sees her heart rate as its picture, and she sees her power

#### Scenario: Everything hidden
- **WHEN** a yoga session's Heart rate is Only me and it has nothing else to draw
- **THEN** other viewers see no picture

### Requirement: The athlete chooses the picture
The athlete's feed card choice SHALL offer Automatic, each kind the activity has data for, and None. A chosen kind SHALL be the picture on the card and the page. None SHALL leave the picture off the card only.

#### Scenario: Heart rate over sets
- **WHEN** alice picks Heart rate for a strength session with sets
- **THEN** its card and its page open with her heart rate

#### Scenario: None
- **WHEN** alice picks None for a strength session with sets
- **THEN** its card has no picture, and its page opens with its sets

### Requirement: Sets picture
The sets picture SHALL show one row per exercise, in the order first done: its name, a block per active set as long as its weight, and its sets, reps and heaviest weight. Reps SHALL be left out when its sets differ. With no weights at all, blocks SHALL be as long as the reps. A set with no weight among weighted ones, or no reps where blocks show reps, SHALL be a short outlined block. The caption SHALL give the set count and, when known, the total weight in the viewer's units.

#### Scenario: Weighted session
- **WHEN** a session has squats at 80, 90 and 90 kg and rows at 50 and 50 kg, 10 reps each
- **THEN** a Squat row shows three blocks and "3 × 10 · 90 kg", a Row row shows two shorter ones and "2 × 10 · 50 kg", and the caption reads "5 sets · 3,600 kg"

#### Scenario: Bodyweight session
- **WHEN** a session's sets have reps and no weights
- **THEN** its blocks are as long as their reps, and neither its rows nor its caption give a weight

#### Scenario: Circuit
- **WHEN** a session goes round squats and rows three times
- **THEN** it shows one Squat row and one Row row of three blocks each

#### Scenario: A hold among bodyweight sets
- **WHEN** a session has 20 push-ups and a 45-second plank, with no weights
- **THEN** the Plank row shows one short outlined block and "1 set"

### Requirement: Long sessions fold their exercises
The sets picture SHALL show up to four exercises on a card and up to eight on the activity page, then say how many more there are. A long exercise name SHALL wrap, and the blocks of every row SHALL start at the same place.

#### Scenario: Six exercises
- **WHEN** a card shows a session of six exercises
- **THEN** it shows the first four rows and "and 2 more"

### Requirement: Sets beside a photo are bars
Where the sets picture takes a mosaic's small tile, it SHALL show one bar per set, as tall as the weight or reps its row's block would be long, grouped by exercise with no names.

#### Scenario: Strength session with a photo
- **WHEN** a card shows a photo of a session of three exercises
- **THEN** the tile beside it shows three groups of bars under "Sets"

### Requirement: Lengths picture
The lengths picture SHALL show one bar per swum length in order, taller for a faster length, with a gap wherever the swimmer rested. Its caption SHALL give the number of lengths and the pool's length.

#### Scenario: Swim in groups
- **WHEN** a swim of 40 lengths of a 25 m pool has a rest after the 8th and the 16th
- **THEN** its bars stand in groups of 8, 8 and 24, captioned "40 × 25 m"

### Requirement: Routes picture
The routes picture SHALL show each climbed route as a line rising from the ground to a mark at the height of its grade, left to right in the order climbed. A send SHALL be a solid line with a filled mark and an attempt a dashed line with a hollow one, so neither depends on colour. Up to nine routes SHALL each be labelled with their grade while every label has room; with more, or where labels would collide (large text), only the hardest SHALL be. The caption SHALL say how many were sent.

#### Scenario: Mixed day
- **WHEN** a climb has five sends and one attempt at 5.12a
- **THEN** the picture shows five solid lines and one dashed line topped by a hollow mark labelled 5.12a, captioned "5 of 6 sent"

#### Scenario: Many routes
- **WHEN** a climb has 14 routes, the hardest 5.11c
- **THEN** all 14 are drawn and only the 5.11c is labelled

#### Scenario: Ticks hidden
- **WHEN** a viewer isn't admitted to the climb's Ticks tier
- **THEN** no routes picture is shown to them

### Requirement: Runs picture
A ski or snowboard day's runs picture SHALL show one bar per run in order, as tall as its descent. Its caption SHALL give the number of runs and their total descent in the viewer's units.

#### Scenario: Day without a route
- **WHEN** a ski day whose Map is hidden from the viewer has 3 runs of 400, 300 and 300 m
- **THEN** its picture shows three bars, the first the tallest, captioned "3 runs · 1,000 m"

### Requirement: Heart rate and power pictures
The heart rate and power pictures SHALL show the reading over the activity's elapsed time as one line, broken where nothing was recorded, captioned with the maximum the viewer may see.

#### Scenario: Strap dropped out
- **WHEN** a session has no heart rate for ten minutes in the middle
- **THEN** its line breaks over those minutes and isn't drawn at zero

### Requirement: Effort pictures follow the brand's colours
Effort pictures SHALL be drawn in the brand's chart colour on the tonal tile, in light and dark. They SHALL NOT use the trail rating colours or the kudos colour.

#### Scenario: Climb grades
- **WHEN** a climb's routes picture shows easy and hard routes
- **THEN** every mark is the chart colour, and none is green, blue, black or amber

### Requirement: An effort picture is read as one image
A screen reader SHALL read an effort picture as one image whose label names its kind and says its caption. At large text sizes its title and caption SHALL wrap rather than be cut off.

#### Scenario: Sets read aloud
- **WHEN** a screen reader reaches the picture of a session of 8 sets totalling 4,120 kg
- **THEN** it reads "Sets, 8 sets, 4,120 kg" as one image

### Requirement: Activities carry picture summaries
Saving, combining or trimming an activity SHALL write on its record small summaries of its sets, pool lengths, heart rate and power, for each it has. A summary SHALL hold at most 60 sets, 200 lengths, or 60 readings. A longer swim SHALL merge neighbouring lengths evenly, so its picture still spans the swim.

#### Scenario: Imported workout
- **WHEN** alice imports a strength workout of 8 sets with heart rate
- **THEN** her record carries the 8 sets and a heart rate summary, and a follower's feed draws its picture without loading its charts

#### Scenario: Trimmed session
- **WHEN** alice trims the last 20 minutes off a yoga session
- **THEN** its heart rate summary covers only what is left

### Requirement: A summary has its source's audience
A heart rate summary SHALL be in the Heart rate category and a power summary in the Power category. A set summary, its count and its total weight SHALL be in the Sets category. Length summaries SHALL be core. No summary SHALL be stored wider than the data it was made from: where lengths are stored narrower than their activity, no summary of them SHALL be written.

#### Scenario: Heart rate for followers
- **WHEN** alice publishes a Public yoga session with Heart rate set to Followers
- **THEN** its public record holds no heart rate summary, and her followers see the picture

#### Scenario: Narrowed later
- **WHEN** alice changes that session's Heart rate to Only me
- **THEN** its heart rate summary moves with the rest of its heart rate, and nobody else sees the picture

#### Scenario: Sets for followers
- **WHEN** alice publishes a Public strength session with Sets set to Followers
- **THEN** its public record holds no set summary, count or total weight, and her followers see the sets picture

### Requirement: Summaries from other clients are bounded
The AppView SHALL serve no more of a summary than its limits allow and SHALL NOT serve negative values. An activity whose summary can't be read SHALL still be served, without it.

#### Scenario: Oversized list
- **WHEN** a record from another client carries 5,000 lengths
- **THEN** the AppView serves at most 200 of them
