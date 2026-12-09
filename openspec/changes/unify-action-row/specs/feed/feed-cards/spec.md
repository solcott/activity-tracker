## MODIFIED Requirements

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

## ADDED Requirements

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
