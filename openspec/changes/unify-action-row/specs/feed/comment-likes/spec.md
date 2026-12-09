## MODIFIED Requirements

### Requirement: An athlete can like a comment
A viewer SHALL be able to like and unlike any listed comment or reply on an activity or a post that isn't their own and isn't hidden, from the Comments screen. A like on a comment SHALL be a `feed.like` record naming the comment, stored in the giver's repo when the comment's effective tier (the narrower of its subject's visibility and its audience) is public, and in their interactions space otherwise. Liking SHALL show at once, before the AppView indexes it.

#### Scenario: Like a comment
- **WHEN** a viewer likes a public comment with 2 likes
- **THEN** its row shows it liked with 3 at once, and a like naming the comment is written to the viewer's repo

#### Scenario: Comment on a followers activity
- **WHEN** a viewer likes a comment on an activity whose visibility is Followers
- **THEN** the like is written to the viewer's interactions space, not their repo

#### Scenario: Own comment
- **WHEN** a viewer looks at their own comment
- **THEN** its row shows its like count, with no button to like it

## ADDED Requirements

### Requirement: A comment's Like follows the action row
A comment's Like SHALL be the first action in its row and follow the shared action row's rules (`feed/feed-cards`): filled and amber once the viewer gave it, otherwise its icon and count in ink muted, and its count hidden at zero.

#### Scenario: Liked comment
- **WHEN** a viewer has liked a comment with 3 likes
- **THEN** its Like is filled and amber with 3, and is read as "Like, 3 likes" and selected

#### Scenario: Comment nobody liked
- **WHEN** a viewer looks at someone else's comment with no likes
- **THEN** its row shows the Like icon with no number
