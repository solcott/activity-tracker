# feed/feed-cards Specification

## Purpose

Says how an activity or a post is drawn as a card wherever the app lists one: an activity card opens with its picture (the mosaic of route and photos, or the sport's chart), then who, what, the figures and one action row; a post card is compact and nests what it carries; and the feed lists them in one column under day headings.

## Requirements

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

### Requirement: An activity card's mosaic size and hidden photos
An activity card's mosaic SHALL be 200dp tall (200pt on iOS) and 280dp (280pt) once the card is at least 480dp wide. Blurred photos, their reveal and a taken-down activity's placeholders SHALL work in the picture as they do on the activity's page.

#### Scenario: Wide window
- **WHEN** the same ride's card is drawn 720dp wide in an Expanded window
- **THEN** its mosaic is 280dp tall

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

### Requirement: An activity card's author line
An activity card's author line SHALL show the avatar, the name, then muted, the start and whom it was done with ("Today at 7:12 AM · with Carol"), and the visibility badge when it isn't public. In the feed, under a day heading that names its day, a card SHALL give only the time ("7:12 AM · with Carol"), and one from another day than its heading its day too; a start served as a day alone keeps its day. A post card SHALL do the same.

#### Scenario: Under its day's heading
- **WHEN** alice's ride at 7:12 AM is under the feed's Yesterday heading
- **THEN** its author line reads "Alice Moreno · 7:12 AM", and on her profile "Yesterday at 7:12 AM"

#### Scenario: Followers ride done together
- **WHEN** alice's profile shows bob her Followers ride, done with carol
- **THEN** its author line reads "Alice Moreno · Today at 7:12 AM · with Carol" with the Followers badge

### Requirement: Labels on an activity card
A label that hides the activity SHALL still hide its card as today, and a warning notice SHALL show before the card's picture is revealed.

#### Scenario: Warning label
- **WHEN** bob's feed shows an activity with a warning label
- **THEN** its card shows the warning notice, and the picture stays hidden until he reveals it

### Requirement: A card's actions are one quiet row
A card SHALL end in one row of actions, each an icon and its count:
- an activity card: Like (on others' activities only, filled in amber once the viewer gave one) with the like count, and the comment count;
- a post card: Like, the comment count, Repost (filled in amber once the viewer reposted) and Quote, each with its count;
- on either, the comment count opens the subject's Comments screen.

The row SHALL follow the shared action row's order, colour, count and label rules below.

#### Scenario: Liked ride
- **WHEN** bob's feed shows alice's ride with 5 likes, one of them his, and 2 comments
- **THEN** its row shows a filled amber Like with 5 and the comment icon with 2 in ink muted

#### Scenario: Comment count opens comments
- **WHEN** bob taps the comment count on alice's ride card
- **THEN** the ride's Comments screen opens

#### Scenario: Own activity
- **WHEN** alice's feed shows her own ride
- **THEN** its row shows the like count without a Like button

### Requirement: A non-public activity's card offers Like
A non-public activity's card SHALL show Like and its counts as a public one does (`feed/activity-visibility`).

#### Scenario: Followers ride
- **WHEN** bob's feed shows alice's Followers ride with 3 likes
- **THEN** its row shows Like with 3 and the comment count, as a public ride's does

### Requirement: A card's action row ends in its menu
A card's action row SHALL end in a trailing menu with what the card offers beyond its actions (Report on someone else's post, Delete on the viewer's own quote). No action SHALL be a filled button.

#### Scenario: Someone else's post
- **WHEN** bob's feed shows sam's post
- **THEN** its action row ends in a menu offering Report, and none of its actions is a filled button

### Requirement: A post card nests what it carries
A post card SHALL have no picture head. It SHALL show the author line (the name, then muted when it was written, "Today at 7:12 AM", and the visibility badge when it isn't public, as an activity card's), the post's text, whole and with its mentions as links (`feed/mentions`), and what it embeds as an inset tonal tile (A post card's embeds).

A post in the timeline through a repost SHALL say "Reposted by" and the reposter in a muted line above its author line.

#### Scenario: Repost
- **WHEN** alice reposted sam's post and bob's feed shows it
- **THEN** the card starts with "Reposted by Alice Moreno", then sam's author line and text

### Requirement: A post card's embeds
A post card's inset tonal tile SHALL show what the post embeds:
- a name proposal: the place's sport icon, "Name for segment Dog Hill", the proposed name, its status and totals, and the vote buttons (Vote for outlined, Against a text button: no action on a card is a filled button);
- a quote: the quoted post in a tonal tile, with no outline, with its own author line, or "Post unavailable" as `feed/quote-posts` says.

#### Scenario: Proposal post
- **WHEN** bob's feed shows his post proposing "Wiggly Woods" for Dog Hill, open with 4 up and 1 down
- **THEN** its card shows his text over a tile reading "Name for segment Dog Hill", "Wiggly Woods" and "Open for votes · 4 up · 1 down", with the vote buttons

### Requirement: Day headings name each day of the feed
The feed SHALL put a heading over the first item of each day ("Today", "Yesterday" or the date), outside the cards and above them, in the order `feed/timeline-order` gives: an item from a later day than the heading above it stays under that heading.

#### Scenario: Two days
- **WHEN** bob's feed holds three items from today and two from yesterday
- **THEN** "Today" heads the first three cards and "Yesterday" the next two

#### Scenario: Late upload
- **WHEN** a ride from three days ago was uploaded today and sits after yesterday's items by feed position
- **THEN** it is listed under the heading above it, and no earlier day is opened for it

### Requirement: The feed is one column at every width
The feed, a profile's activities and posts, a post's quotes and an import batch SHALL list their cards in one column at every window width, no wider than the readable list width (720dp), with the navigation beside it. A wider window SHALL NOT put cards side by side. Only the own feed SHALL add a side column beside its cards (below); the other lists stay centred on Android, desktop and iOS.

#### Scenario: Desktop window
- **WHEN** the athlete opens a profile's activities in a 1440dp-wide desktop window
- **THEN** the cards are one centred column no wider than 720dp, with the sidebar beside it

### Requirement: Cards are native on iOS
On iOS every card SHALL be drawn natively in the shared card's order and words: the author line, the title, the picture edge to edge, the figures, the preview, and the action row, with the same taps.

#### Scenario: Native ride card
- **WHEN** alice's ride with a route and photos is listed on iOS
- **THEN** its native card shows her author line and title, the mosaic, three figures and the action row

### Requirement: Every action row keeps one order
Every row of social actions (a card's, a subject page's, a comment's, a club thread's) SHALL list its actions in one order: Like, Comment or Reply, Repost, Quote, then the trailing ⋯ menu. A row SHALL leave out an action its subject doesn't offer, and SHALL NOT reorder the rest.

#### Scenario: Post page and its card agree
- **WHEN** bob opens alice's post after seeing its card in the feed
- **THEN** the page's actions read Like, Comment, Repost, Quote, ⋯, as the card's do

#### Scenario: Activity has no repost
- **WHEN** bob's feed shows alice's ride
- **THEN** its row reads Like, then Comment, with no gap where Repost would be

### Requirement: Only a given like or repost is amber
In every action row, a Like the viewer gave and a Repost the viewer made SHALL be filled and drawn in amber with their counts. Every other icon and count SHALL be drawn in ink muted. No action icon or count SHALL be drawn in the brand violet.

#### Scenario: Like count on a page
- **WHEN** bob opens alice's activity page, which has 3 likes, none his
- **THEN** the Like icon and the 3 are in ink muted, not violet

#### Scenario: Reposted post
- **WHEN** bob has reposted alice's post
- **THEN** its Repost icon and count are filled in amber, and its Like, Comment and Quote are in ink muted

### Requirement: An action's count hides at zero
In every action row, an action whose count is zero SHALL show its icon alone. A count of one or more SHALL show beside its icon.

#### Scenario: New post
- **WHEN** bob's feed shows sam's post with no likes, comments, reposts or quotes
- **THEN** its row shows the four icons with no numbers

#### Scenario: First like
- **WHEN** bob likes sam's post with no likes
- **THEN** its Like turns amber and shows 1 at once

### Requirement: An action's label gives its name, count and state
Each action in a row SHALL be read by assistive technology as one control whose label gives the action's name, its count when above zero, and whether the viewer gave it, such as "Like, 3 likes", marked selected once given, or "Repost". A count that opens a list SHALL be its own control, read as its count with what a tap opens, such as "3 likes" and "Show likes".

#### Scenario: Liked post read aloud
- **WHEN** a screen reader reaches the Like on a post with 3 likes, one of them the viewer's
- **THEN** it reads "Like, 3 likes" as a selected button

### Requirement: A card shown without actions draws none
A card drawn where its actions don't apply (a dive site's dives, a moderation report's subject, an import preview) SHALL draw no action row and no control that looks tappable but does nothing.

#### Scenario: Dive site on iOS
- **WHEN** alice opens a dive site's page on iOS, listing two dives
- **THEN** neither dive's card shows a comment or like control

### Requirement: The own feed opens with the athlete's week
The athlete's own feed SHALL show the Your week card (`ui/app-shell`) as its first item on desktop, above the day headings and cards, scrolling with them. On Android and iOS the feed's sky SHALL hold the week instead (`ui/phone-sky`). The web's feed SHALL NOT show it.

#### Scenario: The feed's first item
- **WHEN** the athlete opens their feed on desktop
- **THEN** the Your week card comes before the first day heading

#### Scenario: Filtered feed
- **WHEN** the athlete narrows their feed to rides this year
- **THEN** the week (the card, or the sky on Android and iOS) still heads it, showing the whole week, not only rides

### Requirement: The wide feed has a side column
When the own feed's content is wide (from 840dp wide and 500dp tall, or 840 points on iPad), a side column SHALL stand beside its cards, 400dp wide on Android, desktop and iOS. On the apps it SHALL hold Coming up, then Find athletes. It SHALL scroll on its own, beside the list. Under that width there SHALL be no side column and nothing it holds SHALL move into the list. The athlete's week SHALL stay at the head of the feed and SHALL NOT be repeated in the column.

#### Scenario: iPad in landscape
- **WHEN** the athlete opens the feed on an 11-inch iPad in landscape with the sidebar shown
- **THEN** the week heads the feed, the cards fill the left, and Coming up and Find athletes stand in a column on the right

#### Scenario: A phone
- **WHEN** the athlete opens the feed on a phone
- **THEN** there is no side column, and no Coming up or Find athletes card in the list

### Requirement: Coming up
The Coming up card SHALL list the next events across the athlete's clubs, up to three, each as its day and date, its name and its club, opening the event's page. While none are coming up it SHALL say "No events coming up in your clubs", and with no clubs it SHALL NOT show. A failure to load SHALL show the shared error with Retry in the card.

#### Scenario: Three events
- **WHEN** the athlete's clubs have a group run Saturday, hill repeats Tuesday and a night dive on the 20th
- **THEN** Coming up lists them in that order, and tapping the night dive opens its page

#### Scenario: No clubs
- **WHEN** the athlete belongs to no club
- **THEN** the column shows only Find athletes

### Requirement: Find athletes
The Find athletes card SHALL hold a search field reading "Search by name or handle" and the line "Follow athletes to see their activities here." Submitting a non-blank query SHALL open the Find athletes page over the feed showing results for it.

#### Scenario: Searching from the column
- **WHEN** the athlete types "sam" in Find athletes and presses Return
- **THEN** Find athletes opens over the feed showing results for "sam"

### Requirement: A climb's card shows its hardest send
An activity card for a climb whose ticks the viewer may see, with at least one send, SHALL show the hardest send's grade as its first figure, labelled "Hardest", in place of distance, and the tick count as "Routes" when the sport's figures leave room. A climb with ticks but no send, or whose ticks the viewer may not see, SHALL show the sport's usual figures.

#### Scenario: Alice's climb in the feed
- **WHEN** bob's feed shows alice's climb with three sends, the hardest 5.11c, and he may see its ticks
- **THEN** its figures read 5.11c Hardest, 3 Routes and the time

#### Scenario: Ticks hidden
- **WHEN** a viewer not admitted to the climb's Ticks tier sees its card
- **THEN** the card shows the sport's usual figures and nothing of its ticks

### Requirement: An activity card names its venue
An activity card SHALL show the venue its activity visited where it shows a dive's site, under the title: the steel swatch with the venue's lead facility glyph and the venue's name. It SHALL show it only when the viewer may see the visit, at the narrowest of the activity's visibility and its Map category's.

#### Scenario: Pool swim at a venue
- **WHEN** bob's feed shows alice's Public pool swim with Map Public and a visit to Northwest Aquatics
- **THEN** the card shows "Northwest Aquatics" with the steel swatch under its title

#### Scenario: Map narrower than the viewer
- **WHEN** carol, who doesn't follow alice, sees the same swim with Map at Followers
- **THEN** the card names no venue

### Requirement: A card's photos are announced by their descriptions
Each photo in an activity card's mosaic SHALL be read by a screen reader by its description, or, without one, by its place among the activity's photos and the activity's title ("Photo 1 of 3 of Morning ride"). The tile showing how many more photos there are SHALL add that count after its label.

#### Scenario: Described card photo
- **WHEN** a screen reader reaches the first photo on alice's ride card, described "Summit cairn at dusk"
- **THEN** it reads "Summit cairn at dusk"

#### Scenario: Last tile
- **WHEN** it reaches the second photo of four, which shows "+2", with no description
- **THEN** it reads "Photo 2 of 4 of Morning ride" and then that there are 2 more

### Requirement: An activity card's description colours its mentions
The mentions in the two lines of description an activity card shows SHALL be coloured and SHALL NOT be links (`feed/mentions`, A text cut short colours its mentions), so the card stays one target.

#### Scenario: A description with a mention
- **WHEN** a card's description reads "Great lap with @carol.test"
- **THEN** "@carol.test" is in the links' colour, and tapping it opens the activity

### Requirement: Photos beside an effort picture
In a mosaic with photos, no route and an effort picture, the first photo SHALL take the large tile and the effort picture a small tile beside it, with its title and no caption. With more photos, the second SHALL stack above the effort picture and show how many more there are. Without an effort picture the photos SHALL fill the mosaic.

#### Scenario: One photo
- **WHEN** a card shows a strength session with sets and one photo
- **THEN** the photo is the large tile and the sets picture stands beside it

#### Scenario: Four photos
- **WHEN** the same session has four photos
- **THEN** the first is the large tile, and the second, showing "+2", stands above the sets picture

### Requirement: An effort picture shows once on a card
A card whose effort picture is in its head or mosaic SHALL NOT show it again under its figures. With a route the viewer may see, a card SHALL show runs, splits or depth under its figures as its preview, and power or heart rate there only when the athlete chose it.

#### Scenario: Dive with a photo
- **WHEN** a card shows a dive with one photo and a depth profile
- **THEN** its depth is a tile beside the photo, and nothing repeats it under the figures

#### Scenario: Outdoor run with heart rate
- **WHEN** a card shows a run with a route, heart rate and no laps, and the athlete chose nothing
- **THEN** the card shows the route and no heart rate chart

### Requirement: The highlight line
An activity card SHALL show at most one line of highlights (`feed/activity-highlights`): the one that leads for the viewer, then in muted ink how many more there are that the line doesn't name ("3 more"). With none, it SHALL show no line and leave no gap. The line SHALL NOT be tappable apart from the card.

#### Scenario: Fast run
- **WHEN** bob's feed shows alice's run with PRs over 5 km in 21:40 and 1 mile, and on two segments
- **THEN** the line reads "PR", "5 km in 21:40" and "3 more"

#### Scenario: Segment PRs and a first visit
- **WHEN** a card's ride has three segment PRs and a first visit to a pass
- **THEN** the line reads "PR", "3 segments" and "1 more"

#### Scenario: Card with an effort picture
- **WHEN** a climb's card opens with a picture instead of a map and holds a new hardest send
- **THEN** "New hardest send" shows under its figures, in the same place as on a card with a map

### Requirement: A record leads the line with a badge
A record on the highlight line SHALL lead with the solid ink badge and trophy a segment PR has on the activity page: "PR" then "5 km in 21:40", "PR" then a lone segment's name or "3 segments", or "New hardest send". A first visit SHALL show a summit icon and "First time on Mount Olympus" with no badge. Nothing on the line SHALL be amber.

#### Scenario: One segment PR
- **WHEN** a card's ride has one PR, on Rattler, and nothing else
- **THEN** the line reads "PR" and "Rattler"

#### Scenario: First summit
- **WHEN** a card's hike is a first visit to Mount Olympus
- **THEN** the line reads "First time on Mount Olympus" with a summit icon and no badge

### Requirement: The highlight line reads whole
A long name on the highlight line SHALL wrap and never be cut off, and a screen reader SHALL read the line as one phrase.

#### Scenario: Large text
- **WHEN** the largest text size is set and the segment's name is long
- **THEN** the badge stands above the name, and the whole name shows

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the line "PR", "5 km in 21:40", "3 more"
- **THEN** it reads one phrase, "5 km PR in 21:40, 3 more"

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
