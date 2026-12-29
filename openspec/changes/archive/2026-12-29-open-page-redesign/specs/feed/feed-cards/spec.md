# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: An activity card opens with its picture`
- TO: `### Requirement: An activity card's picture runs edge to edge`

- FROM: `### Requirement: A card with nothing to picture opens with its author line`
- TO: `### Requirement: A card with nothing to picture goes straight to its figures`

- FROM: `### Requirement: An activity card's words and figures follow its picture`
- TO: `### Requirement: An activity card's order`

## MODIFIED Requirements

### Requirement: An activity card's picture runs edge to edge
An activity card SHALL show its picture under its title, edge to edge on a phone and as wide as the column otherwise:
- with a route, the page's mosaic: the route the large tile, up to two photos stacked beside it, the last showing how many more there are;
- with photos and no route, the photos (Photos beside an effort picture);
- with neither, its effort picture (`feed/effort-pictures`), its summary at its top, its drawing on a chart's grey panel (`feed/activity-page-layout`), or on the page for a workout's rows of sets.

#### Scenario: Ride with photos
- **WHEN** bob's feed shows alice's ride with a route and three photos
- **THEN** under her name and the ride's title, the route is the large tile, with two photos stacked beside it and "+1" on the second

#### Scenario: Dive with no route
- **WHEN** bob's feed shows mia's dive with no route and no photos
- **THEN** her card shows the dive's depth chart under its title and "Deepest 32.4 m" at its top

#### Scenario: Strength session with sets
- **WHEN** bob's feed shows alice's strength session with 8 sets and no photos
- **THEN** her card shows its sets picture under its title, with "8 sets · 4,120 kg" at its top

### Requirement: A card with nothing to picture goes straight to its figures
An activity card with no route or photos the viewer may see and no effort picture SHALL have no picture: its figures follow its title and description. When such a card has a single figure, that figure SHALL be set larger than a row's.

#### Scenario: Strength session
- **WHEN** a card shows a strength session with no route, photos, sets, heart rate or other data to picture
- **THEN** its figures follow its title, with no empty picture

#### Scenario: Time alone
- **WHEN** a card shows a mobility session with only a time of 30 minutes
- **THEN** "30:00" over "Time" is set larger than a figure in a row of three

### Requirement: An activity card's order
An activity card SHALL show, in order:
1. the author line (An activity card's author line);
2. a moderation notice its labels call for;
3. the sport icon and title;
4. a dive's site;
5. the description, cut to two lines;
6. its picture;
7. three figures, each value over its label, chosen per sport as `feed/activity-stats` says;
8. its highlights (The highlight line);
9. the goals it met (`goals/goal-met-marks`), on one line with a flag icon, in ink: the mark's words for one ("Weekly distance goal met"), and a count for more ("2 goals met");
10. the owner's locks;
11. the card's preview below the figures when the picture didn't take it (a run's splits with a route, a ski day's first runs);
12. the action row.

#### Scenario: Order on the card
- **WHEN** bob's feed shows alice's titled public ride with a route, done with carol
- **THEN** her card shows "Alice Moreno · 7:12 AM · with Carol" under Today, the ride icon and title, the mosaic, then distance, time and elevation, then the action row

#### Scenario: Run with splits and a route
- **WHEN** a card shows a run with a route and laps
- **THEN** the route is the card's picture and its splits sparkline shows under the figures

#### Scenario: A run that met a goal
- **WHEN** bob's feed shows alice's run that met her weekly distance goal
- **THEN** "Weekly distance goal met" shows under its figures with a flag, in ink and never amber

#### Scenario: A run that met two goals
- **WHEN** a card's run met a weekly distance goal and a weekly sessions goal
- **THEN** the line under its figures reads "2 goals met"

#### Scenario: A PR and a goal
- **WHEN** a card's run is a PR over 5 km and met a weekly distance goal
- **THEN** the 5 km PR shows under its figures, and "Weekly distance goal met" with its flag on the line under that

#### Scenario: A PR on a run with splits
- **WHEN** a card's run has a route, a splits preview and a PR over 5 km
- **THEN** the 5 km PR shows directly under its figures, and the splits after it, below their hairline

### Requirement: A post card's embeds
A post card's inset tonal tile SHALL show what the post embeds:
- a name proposal: the place's sport icon, "Name for segment Dog Hill", the proposed name, its status and totals, and the vote buttons (Vote for outlined, Against a text button: no action on a card is a filled button);
- a quote: the quoted post in a tonal tile, with no outline, with its own author line, or "Post unavailable" as `feed/quote-posts` says.

#### Scenario: Proposal post
- **WHEN** bob's feed shows his post proposing "Wiggly Woods" for Dog Hill, open with 4 up and 1 down
- **THEN** its card shows his text over a tile reading "Name for segment Dog Hill", "Wiggly Woods" and "Open for votes · 4 up · 1 down", with the vote buttons

### Requirement: Cards are native on iOS
On iOS every card SHALL be drawn natively in the shared card's order and words: the author line, the title, the picture edge to edge, the figures, the preview, and the action row, with the same taps.

#### Scenario: Native ride card
- **WHEN** alice's ride with a route and photos is listed on iOS
- **THEN** its native card shows her author line and title, the mosaic, three figures and the action row

## ADDED Requirements

### Requirement: Feed items sit on the page
An activity or post in a list SHALL have no container: no outline, fill or shadow. One grey band 10dp tall SHALL separate it from the next item, across the page on a phone and as wide as the items otherwise. When a day heading comes between two items, the band SHALL sit above the heading, and none SHALL come between a heading and its first item. An activity's title SHALL be set larger than its figures.

#### Scenario: Two rides in a day
- **WHEN** the feed lists two rides under Today on a phone
- **THEN** both sit on the page's ground with one grey band between them, and none under "Today"

#### Scenario: The next day
- **WHEN** the feed goes on from Today's last ride to Yesterday
- **THEN** a grey band closes Today, and "Yesterday" follows it with its first ride straight under

#### Scenario: On hover
- **WHEN** a pointer rests on an item that opens its page in a desktop window
- **THEN** the item takes the app's rounded highlight, which goes when the pointer leaves
