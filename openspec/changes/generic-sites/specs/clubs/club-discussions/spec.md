# Spec Delta

## MODIFIED Requirements

### Requirement: A thread is a member's record in the discussion space
A thread SHALL be a `club.thread` record in the author's copy of the club's discussion space, holding a title of 1 to 120 graphemes, text of at most 3000 graphemes with facets, at most 4 photos with alt text, and at most one embed of an activity, a segment or a site. A site SHALL be embedded as a `feed.site`; an embed of a `feed.diveSite` written before sites had kinds SHALL still be read, following a move (`sites/site-moves`). The AppView SHALL ignore a thread outside a discussion space, and one with an empty or overlong title or text.

#### Scenario: Thread written
- **WHEN** alice, a member of Lone Peak Riders, posts "Saturday dawn patrol?" with two photos
- **THEN** her copy of the club's discussion space gains a `club.thread` with that title, its text and the two photos, and her repo gains nothing

#### Scenario: Thread in a repo
- **WHEN** a `club.thread` appears in someone's repo
- **THEN** the AppView ignores it

#### Scenario: Old dive site embed
- **WHEN** a thread written before the move embeds a dive site's `feed.diveSite`, and the site has since been moved
- **THEN** the thread shows the moved site's embed

### Requirement: An embed shows only what the viewer may see
A thread's embedded activity, segment or site SHALL be shown only while the viewer may see it, and otherwise as "Unavailable", without revealing what it was.

#### Scenario: Followers activity embedded
- **WHEN** alice embeds her Followers activity in a thread, and a club member who doesn't follow her opens the thread
- **THEN** the embed reads "Unavailable"
