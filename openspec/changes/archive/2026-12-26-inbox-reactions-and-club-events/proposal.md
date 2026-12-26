# Proposal

## Why

The Inbox tells an athlete who commented, replied or mentioned them, and nothing else. A like, a new follower, an approved follow or a quote of their post is found only by chance, and a member who said they're going to a ride isn't told that it was cancelled or moved, or that they came off its waitlist.

## What Changes

- **People in the Inbox** (decided Dec 25, 2026). The Inbox also lists:
  - likes on the athlete's activities, posts, comments and club threads, and reposts of their posts
  - quotes of their posts, with the quote's words
  - new followers, while their follow policy is `open`
  - an athlete who approved their follow request
  - an athlete who joined their activity from an invite
- **Likes and reposts are grouped.** One row for each thing liked and one for each post reposted: "Bob and 6 others liked your activity". A later like brings the row back to the top.
- **"Latest" replaces "Comments and mentions"** as the name of the list, with no filter.
- **Your clubs, a new section above Latest.** It holds changes to events the athlete answered Going or Maybe (cancelled, time changed, off the waitlist) until the event is over, and a card with Open for each club that approved their request to join.
- **What marks You.** Everything new does, except likes and reposts. Their rows still carry the dot. An approved club request counts as waiting.
- **Never told.** A decline, an unfollow, a block, a hide, a denied club request, or anything the athlete may not see. Nothing says that something was left out.
- **Older apps** are sent and counted none of this until they update.

## Design round

Held Dec 25, 2026. All five recommended options were chosen: one list named Latest (1A), one row for each thing liked (2A), club events in a section above it (3A), everything but likes and reposts marks You (4A), and a later like returns its row to the top (5A). The brief is `.impeccable/surfaces/cott-activitytracker-app-inbox-inboxui-kt-bcf4f41f.md`.

## Capabilities

### New Capabilities
- `graph/inbox-reactions`: which likes, reposts, quotes, follows, approvals and joins reach an athlete's Inbox, how likes and reposts are grouped and placed, and what each row says and opens.
- `clubs/club-updates`: which changes to a club's events, and which approved join requests, reach a member's Inbox, for how long, and how a series is grouped.

### Modified Capabilities
- `graph/inbox-updates`: what the count of new items leaves out, the empty line, and what older apps are sent.
- `graph/people-inbox`: the entry's count and when it shows, the sections and their order, the list's name, the folding of long sections, and the iOS list.
- `ui/app-shell`: a new like alone doesn't mark You.

## Impact

- **Lexicons:** `notification.listNotifications` and `notification.getUnreadCount` gain optional fields and new values of the open `reason`. No new record, query or permission, so nobody has to sign in again.
- **AppView:** more kinds of row in the Inbox's index, a backfill for likes, reposts, quotes, follows and accepted invites it already holds, and two new things stored: the last change to an event for each member who answered it, and who is on an event's waitlist. The first follow or approval between two athletes keeps its time after it is taken back, so `privacy-model.md` and the inventory in `appview.md` change.
- **Clients:** the Inbox on every platform, its shared words, and the count behind You. Two new feature tokens tell the AppView what an app can show.

## Later work (not in this change)

- Push and email notifications, and turning single kinds off.
- A filter over Latest.
- New club events and threads, a changed meeting point, lost Mayors, goals met, and adopted trail names or details.
