# Spec Delta

## MODIFIED Requirements

### Requirement: A post card shows the post and its counts
The post card SHALL show, laid out as `feed/feed-cards` says:
- the author and the text;
- for a post sharing a proposal, the segment or site, with its current name, and the proposal's name, status and totals, in an inset tile;
- for a quote, the quoted post as feed/quote-posts says, in an inset tile;
- one action row: like, comment, repost and quote, each an icon with its count, the like and repost filled in amber once the viewer gave one, and a menu for Report or Delete where the card offers them;
- "Reposted by" and the reposter above the author, when it's in the timeline through a repost.

#### Scenario: Counts on the card
- **WHEN** alice's post has two likes, three comments, one repost and one quote bob is shown
- **THEN** its card in bob's timeline shows 2 beside Like, 3 beside the comment icon, 1 beside Repost and 1 beside Quote

#### Scenario: Own repost
- **WHEN** bob reposted alice's post
- **THEN** the Repost icon on its card is filled in amber

### Requirement: A post card opens its segment
Tapping the segment or site on a post card SHALL open that segment or site screen, tapping the author or the reposter SHALL open their profile, tapping the quoted post SHALL open it, and tapping the comment count SHALL open the post's Comments screen. Tapping anywhere else on the card SHALL open the post page.

#### Scenario: Open from the card
- **WHEN** bob taps the segment named on alice's post card
- **THEN** the segment screen opens on that segment

#### Scenario: Open the post page
- **WHEN** bob taps alice's post card anywhere but the segment, the author, the reposter, the quoted post, a vote, the comment count, or the like, repost or quote button
- **THEN** the post page opens on that post

#### Scenario: Open the reposter
- **WHEN** carol taps "Reposted by bob" on a card in her timeline
- **THEN** bob's profile opens

#### Scenario: Open the comments
- **WHEN** bob taps the comment count on alice's post card
- **THEN** the post's Comments screen opens
