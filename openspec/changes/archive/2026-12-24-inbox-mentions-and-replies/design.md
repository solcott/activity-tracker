# Design

## Context

See proposal.md for why, and the Inbox surface brief (`.impeccable/surfaces/cott-activitytracker-app-inbox-inboxui-kt-bcf4f41f.md`) for how it looks. What shapes the approach:

- The AppView keeps every comment in one `comments` row, whatever it is on, with its thread, its parent and its facets. Who may read one is `commentsVisibleTo` over `admittedComments(subject)`, one subject kind at a time. A club discussion also asks `readsDiscussion(club, viewer)`, which isn't a condition in SQL.
- A mention counts by `graph/mention-policy`, applied when read (`api/Mentions.kt`). The Inbox has to give the same answer.
- `SELF_PREFS` wires a one-record setting from the `self` space: indexing, syncing and account deletion are one entry. On the client `SelfSetting` over `SelfRecordSaves` reads and queues one, and the queue merges a change into the stored record field by field.
- What waits is counted by the profile's presenter alone, from four repositories, each time the profile shows. No shell knows it.
- `SessionRunner` runs session-long work for both shells. iOS tells the host when the app returns to the foreground; the Compose shell tells nobody.
- `getComments` lists threads oldest first and can look up given comments by URI. `CommentsScreen` takes a subject and nothing about one comment.

## Goals / Non-Goals

**Goals:**
- One rule for who may read a comment. The Inbox asks it, and adds nothing of its own.
- A list, a count and a mark that can't disagree.
- A shape that later kinds, later places and push can use without a new query.

**Non-Goals:**
- Push, email, or anything that runs while the app is closed.
- Grouping, filters, marking one item unread, or removing one.
- Moving club discussions' own unread counts off the device.

## Decisions

### D1. A row for each athlete a comment is for, written when it is indexed

`inbox_items`: `did` (who it is for), `uri` (the comment), `writer_did` (who wrote it), `sort_at`, and three flags, `mentions`, `replies` and `own`. The key is (`did`, `uri`), with an index on (`did`, `sort_at`, `uri`). It is written with the comment, from the record alone:

- `mentions`: each account its facets name, at most 20.
- `replies`: the account in its parent's URI.
- `own`: the account in its subject's URI, for an activity or a post and not a club thread.

The writer's own row is left out. Nothing here is a decision about who may read it: a row is a candidate, and D2 decides. So a reply indexed before its parent, a forged parent, and a follow accepted next week all need no rewrite.

`sort_at` is when the AppView first held the comment, or when it was written if that is more than 7 days earlier. It is set once and kept when the comment is written again. It belongs to the row rather than to the comment, so `mentions-in-posts-and-reports` can give a mention added by an edit its own time.

Rows go with the comment (every place that deletes from `comments` goes through one function that takes both), with the account they are for, and with the space. Reading joins `comments`, so a row left behind would show nothing.

*Alternatives:* three queries over `comments` merged on reading: no new table, but each needs its own index, mentions need a table anyway, and paging a merge of three is where items get repeated or skipped. Writing only rows the athlete may read: every follow, block and policy change would have to find and rewrite them.

### D2. One condition, for the list and the count

`api/Inbox.kt` builds the condition once per subject kind, from `commentsVisibleTo(viewer, subject)`, `subject.visibleTo` for the viewer, and not `hiddenByAthlete`, and a reason that holds now:

- a mention, on an activity or a post, while the viewer's policy admits the writer (the viewer is one account, so this is a condition on the writer's column; a parity test holds it to `MentionRule`)
- a reply, while its parent is indexed, on the same subject, and by the viewer
- the viewer's own activity or post

A discussion's club is judged by `readsDiscussion` first, for the clubs the viewer's candidate rows name, and the readable ones go into the condition. So everything is decided in SQL before the limit, and nothing is dropped afterwards that would show a gap. The reason served is the first that holds.

