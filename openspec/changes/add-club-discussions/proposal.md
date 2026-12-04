# Proposal

## Why

Clubs need to talk: "Who's in for Saturday?", route ideas, kit swaps, and announcements from organisers. Atmosphere Groups leaves content to apps, and our `feed.post`, `feed.comment` and `feed.like` today live only in athletes' repos and tier spaces. Depends on `add-clubs-core`, and its moderation lands in `add-club-moderation`.

## What Changes

- **A Discussions tab on the club page.** Threads written by members, each with a title, text of at most 3000 graphemes, up to 4 photos, and an optional embed of an activity, segment, trail or dive site. Comments and likes work as on activities.
- **Announcements.** Admins and moderators can pin a thread, or write it as an announcement. Pins are records the club writes into its discussion space with the group session, so they are read under the same rule as the threads. Pinned threads lead the tab.
- **A club discussion space.** Each club gets an `app.activitytracker.space.clubDiscussion` space, created with the group session. Members may write to it. It is readable by whoever may read the club's feed (its members, or anyone when it shows its members to Anyone), and the AppView syncs it under its `app` role.
- **Members write from their own PDS.** Threads, comments and likes are written into that space from each member's own PDS, as the Atmosphere Groups spec intends. Leaving the club stops new writes, and the club's policy decides whether old ones still show.
- **Notifications** for replies to your thread and new announcements, once notifications exist. Until then, unread counts appear on the tab.

## Capabilities

### New Capabilities
- `clubs/club-discussions`: threads, comments, likes, pins, announcements, who may write and read, and ordering.

### Modified Capabilities
- `clubs/club-hosting`: clubs are created with a discussion space, and the `app` role also reads it.
- `clubs/club-records`: the AppView also keeps a club's threads, pins, and the comments and likes in its discussion space.
- `clubs/club-feed`: the club page's control gains Discussions.
- `spaces/appview-syncer`: club discussion spaces are synced, and their threads, pins, comments and likes indexed.

Comments and likes on threads are specified in `clubs/club-discussions`, as `feed/posts` does for posts, so `feed/comments` and `feed/comment-likes` are unchanged.

## Impact

- Lexicons: the `space.clubDiscussion` space type, `club.thread`, `club.pin`, the `club.getThreads` and `club.getThread` queries, and comment and like subjects naming a thread.
- OAuth scopes: the user scope gains `space:` for the discussion space's collections, and the club scope gains creating that space and writing `club.pin`. Sessions from before ask to sign in again before writing.
- AppView: `club_threads` and `club_pins` tables, and the existing `comments` and `likes` tables with the discussion space as their origin; a daily per-author thread limit.
- Clients: the Discussions tab, a thread page and a compose sheet. The compose sheet follows DESIGN.md text fields and uses summary strips for attachments.
- Existing clubs: an admin creates the space once with one tap ("Turn on discussions"), since the host needs a group session to create spaces.

## Later work (not in this change)

- Polls.
- A shared route library: routes saved to the club and shown on its map.
- Mentions.
- A Bluesky cross-post of announcements.
