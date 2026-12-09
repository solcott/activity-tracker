## MODIFIED Requirements

### Requirement: The subject's page shows a comments block
An activity's page and a post's page SHALL show one social card near the top: the subject's action row (`feed/feed-cards`); under it a preview of comments, "View all" at the end while there are more, and an "Add a comment" row. The comment count SHALL show once, in the action row. The page SHALL NOT list the threads or hold a comment field itself.

#### Scenario: Activity with comments
- **WHEN** a viewer opens an activity with 14 comments
- **THEN** its page shows the comment icon with 14 in the action row, a preview, "View all" and "Add a comment", and no threaded list

#### Scenario: No comments
- **WHEN** a viewer opens an activity with no comments
- **THEN** its page shows the comment icon with no number and "Add a comment", with no preview and no "View all"

### Requirement: The Comments screen draws each thread as a card
The Comments screen SHALL list each top-level comment and its replies as one card of rows, cards 12dp apart, in one column at the readable width at every window width:
- the top-level comment fills the card's first row: the avatar, the author and when it was written, the text, then its Like, Reply and menu;
- its replies follow in the same card, indented under it and split from it and each other by hairlines.

#### Scenario: Thread with a reply
- **WHEN** bob opens the Comments screen of alice's post, where carol's comment has bob's reply and dan's comment has none
- **THEN** he sees two cards: carol's comment with bob's reply indented under it, and dan's comment alone

#### Scenario: Wide window
- **WHEN** bob opens the same Comments screen in an Expanded window
- **THEN** the thread cards sit in one centred column at the readable width, with the field at the foot of that column

## ADDED Requirements

### Requirement: On a subject's page a count opens its list
In a subject page's action row, tapping an action's icon SHALL act (like, repost, quote, comment) and tapping its count SHALL open its list (who liked, who reposted, the quotes, the Comments screen). The two SHALL be separate targets.

#### Scenario: Likers from the activity page
- **WHEN** a viewer taps the like count on an activity's page
- **THEN** the list of athletes who liked it opens, and the activity's like is unchanged

### Requirement: Reply is a quiet labelled action
A comment's Reply SHALL be an icon with the word "Reply", drawn in ink muted after the comment's Like and before its menu, never in violet and never first.

#### Scenario: A comment's actions
- **WHEN** bob reads carol's comment with 2 likes, none his
- **THEN** its row reads Like with 2, then Reply, then ⋯, all in ink muted and none in violet