The candidates are bounded, since the planner takes these rules to pass one row and joined every candidate one by one: 14 s for 69,000 (docs/perf/appview-read-path.md). A read takes the newest 300 rows that `inbox_items` alone doesn't rule out (the mention policy is judged on `writer_did`), judges those, and goes on to 2,000 when a page is still short. Past 2,000 in a row that the viewer mostly may not read, the page comes back short with a cursor, which the client follows, and the count counts no further.

### D3. Two queries, in a namespace of their own

- `app.activitytracker.notification.listNotifications` (`limit`, `cursor`, `seenAt`) returns `items`, each with `reason` (open: `mention`, `reply`, `comment`), the comment's own view, what it is on (an open union: activity, post, discussion, each with only the names a row needs), `at` (its `sort_at`) and `isNew`, and `seenAt`, the time `isNew` was decided by, so what is new stays the same from page to page while the Inbox is open.
- `app.activitytracker.notification.getUnreadCount` (`seenAt`) returns `count`, at most 100, `more` when there are more, and `any`, whether anything is listed at all.

Both answer only for the caller. Both join the athlete permission set and `ATHLETE_APPVIEW_METHODS`. The names follow Bluesky's, whose own notification lexicons don't fit: theirs can't name an audience, a club or a private subject, and their seen time is a call to a server where ours is the athlete's record. That goes in the "Reuse:" note.

`seenAt` is what the device knows it has seen. The AppView goes by the later of it and the stored record. That closes the gap between opening the Inbox and the record being synced. It is also what a session that can't write the record goes by (D5). It isn't stored or logged.

With neither, items of the last 30 days are new.

### D4. Seen is one time, in the `self` space

`app.activitytracker.notification.seen`, rkey `self`, holds `seenAt` and `updatedAt`. `seenAt` is always the `at` of the newest item listed, which the AppView gave, so no device's clock is involved. A comment that lands later has a later `at`, unless it was written over 7 days before, when it isn't new anyway.

The record only moves forward. The queue merges fields by last writer, which would let a tablet offline since Monday undo Wednesday, so this record gets a merge of its own: keep the later `seenAt`, and send nothing when the stored one is already as late. A write reads the stored record first. Spaces have no compare-and-swap, so two devices writing in the same moment may leave the earlier time; the next visit on either puts it right. The write isn't shown in Uploads and its failure isn't reported, since there is nothing for the athlete to do about it.

It is written only when something was new. The AppView indexes it through one more `SELF_PREFS` entry and uses it for that athlete's own two queries.

*Alternatives:* a call that sets it on the AppView: simpler, but it would be the one thing about an athlete that lives with us and not with them, lost on moving to another AppView. A record for each seen item: grows without end.

### D5. An older sign-in

A session keeps the permissions it signed in with, and two kinds exist (auth/permission-sets):

- **Signed in with the permission set:** it names each method, so the PDS refuses service auth for the two new ones. The list can't be read at all. That refusal, a missing permission and not a failure, hides the list's section and shows the notice. The count keeps what waits.
- **Signed in with the broad scopes:** the methods are allowed, and only the new collection isn't. Rows list, and mark and count by this device's own time.

So the device keeps its `seenAt` per account in Room whether or not the record can be written, and passes it with both queries. The notice is the one the Inbox already has for declines, shown once for any of them, with a line for this. When a session has the grant and the device's time is later than the record's, the device's is written.

### D6. One count, kept by the session

A new `:core-data-inbox` sits above the independent domains, beside `goals`: `InboxRepository` (the pages, the count, seen) and `InboxCount`, which holds waiting and new for the session. The profile's four counts move there, so the profile's entry, the Inbox's lead and the mark on You read one value.

`InboxCount.run()` reads on start, on each return to the foreground and every 5 minutes between, and stops while the app is in the background. `SessionRunner` runs it for both shells. The host already hears iOS return; `App` tells it the same from the window's lifecycle, which on desktop and web means the window or the page being visible.

An answer or a decline changes the waiting number at once, and seeing the list changes the new one. A read that fails keeps the last. Each of the five reads fails on its own, so one that is down doesn't blank the rest.

