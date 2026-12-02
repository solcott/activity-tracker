# Spec Delta

## ADDED Requirements

### Requirement: The post page is a page of cards
The post page SHALL lay out as the activity page does: the post's card (its author line, text and the proposal or quote tile, as `feed/feed-cards` draws it, without the action row's counts), then the social card, 12dp apart, in one column at the readable width at every window width. The social card SHALL be the activity page's: the counts row, the comments preview, View all and Add a comment.

#### Scenario: Post page on a phone
- **WHEN** bob opens alice's post proposing "Wiggly Woods"
- **THEN** he sees her post card with the proposal tile and its votes, then a social card with the like, comment, repost and quote counts, the first two comments, View all and Add a comment

#### Scenario: Post page in a wide window
- **WHEN** bob opens the same post in an Expanded window
- **THEN** both cards sit in one centred column at the readable width

### Requirement: The quotes list draws feed cards
The quotes list SHALL draw each quote as the post card `feed/feed-cards` describes, in one column at the readable width.

#### Scenario: Quotes
- **WHEN** bob opens the quotes of alice's post, which has two he may see
- **THEN** he sees two post cards, each with the quoted post in its inset tile
