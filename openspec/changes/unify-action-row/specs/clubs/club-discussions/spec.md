## MODIFIED Requirements

### Requirement: The thread page
Opening a thread SHALL show the thread as a post: its author with their role, time, title, text, photos and embed, and its action row (`feed/feed-cards`), then its comments as rows under it, each reply indented one level under its comment, with the comment field pinned at the bottom. Comments SHALL never be drawn as chat bubbles or aligned by author. In a wide window the thread list SHALL stay beside the open thread.

#### Scenario: Wide window
- **WHEN** a member opens a thread on a tablet in landscape
- **THEN** the thread list stays in the side pane and the thread fills the content pane

#### Scenario: Own comment
- **WHEN** a member reads a thread holding their own comment
- **THEN** their comment is a row like every other, aligned with the rest and showing their name

#### Scenario: Liked thread
- **WHEN** carol opens a thread with 4 likes, one of them hers, and 6 replies
- **THEN** its action row shows a filled amber Like with 4 and the comment icon with 6 in ink muted, and the Like is read as Like with 4 likes, selected
