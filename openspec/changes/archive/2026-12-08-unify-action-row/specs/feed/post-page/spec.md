## MODIFIED Requirements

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

### Requirement: The post page is a page of cards
The post page SHALL lay out as the activity page does: the post's card (its author line, text and the proposal or quote tile, as `feed/feed-cards` draws it, without an action row), then the social card, 12dp apart, in one column at the readable width at every window width. The social card SHALL be the activity page's: the action row, the comments preview, View all and Add a comment. The page SHALL show each action once.

#### Scenario: Post page on a phone
- **WHEN** bob opens alice's post proposing "Wiggly Woods"
- **THEN** he sees her post card with the proposal tile and its votes, then a social card whose action row reads Like, Comment, Repost, Quote, ⋯ with their counts, the first two comments, View all and Add a comment

#### Scenario: Post page in a wide window
- **WHEN** bob opens the same post in an Expanded window
- **THEN** both cards sit in one centred column at the readable width