### D7. The Inbox page

`InboxPresenter` gains a paged list beside its sections. When its first page loads, it takes the newest `at`, hands it to `InboxRepository.seen`, and keeps the time the page opened with, so marks stay while the athlete is there, through opening a comment and coming back, and go the next time it opens. A refresh that brings newer items does the same. A failed page does nothing.

The words (why, where, the lead, what a screen reader says) are `InboxTexts` in the contract, for both UIs. The folded card sections are the page's own state.

### D8. Opening at one comment

`CommentsScreen` and `ClubThreadScreen` take an optional comment, as its writer's DID and record key. Its link adds the two to the page's path. The comment's URI is built from them: it is the same wherever the comment is stored.

The presenter asks `getComments` for that one (`uris`). If it comes back, it reads pages, at the largest size, until the comment's thread is listed, then that thread's replies until the comment is. Nothing is skipped, so what is above it is what came before it. The page shows its first load until then. If it doesn't come back, the page loads as usual and says so.

The state carries the comment to land on once. The UI scrolls, highlights, moves the accessibility focus and tells the presenter, which clears it, so coming back doesn't do it again.

*Alternative:* a page of comments around one, with paging both ways. It opens in one request, but it needs a second cursor and lists that grow upwards on two UIs, for discussions we don't have: a page holds 100 threads.

### D9. The mark on You

`YouAvatar` takes a count. The dot and its ring are drawn there, for the Android bar and rail and desktop's narrow panel, and the web header's You button draws the same one. In a web window too narrow for that button You is in the menu, so the menu's button carries the dot. The web's footer links to You in words and has no picture to mark; the header is pinned over every page. The wide panel reuses the clubs' chip. On iOS the tab takes `.badge`, which the sidebar shows too. The words are Kotlin's (`TopLevelDestination.spoken`).

### D10. Existing comments

The migration (the next free version, `V139` today) creates the tables. Rows for comments already indexed are written by a backfill at start-up, in batches, as `ActivitySummaryBackfill` does, since facets are JSON the migration can't read on both databases. `sort_at` follows D1, and the 30 days in D3 keep a first look from being all dots.

## Risks / Trade-offs

- [Everyone signs in again once] → Unavoidable for a private record. Before that the Inbox works as it does today, and lists comments only for a session with the broad scopes (D5). Release it together with any other change that needs new permissions.
- [A busy activity fills the list: a hundred comments are a hundred rows] → Accepted in the design round (4A). Decisions stay on top and long card sections fold, so nothing that needs an answer is buried.
- [The AppView learns when an athlete reads their Inbox] → One time, moved only when something was new, used for that athlete alone, deleted with the account. It goes in `privacy-model.md`.
- [The condition over three subject kinds is the heaviest read so far, and it runs every 5 minutes for each open app] → The index is on the athlete, and the count stops at 101 rows. Check plans on Postgres for an athlete with 50,000 rows, most of them unreadable, before it ships.
- [Every open app reads five counts each 5 minutes] → Four of them exist today. If load shows, lengthen the four and keep the new one.
- [A comment deep in a very long discussion opens slowly] → One request per 100 threads. Measured in the tasks. A page around a comment can come later behind the same screen.
- [The count and the profile's old counts drift during the move] → The profile's own reads are removed in the same task that adds the shared one.

## Migration Plan

1. Deploy the AppView with the tables, the backfill and both queries. Older apps are unaffected.
2. Publish the updated athlete permission set. New sign-ins get the collection and both methods.
3. Release the clients. An older session shows its cards as today and asks to sign in again (D5).

To roll back, release clients without the list. The tables and the record can stay: nothing else reads them.

## Open Questions

None. Decided on the way and approved with the brief: comments on the athlete's own posts count as those on their activities do, and replies between two other people there are listed as "commented". Decided here: direct replies in club discussions are listed, while other comments on a discussion the athlete started are not, since the club's own unread count covers them.
