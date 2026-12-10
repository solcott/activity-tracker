# feed/post-page Specification

## Purpose

Defines the post page: the one place a post is shown with everything around it, including its live proposal card, who liked it and its comment threads, and how a viewer reaches it.

## Requirements

### Requirement: A post is served on its own
`feed.getPost` SHALL return one post's view, by URI, under the same rules as every other read of posts. A post the viewer may not see, one that isn't indexed, one whose proposal may not be shown to the viewer, and a quote the viewer isn't shown SHALL each be `NotFound`, with no way to tell them apart.

#### Scenario: Follower opens a Followers post
- **WHEN** bob, alice's effective follower, asks for her Followers post
- **THEN** he gets its view, with its proposal as it stands now and its counts

#### Scenario: Outside the audience
- **WHEN** carol, who doesn't follow alice, asks for that post
- **THEN** the answer is `NotFound`

#### Scenario: Proposal withdrawn
- **WHEN** alice deletes the proposal her post shares
- **THEN** asking for the post is `NotFound`

#### Scenario: Quote outside the quoted post's audience
- **WHEN** carol follows bob but not alice, and asks for bob's quote of alice's Followers post
- **THEN** the answer is `NotFound`

### Requirement: The post page shows the post and its comments
The post page SHALL show the post's card, with its proposal, votes and like, repost and quote buttons working as they do in the timeline, followed by its social card: the like, repost, quote and comment counts on one row (likes and reposts showing who gave them, quotes opening the quotes), which the card itself then leaves out, and the comments block.

#### Scenario: Loads
- **WHEN** bob opens alice's post page
- **THEN** he sees loading, then the card followed by its comments block

### Requirement: Loading the post page
The post page SHALL load in the content-loading pattern. A post that can't be loaded SHALL show its error with a retry, and a `NotFound` post SHALL show that the post isn't available.

#### Scenario: Gone
- **WHEN** alice withdraws her proposal while bob's link to the post page is still around, and bob opens it
- **THEN** the page says the post isn't available

#### Scenario: Offline
- **WHEN** bob opens a post page with no connection
- **THEN** he sees the error with a retry

### Requirement: The post page lists comments as the activity page does
The post page's comments block SHALL work as an activity page's, and the post's Comments screen SHALL work as an activity's:
- threads are listed a page at a time, oldest first, each with its first replies and the rest a page at a time;
- a failed page keeps what's listed;
- a sent comment or reply shows at once;
- deleting, hiding and unhiding show at once and hold on every page;
- Report, Block and Mute are offered on others' comments.

#### Scenario: Next page
- **WHEN** bob scrolls to the end of the first page of threads on a post's Comments screen
- **THEN** the next page is loaded and listed below it

#### Scenario: Reply shows at once
- **WHEN** bob replies to carol's comment on alice's post's Comments screen
- **THEN** his reply is listed at the end of carol's thread at once, and the comment count goes up by one there and on the post page

### Requirement: The post page lists who liked it
The post page SHALL show the post's like count in its action row. Tapping the count SHALL list the athletes who liked the post that the viewer is shown, from `feed.getLikes`, as for an activity; tapping the Like icon SHALL like or unlike the post.

#### Scenario: Likers
- **WHEN** bob taps the like count on alice's Followers post
- **THEN** he sees the effective followers of alice who liked it, and no one else

#### Scenario: Icon likes
- **WHEN** bob taps the Like icon on alice's post with 3 likes
- **THEN** it turns amber with 4, and no list opens

### Requirement: The post page lists who reposted it
The post page SHALL show the post's repost count in its action row and offer Repost as the card does. Tapping the count SHALL list the athletes who reposted the post that the viewer is shown, from `feed.getReposts`, as the likes list does; tapping the Repost icon SHALL repost or undo it.

#### Scenario: Reposters
- **WHEN** bob taps the repost count on alice's Followers post
- **THEN** he sees the effective followers of alice who reposted it, and no one else

#### Scenario: Own repost listed at once
- **WHEN** bob reposts alice's post on its page and then taps the repost count
- **THEN** he is listed, even before the AppView has indexed his repost

### Requirement: The post page lists quotes
The post page SHALL show the post's quote count in its action row and offer Quote as the card does. Tapping the count SHALL list the quotes of the post the viewer is shown, from `feed.getQuotes`, as post cards, newest first, a page at a time, in the content-loading pattern, with an empty state when there are none; tapping the Quote icon SHALL start a quote.

#### Scenario: Quotes
- **WHEN** bob taps the quote count on alice's Followers post
- **THEN** he sees the quotes of it he may see, as cards, newest first

#### Scenario: Own quote listed at once
- **WHEN** bob quotes alice's post from its page and then taps the quote count
- **THEN** his quote is listed first, even before the AppView has indexed it

### Requirement: The post page is native on iOS
On iOS the post page SHALL be drawn natively in the shared page's words and order: the post's native card, a failed action, the action row with the likers and reposters lists once shown, and the comments block (the preview or "Loading comments…", View all and Add a comment), which opens the native Comments screen. A post the AppView doesn't serve SHALL say it isn't available.

#### Scenario: Opening a post
- **WHEN** alice opens bob's post on iOS
- **THEN** she sees loading, then the native card followed by its action row and comments block, and "View all" opens the native Comments screen

#### Scenario: Gone
- **WHEN** alice opens a post on iOS that the AppView no longer serves her
- **THEN** the page says the post isn't available

### Requirement: The quotes list is native on iOS
On iOS a post's quotes SHALL be listed natively, as native post cards, newest first, a page at a time, in the content-loading pattern, with the empty message when there are none and the unavailable message once the quoted post is gone for the viewer.

#### Scenario: Quotes on iOS
- **WHEN** alice taps Show quotes on a post with two quotes she may see, on iOS
- **THEN** she sees both as native cards, newest first

### Requirement: The post page is a page of cards
The post page SHALL lay out as the activity page does: the post's card (its author line, text and the proposal or quote tile, as `feed/feed-cards` draws it, without an action row), then the social card, 12dp apart, in one column at the readable width at every window width. The social card SHALL be the activity page's: the action row, the comments preview, View all and Add a comment. The page SHALL show each action once.

#### Scenario: Post page on a phone
- **WHEN** bob opens alice's post proposing "Wiggly Woods"
- **THEN** he sees her post card with the proposal tile and its votes, then a social card whose action row reads Like, Comment, Repost, Quote, ⋯ with their counts, the first two comments, View all and Add a comment

#### Scenario: Post page in a wide window
- **WHEN** bob opens the same post in an Expanded window
- **THEN** both cards sit in one centred column at the readable width

### Requirement: The quotes list draws feed cards
The quotes list SHALL draw each quote as the post card `feed/feed-cards` describes, in one column at the readable width.

#### Scenario: Quotes
- **WHEN** bob opens the quotes of alice's post, which has two he may see
- **THEN** he sees two post cards, each with the quoted post in its inset tile
