# Design

## Context

- **Spaces.** In Atmosphere Groups, a group's modality spaces are created by the group (`createSpace` with an `org.atgrp.policy`) and listed in its space index. Members write records into them from their own PDS, and the host checks each write against the policy.
- **What the AppView has.** It already syncs club `meta` and `members` (`add-clubs-core`), and indexes comments and likes from `interactions` spaces with an origin.

## Goals / Non-Goals

**Goals:**
- A discussion lives in the club's space, so another Atmosphere app can show the same threads.
- Reads and writes are decided by the club's roles.

**Non-Goals:**
- Real-time chat.
- Threads visible outside the club's audience.
- Cross-club threads.

## Decisions

- **One space per club** (`app.activitytracker.club.discussion`, key `self`). Its policy:

  | Role | Grants |
  |---|---|
  | `member` | read, write |
  | `moderator` | read, write, plus label permission (for `add-club-moderation`) |
  | `admin` | everything |
  | `app` | read |

  It is `publicRead` when the club is Public. *Alternative:* a space per thread. That multiplies syncs for no gain.
- **Records:**
  - `club.thread` (title, text, facets, images, embed) written by members.
  - `feed.comment` and `feed.like` naming a thread, written by members into the same space.
  - `club.pin` (subject, kind: `pin` or `announcement`) written by the club.

  We reuse comment and like rather than adding club-only copies, so comment rules such as hides, threading and labels carry over.
- **Serving.** A thread, comment or like is served only to viewers the space's policy admits, rechecked per viewer as with tier spaces. Blocks and mutes apply.
- **Leaving.** The host stops accepting writes from a member who has left. Their past threads stay readable, since they still live in their repo's copy of the space. The club can take them down (`add-club-moderation`), and the author can delete them.
- **Existing clubs.** "Turn on discussions" creates the space and adds the `app` grant. Clubs created after this change get it at creation.
- **UI.**
  - The tab is a list of thread rows: title, author, reply count, last activity, with pinned ones first and an "Announcement" small badge, never amber or violet.
  - The thread page is the post body, then comments, using the existing comments UI.
  - Compose is a sheet.
  - Wide windows show the thread list beside the open thread, in the 400dp pane pattern.

## Risks / Trade-offs

- [Spam from members] → Rate limit per author per day in the AppView, as trail reports do. Moderation follows in `add-club-moderation`.
- [Space creation needs an admin's group session] → The "Turn on" prompt appears only to admins. Until then, members see a quiet empty state.

## Open Questions

- Thread title length: start at 120 graphemes.
