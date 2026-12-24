# Spec Delta

## ADDED Requirements

### Requirement: A post's text may mention people and places
The text of a post that shares a name proposal SHALL take mentions (`feed/mentions`), and they SHALL be stored in the post's record beside its text, wherever the post is stored. Changing the post's audience SHALL keep them.

#### Scenario: Sharing a proposal
- **WHEN** alice shares her proposal with Followers and writes "@bob.test what do you think?", with bob picked from the list
- **THEN** the post in her `followers` space holds the text and bob's mention, and "@bob.test" is a link on its card

#### Scenario: Another audience
- **WHEN** she then changes the post to Public
- **THEN** the post in her repo holds the same text and mention

## MODIFIED Requirements

### Requirement: A post is stored by its audience
A post SHALL be a `feed.post` record with optional text, at most 1000 graphemes, the text's mentions, at most 20, and an embed. A Public post SHALL be in its author's repo, and a Followers or Mutuals post in the author's space for that tier. The AppView SHALL ignore a post in a `self` or `interactions` space.

#### Scenario: Followers post
- **WHEN** alice shares her proposal with Followers
- **THEN** a `feed.post` is written to her `followers` space, and her repo gains no post

#### Scenario: Post in self
- **WHEN** a `feed.post` appears in an athlete's `self` space
- **THEN** the AppView ignores it
