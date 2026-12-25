# clubs/club-discussions Specification

## Purpose

Defines club discussions: threads members write into their club's discussion space, comments and likes on them, pins and announcements set by the club, who may read and write them, and how the club page lists and opens them.

## Requirements

### Requirement: A club has one discussion space
A club's discussions SHALL live in one `app.activitytracker.space.clubDiscussion` space, key `self`, created by the club. Its policy SHALL make `member`, `moderator`, `owner` and `admin` readers and writers, give `owner` and `admin` the permission to write pins as the club, and make `app` only a reader. No one else SHALL read it, as no one else reads the club's `members` space (the group host's `MembersSpaceFixed`), whether or not the club shows its members (clubs/club-membership).

#### Scenario: Club that shows its members
- **WHEN** a Public club that shows its members to non-members turns discussions on
- **THEN** its discussion space is readable by its members and the AppView, and not by anyone else

#### Scenario: Member tries to pin
- **WHEN** a member without `owner` or `admin` tries to pin a thread
- **THEN** the app offers no Pin, and a `club.pin` in their own copy of the space is ignored

### Requirement: Admins turn discussions on for an existing club
A club with no discussion space SHALL show its owners and admins a "Turn on discussions" action on the Discussions tab, which creates the space with the policy above and admits the AppView to read it. Members SHALL see "Discussions aren't on for this club yet" instead. A club's discussions SHALL NOT be turned off in this change.

#### Scenario: Admin turns them on
- **WHEN** an admin of a club created before discussions taps "Turn on discussions"
- **THEN** the club gains its discussion space, and the tab shows the empty thread list with New thread

#### Scenario: Group session lacks the new scope
- **WHEN** the admin's group session was granted before discussions existed
- **THEN** the app asks them to sign in as the club again, creates nothing, and turns discussions on once they have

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

### Requirement: Only members write threads
The app SHALL offer New thread, commenting and liking in a club's discussions only to its confirmed members. A write the host refuses SHALL be reported as failed with what was typed kept.

#### Scenario: Non-member of a club that shows its members
- **WHEN** a signed-in non-member opens a Public club that shows its members
- **THEN** the page offers them Feed and About and no Discussions, and the AppView refuses them its threads

### Requirement: Discussion writes need the space scope
A client SHALL refuse a thread, comment or like in a discussion space, before writing anything, when the session's `space:` scope doesn't cover the discussion space's collections, report it as needing to sign in again, and keep what was typed.

#### Scenario: Session from before discussions
- **WHEN** a member whose session predates discussions sends a thread
- **THEN** nothing is written, the app asks them to sign in again, and the compose sheet still holds the title, text and photos

### Requirement: A member's threads are limited per day
The AppView SHALL accept at most 10 threads from one author in one club indexed in the same UTC day, ignoring later ones that day.

#### Scenario: Eleventh thread
- **WHEN** bob's eleventh thread in a club today is indexed
- **THEN** the AppView ignores it, and it isn't listed for anyone

### Requirement: Who may read a club's discussions
Threads, and the comments and likes on them, SHALL be served only to the club's confirmed members, never to a non-member a club's feed is shown to for its listed members (clubs/club-feed), and refused with `NotAllowed` to anyone else, including for a club the AppView can't fully read. A thread SHALL stay readable after its author leaves the club, until they or the club remove it.

#### Scenario: Non-member
- **WHEN** a non-member asks `club.getThreads` for a club, whether or not it shows its members
- **THEN** the AppView refuses it with `NotAllowed`

#### Scenario: Author left
- **WHEN** bob wrote a thread and then left the club
- **THEN** members still see his thread, and no new comment or like from him is accepted by the host

### Requirement: Blocks and mutes apply in discussions
A viewer SHALL NOT be served threads, comments or likes by an athlete they block or who blocks them, and SHALL NOT be served threads or comments by an athlete they mute. A like SHALL count only while its giver may read the club's discussions and no block stands between the giver and the viewer.

#### Scenario: Blocked author
- **WHEN** carol blocks dave and opens their shared club's Discussions
- **THEN** dave's threads and comments aren't listed for her, and his likes aren't in her counts

### Requirement: Threads are listed pinned first, then by last activity
`club.getThreads` SHALL list pinned threads first, newest pin first, then the rest by last activity, newest first, in pages. A thread's last activity SHALL be the later of when it was indexed and its newest comment served to that viewer. Each thread SHALL carry its title, author, the start of its text, reply and like counts as served to the viewer, its last activity and whether it's pinned or an announcement.

#### Scenario: Reply bumps a thread
- **WHEN** a member comments on a week-old thread
- **THEN** that thread moves to the top of the unpinned threads

#### Scenario: Reply from a blocked athlete
- **WHEN** the only new comment on a thread is from an athlete the viewer blocks
- **THEN** the thread's last activity and reply count for that viewer leave it out

### Requirement: A thread opens with its comments
`club.getThread` SHALL return a thread with its full text, photos, embed and counts to a viewer who may read the club's discussions, and `NotFound` otherwise. Its comments SHALL be listed with `feed.getComments` naming the thread, in pages, oldest first, one level of replies, as comments on activities are.

#### Scenario: Thread opened
- **WHEN** a member opens "Saturday dawn patrol?"
- **THEN** the thread page shows its title, text, photos and embed, then its first comments with their replies

### Requirement: An embed shows only what the viewer may see
A thread's embedded activity, segment or site SHALL be shown only while the viewer may see it, and otherwise as "Unavailable", without revealing what it was.

#### Scenario: Followers activity embedded
- **WHEN** alice embeds her Followers activity in a thread, and a club member who doesn't follow her opens the thread
- **THEN** the embed reads "Unavailable"

### Requirement: Thread photos are served under the club's read rule
A thread's photos SHALL be served only to viewers who may read the club's discussions, through short-lived signed URLs when the space isn't publicly readable.

#### Scenario: Photo URL shared
- **WHEN** a member copies a photo URL from a members-only club's thread and a non-member opens it after it expires
- **THEN** the photo isn't served

### Requirement: Comments and likes on threads
A comment on a thread SHALL be a `feed.comment` naming the thread, written into the commenter's copy of the club's discussion space with no audience, replying one level deep as on activities. A like on a thread or on one of its comments SHALL be a `feed.like` written into the giver's copy of that space. Comments and likes SHALL show at once, before the AppView indexes them.

#### Scenario: Comment on a thread
- **WHEN** bob comments "I'm in" on alice's thread
- **THEN** a `feed.comment` naming the thread is written to bob's copy of the discussion space, and the thread's reply count goes up by one at once

#### Scenario: Like a comment
- **WHEN** carol likes bob's comment on the thread
- **THEN** a `feed.like` naming the comment is written to carol's copy of the discussion space, not her repo or `interactions` space

### Requirement: Authors delete their own threads and comments
An author SHALL be able to delete their own thread or comment. Deleting a thread SHALL remove it, and the AppView SHALL stop serving its comments and likes.

#### Scenario: Thread deleted
- **WHEN** alice deletes her thread with three comments
- **THEN** it leaves the list for everyone, and its comments are no longer served

### Requirement: Owners and admins pin threads and post announcements
An owner or admin SHALL be able to pin or unpin a thread, and mark a pinned thread as an announcement, from the thread's menu. A pin SHALL be a `club.pin` record, written by the club through the admin's group session into the discussion space, naming the thread and its kind, `pin` or `announcement`. At most one pin per thread SHALL count, the latest.

#### Scenario: Announcement
- **WHEN** an admin marks "Club kit order closes Friday" as an announcement
- **THEN** the club's discussion space gains a `club.pin` of kind `announcement` naming it, and it leads the list with an Announcement badge

#### Scenario: Pin written by a member
- **WHEN** a `club.pin` appears in a member's own copy of the space
- **THEN** the AppView ignores it

### Requirement: The club page's Discussions
The club page SHALL offer Discussions to viewers who may read the club's discussions. It SHALL list threads as rows in one card (title, author, start of text, reply count, last activity), pinned ones first with a Pin icon and announcements with an "Announcement" badge in the neutral badge style, an unread thread's title marked; load and page as every list does; with no threads say "No threads yet"; and show New thread to members as the view's one filled action.

#### Scenario: Member opens Discussions
- **WHEN** a member opens their club's Discussions with one announcement and five threads
- **THEN** the announcement leads with its badge, then the threads by last activity, with New thread available

### Requirement: Writing a thread
New thread SHALL open a compose sheet with a title field, a text field, photo and embed pickers shown as summary strips, and Post enabled once the title isn't empty and nothing is over its limit. Posting SHALL close the sheet and show the thread at the top of the list at once.

#### Scenario: Over the limit
- **WHEN** a member's text passes 3000 graphemes
- **THEN** the field shows the count over the limit and Post is disabled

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

### Requirement: Unread threads are marked on this device
Until notifications exist, the Discussions control SHALL show how many threads have new activity since the viewer last opened Discussions for that club on this device, and each such thread's row SHALL be marked new. Opening Discussions SHALL clear the count.

#### Scenario: New reply since last visit
- **WHEN** a member opened Discussions yesterday and a thread has had a comment since
- **THEN** the Discussions control shows 1, and that thread's row is marked new

### Requirement: Discussions are native on iOS and open from links
The Discussions view, thread page and compose sheet SHALL be native on iOS, and a thread SHALL open from a link to its club path, both ways, as every screen does.

#### Scenario: Thread link
- **WHEN** a member opens a link to a thread in their club
- **THEN** the app opens the club's thread page, with the club page under it

### Requirement: A thread's text takes mentions
The text field of New thread SHALL take mentions (`feed/mentions`), and the thread SHALL be saved with them in the author's copy of the discussion space. Its title SHALL NOT. A thread SHALL show its mentions as soon as it's posted, before the AppView lists it. A post that is refused SHALL keep them in the sheet with the text.

#### Scenario: Calling on a clubmate
- **WHEN** alice writes "@dana.test can you lead?" with Dana picked, and posts
- **THEN** the thread is listed at once, and on its page "@dana.test" opens Dana's profile

#### Scenario: Session lacks the scope
- **WHEN** the post is refused because she must sign in again
- **THEN** the sheet still holds the text, with `@dana.test` still a mention in it

### Requirement: The list of threads colours mentions
In the club's list of threads, a mention in the start of a thread's text SHALL be coloured and SHALL NOT be a link, and one the cut runs through SHALL be plain. Choosing any part of the row SHALL open the thread.

#### Scenario: Tapping a name in the list
- **WHEN** bob taps "@dana.test" in a thread's row
- **THEN** the thread opens, not Dana's profile
