# Proposal

## Why

Clubs need to talk: "Who's in for Saturday?", route ideas, kit swaps, and announcements from organisers. Atmosphere Groups leaves content to apps, and our `feed.post`, `feed.comment` and `feed.like` today live only in athletes' repos and tier spaces. Depends on `add-clubs-core`, and its moderation lands in `add-club-moderation`.

## What Changes

- **A Discussions tab on the club page.** Threads written by members, each with a title, text of at most 3000 graphemes, up to 4 photos, and an optional embed of an activity, segment, trail or dive site. Comments and likes work as on activities.
- **Announcements.** Admins and moderators can pin a thread, or write it as an announcement. Pins are records in the club's own repo, written with the group session. Pinned threads lead the tab.
- **A club discussion space.** Each club gets an `app.activitytracker.club.discussion` space, created with the group session. Members may write to it. It is readable by members, or by anyone when the club is Public, and the AppView syncs it under its `app` role.
- **Members write from their own PDS.** Threads, comments and likes are written into that space from each member's own PDS, as the Atmosphere Groups spec intends. Leaving the club stops new writes, and the club's policy decides whether old ones still show.
- **Notifications** for replies to your thread and new announcements, once notifications exist. Until then, unread counts appear on the tab.

## Capabilities

### New Capabilities
- `clubs/club-discussions`: threads, comments, likes, pins, announcements, who may write and read, and ordering.

### Modified Capabilities
- `clubs/club-hosting`: clubs gain the discussion space and its policy grants (`app` read, member write, admin/moderator pin).
- `spaces/appview-syncer`: club discussion spaces are synced and their collections indexed.
- `feed/comments`: a comment may live in a club discussion space, served under that club's policy.

## Impact

- Lexicons: `club.thread`, `club.pin`, the `getThreads` and `getThread` queries, and comment and like subjects naming a thread.
- AppView: a `club_threads` table, reusing the comment and like tables with an origin space.
- Clients: the Discussions tab, a thread page and a compose sheet. The compose sheet follows DESIGN.md text fields and uses summary strips for attachments.
- Existing clubs: an admin creates the space once with one tap ("Turn on discussions"), since the host needs a group session to create spaces.

## Later work (not in this change)

- Polls.
- A shared route library: routes saved to the club and shown on its map.
- Mentions.
- A Bluesky cross-post of announcements.
