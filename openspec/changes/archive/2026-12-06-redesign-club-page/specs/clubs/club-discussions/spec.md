## MODIFIED Requirements

### Requirement: The club page's Discussions
The club page SHALL offer Discussions to viewers who may read the club's discussions. It SHALL list threads as rows in one card (title, author, start of text, reply count, last activity), pinned ones first with a Pin icon and announcements with an "Announcement" badge in the neutral badge style, an unread thread's title marked; load and page as every list does; with no threads say "No threads yet"; and show New thread to members as the view's one filled action.

#### Scenario: Member opens Discussions
- **WHEN** a member opens their club's Discussions with one announcement and five threads
- **THEN** the announcement leads with its badge, then the threads by last activity, with New thread available

### Requirement: The thread page
Opening a thread SHALL show the thread as a post: its author with their role, time, title, text, photos and embed, and its like and reply counts, then its comments as rows under it, each reply indented one level under its comment, with the comment field pinned at the bottom. Comments SHALL never be drawn as chat bubbles or aligned by author. In a wide window the thread list SHALL stay beside the open thread.

#### Scenario: Wide window
- **WHEN** a member opens a thread on a tablet in landscape
- **THEN** the thread list stays in the side pane and the thread fills the content pane

#### Scenario: Own comment
- **WHEN** a member reads a thread holding their own comment
- **THEN** their comment is a row like every other, aligned with the rest and showing their name
