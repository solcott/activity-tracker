# Proposal

## Why

After `mentions-in-comments` a mention is a link that tells nobody. A comment on your ride, and a reply to your comment, have never told you either: you find them only by opening the activity again. The Inbox holds only what waits for an answer. This change lets it also say who commented, replied or mentioned you, in a form push and email notifications can use later.

Depends on `mentions-in-comments`.

## What Changes

- **Comments and mentions in the Inbox** (decided Dec 23, 2026). Under what waits for an answer, the Inbox lists each comment that mentions the athlete, each direct reply to one of their comments, and each comment on one of their own activities or posts. Newest first, with who wrote it, the start of the text and where it is. Opening one opens that comment in place, in its thread.
- **Comments on your own activities** (decided Dec 23, 2026, against the recommendation to leave them for later). Every comment on the athlete's activity or post counts, replies between other people included.
- **Listed once.** A comment that fits more than one reason shows once, as a mention first, then a reply, then a comment.
- **Only a mention asks the setting.** Replies and comments on your own activity show whatever you chose for who can mention you.
- **Only what you may read.** An item is listed only while the athlete could open the comment itself, checked each time it is read: its audience, its activity or post, hides, blocks, mutes and take-downs. One the athlete can't read is never hinted at, not even in the count, and it appears if they are later let in.
- **Seen, not answered.** Opening the Inbox marks these as seen. They stay in the list. What is seen follows the account across devices (decided Dec 23, 2026), in a private record only the athlete and the AppView read.
- **Waiting and new.** The Inbox leads with both ("1 waiting", "3 new"), and the entry on the profile adds them up. The entry also shows once anything has been listed, so it can be read again.
- **A mark on You.** You in the app's navigation is marked while that number is above zero, so it is seen without opening the profile.
- **Built to extend.** Each item says why it is listed, as an open list of reasons, so later kinds and push need no new shape.

## Design round

Held Dec 23, 2026. All recommended options were chosen: one page with what needs an answer first (1A), a row with who, their words and where (2A), a dot on a new one (3A), one row each (4A), waiting and new side by side (5A), and a mark on You beside the profile's entry (6B). The brief is `.impeccable/surfaces/cott-activitytracker-app-inbox-inboxui-kt-bcf4f41f.md`.

## Capabilities

### New Capabilities
- `graph/inbox-updates`: which comments, replies and mentions reach an athlete, when one is listed, its reason, order and paging, and what makes it seen.

### Modified Capabilities
- `graph/people-inbox`: the entry's count and when it shows, the Inbox's sections and lead line, and the iOS list.
- `feed/comments`: a comment has a link of its own, which opens it in its thread.
- `ui/app-shell`: You is marked while the Inbox holds something waiting or new.
- `spaces/appview-syncer`: the seen record is indexed from the `self` space.

## Impact

- **Lexicons:** a new `notification` namespace with a query listing the viewer's items, a query counting the new ones, and a private seen record, added to the athlete space's collections and the athlete permission set.
- **Sign-in:** the new collection means everyone signs in again once. Until they do, the Inbox still holds its requests and invites. Depending on how the session was signed in, the new list is either missing or marked as seen on that device alone.
- **AppView:** an index of items by the athlete they are for, dropped with the comment, the account and the space. It keeps a new private fact (how far the athlete has read their Inbox), so `privacy-model.md` and the inventory in `appview.md` change.
- **Clients:** the Inbox on every platform, the profile's entry, the mark on You in every shell, and the Comments page and a club discussion opening at one comment.

## Later work (not in this change)

- Push and email notifications.
- Mentions in club discussions (`mentions-in-clubs`) and in descriptions, posts, bios and reports (`mentions-in-posts-and-reports`).
- Likes and new followers.
- Turning single kinds off, or grouping a busy activity's comments.
