# Proposal

## Why

After `mentions-in-comments` a mention is a link that tells nobody, and a reply to your comment has never told you either: you find it only by opening the activity again. The Inbox holds only what waits for an answer. This change lets it also say who mentioned or replied to you, in a form push and email notifications can use later.

Depends on `mentions-in-comments`.

## What Changes

- **Mentions and replies in the Inbox** (decided Dec 23, 2026). The Inbox lists each text that mentions the athlete and each direct reply to one of their comments, newest first, with who wrote it, the start of the text and where it is. Opening one opens that comment in place.
- **Replies don't need the mention setting.** A reply to your comment shows whatever you chose for who can mention you, since you joined that conversation. A reply that also mentions you shows once.
- **Only what you may read.** An item is listed only while the athlete could open the text itself, checked each time it is read: its audience, its activity or post, hides, blocks, mutes and take-downs. A mention somewhere the athlete can't see is never hinted at, not even in the count, and it appears if they are later let in.
- **Seen, not answered.** Opening the Inbox marks these as seen. They stay in the list, and new ones are marked and counted. What is seen follows the account across devices, in a private record only the athlete and the AppView read.
- **The count and the entry.** New mentions and replies add to the Inbox entry's count. The entry also shows once the athlete has any mention or reply, not only while something waits, so they can be read again.
- **Built to extend.** Each item says why it is listed, as an open list of reasons, so later kinds and push need no new shape.

**Assumed, to confirm in the design round:** that what is seen follows the account rather than the device (recommended, not chosen), and that new comments on the athlete's own activities stay out of the Inbox.

## Design round

Due when this change is proposed in full, before its specs are written (Impeccable). It settles:

- how the Inbox holds both decisions and things only to read: one page with a section more, or two views
- the row for a mention and for a reply, how a new one is marked, and several replies to one comment
- what the count means once it adds things waiting to things new, and the banner's wording ("3 waiting")
- whether the profile stays the only way in
- the empty state, and the native iOS list

## Capabilities

### New Capabilities
- `graph/inbox-updates`: which mentions and replies reach an athlete, when one is listed, its reason, order, paging, and what makes it seen.

### Modified Capabilities
- `graph/people-inbox`: the entry's count and when it shows, the Inbox's sections and lead line, and the iOS list.
- `spaces/appview-syncer`: the seen record is indexed from the `self` space.

## Impact

- **Lexicons:** a query listing the viewer's items with a reason and whether each is new; a private seen record, added to the athlete space's collections.
- **Sign-in:** a new collection in the athlete space means sessions from before must sign in again to write it. Until they do, the Inbox still lists items; the design says how seen works meanwhile. The app isn't released, so the cost is low now.
- **AppView:** an index of mentions by the person mentioned, dropped with the text, the account and the space, and replies found from the comments already held; the count served without listing. It keeps a new private fact (when the athlete last read their Inbox), so `privacy-model.md` and the inventory in `appview.md` change.
- **Clients:** the Inbox on every platform, the profile's entry, and opening a comment in place by link.

## Later work (not in this change)

- Push and email notifications.
- Comments and likes on the athlete's own activities and posts, and new followers.
- Turning single kinds off.
