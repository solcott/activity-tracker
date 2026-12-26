# Design

## Context

See proposal.md for why, and the Inbox brief (`.impeccable/surfaces/cott-activitytracker-app-inbox-inboxui-kt-bcf4f41f.md`) for how it looks. What shapes the approach:

- `inbox_items` holds a candidate row for each account a text is for, keyed (`did`, `uri`). `api/Inbox.kt` decides on every read who may see it, among the newest 300 and then 2,000 candidates, because the planner misjudges these rules (docs/perf/appview-read-path.md).
- Likes, reposts, quotes, follows, approvals and accepted invites are all indexed already. `likesShownTo` and `repostsShownTo` say which likes and reposts a viewer is shown.
- `Reposts.kt` already finds the latest admitted repost of a post with a "none later" condition (`notRepostedLater`).
- Nothing records when an event changed. `upsertClubEvent` overwrites the row, and the waitlist is worked out from the answers each time an event is viewed.
- A shipped client crashes on an item with neither `comment` nor `text` (`InboxTexts.author`), so new shapes must never reach one.
- The Inbox reads both notification queries with permissions sessions already hold. A new query would ask some athletes to sign in again.

## Goals / Non-Goals

**Goals:**
- Keep one place that decides what an athlete may see, for the list, its pages and the count.
- No new permission.
- People items can ship before club updates.

**Non-Goals:**
- Push, email, per-kind settings, filters.
- A history of an event's changes. Only the latest matters to someone who is going.

## Decisions

### D1. A candidate row for each like, repost, quote and join

`inbox_items.text_kind` gains `like`, `repost`, `follow`, `approval` and `join`, and the table gains `subject_uri` (what was liked or reposted, else null) and a `quotes` flag beside `mentions`, `replies` and `own`. Rows are written with the record and from it alone, as today:

- a like: for the account in its subject's URI, whether that is an activity, a post, a comment or a club thread
- a repost: for the reposted post's author
- a quote: for the quoted post's author. It is a post, so it shares the row its mentions write, and a mention that counts is its first reason
- a join: for the inviter, written and deleted with `activity_invite_pairs`

Places follow `inboxPlace`: when it was held, or when it was written if that is over 7 days earlier. Rows go with their record through `deleteWithInboxRows`. The writer's own are left out.

*Alternative:* reading `likes` and `follows` directly, with no rows. Each needs its own index by owner and time, and merging them into pages is where items get skipped or repeated.

### D2. Groups are worked out when read

A like's candidate is listed only when no later like of the same subject is one the athlete is shown. That one is the group's head: its place, its giver first in the row, its `isNew`. The count is every like the same rule admits, less muted givers. Reposts work alike, in a group of their own.

So a blocked athlete's like can't move a row, a like taken back lowers the count and can only move the row down, and a narrowed activity needs nothing rewritten. A row keyed by group with a stored time would be cheaper, but its time would move for likes the athlete may not know of, and paging by it would skip rows.

The "none later" condition belongs in the statement that picks candidates. A ride with 3,000 likes then takes one of the 300 places and not all of them. A re-like is a new like and does return the row to the top. It never marks You, so it isn't worth keeping deleted likes for.

A row can move up between two pages. The client lists each group once, by reason and the thing liked or reposted (the comment, for a liked comment, else the subject), and keeps the first it was given.

### D3. A follow or an approval is listed once for each pair

These rows are keyed by the other athlete's DID and not by the record's URI, and they stay when the record is deleted. A read joins `follows` or `follow_approvals`, so a row without its record lists nothing. Following again finds the row with its first place, so it can't be used to get attention twice.

This keeps the fact that one athlete once followed another, and when, after an unfollow. It is never served, is used for nothing else, and goes when either account does. `privacy-model.md` says so. *Alternatives:* a time limit on keeping it, which would list a refollow again after the limit; or no memory, which lets anyone reach the top of an Inbox at will.

- **A follow** is listed while the athlete's policy is `open` and the follow is effective. Under `approve` it is a request, which the athlete answered themselves.
- **An approval** is listed while the approver's policy is `approve` and the follow is effective. Turning approval on writes approvals for everyone who already follows (`graph/follow-requests`), before the profile's new policy, and those must tell nobody. A repo's events arrive in order, so a row is written only when the approver's policy is already `approve` as the approval is indexed. A repo read as a whole loses that order, so it writes none, and neither does the backfill.

### D4. The item's shape

`listNotifications#item` gains `people`: up to 3 accounts, newest first, and how many there are. `reason` gains `like`, `repost`, `quote`, `follow`, `approval` and `join`.

- like and repost: `people`, and `subject` for what was liked. For a liked comment, `comment` is that comment and `subject` what it is on
- quote: `text` with the quote's words, and `subject` the quote
- follow and approval: `people`, and `subject` that athlete's profile
- join: `people`, and `subject` the athlete's own activity. It names the original and not the copy, which the inviter may not be able to see; they are already told "Joined" on their activity

The rule "exactly one of comment and text" becomes "at least one of comment, text and people".

### D5. Club updates come with the first page

The first page's output gains `clubs`: `updates`, newest first and at most 50, and `approved`, club rows the athlete can open. `getUnreadCount` adds new updates to `count` and gives `waitingClubs` for the approved. Both use the seen time the list uses, and `any` is true for either.

One response means no new permission. It also means that Your clubs and Latest load, and fail, together. *Alternative:* a query of its own. It would load apart, but sessions that signed in with the permission set would be refused it until they signed in again.

### D6. An event's last change, for each member it concerns

`inbox_event_updates`: `did`, `club_did`, `event_rkey`, `change` (`cancelled`, `time`, `offWaitlist`) and `sort_at`, keyed by the first three. A newer change replaces an older one and takes a new place.

`upsertClubEvent` compares the stored row with the new one before writing. A status that becomes cancelled, or a different start or end on an event that isn't cancelled, writes a row for each member whose answer is Going or Maybe, waitlisted included. It goes by the times and not by the `rescheduled` status, since a second move leaves the status as it was. An event held for the first time, one coming back after a broken version, and one already over write nothing.

A read lists a row only while the member is confirmed, still answers Going or Maybe, may open the event, its end is ahead, and the change still holds: cancelled while it is cancelled, time while it isn't, off the waitlist while they have a place. Rows go with the event, its space, the membership and the account.

**Series.** Rows of one club, series and change, except `offWaitlist`, are one item: its event is the soonest, its place the newest, and it says how many dates it covers. Grouping by series, not by when the writes arrived, needs no guess about which belonged to one edit. Two dates cancelled weeks apart also share a row.

### D7. Knowing who came off a waitlist

`club_rsvps` gains `waiting`, whether the member was on the waitlist when last worked out. One function works it out again with `goingAndWaiting`, for one event, in the transaction that changed it: an answer written or deleted, the cap or the details changed, a member confirmed, removed or banned, or an account gone. A member who was waiting and now has a place gets an `offWaitlist` row. Changing their own answer away from Going clears `waiting` and tells them nothing.

A start-up step fills `waiting` for upcoming events with a cap, writing no rows.

*Alternative:* the event job queue that links activities. It is already queued for most of these, but not for a member leaving, and a place opening just before a ride shouldn't wait for a queue.

### D8. An approved request

`club_members` already has it: a membership without a confirmation, not banned, in a club the athlete may open. The AppView can't see join requests, so it can't tell an approval from a membership whose confirmation failed to be written. The card is right for both: "You're in", and Open finishes joining as it does today (`clubs/club-membership`). The card leaves at once on the device that opened it, as an answered invite does.

### D9. Two feature tokens

`inbox-reactions` for D1 to D4 and `inbox-clubs` for D5 to D8. Without a token the AppView neither sends nor counts those items, and `any` ignores them. A quote that also mentions the athlete is still sent to an older app as the mention.

### D10. What counts as new

`getUnreadCount.count` leaves out likes and reposts. The banner takes the same number, so it, the profile and You agree. Seeing the list still moves the seen time past new likes, so their dots go.

Likes are left out where candidates are picked, so a popular ride can't use up the count's window.

### D11. Existing records

The migration adds the columns and the table. A start-up backfill in one transaction, as `inbox_items` had (stopped midway, it starts again from nothing), writes rows for likes, reposts, quotes, follows (the earliest for each pair) and joins. Places follow D1, so for someone who uses the Inbox only what came after their last visit is new, and for anyone else the last 30 days.

## Risks / Trade-offs

- [The "none later" condition over many likes is slow] → Measure on Postgres with 50,000 likes, 3,000 of them on one ride, before the clients are built. If it passes 100 ms, limit the givers it looks at for each subject and note what that costs. Measured on December 25, 2026: 457 ms, so the newest 500 of each thing are judged and the row says "499+ others" past that; now 152 ms, and 66 for the count (docs/perf/appview-read-path.md).
- [`inbox_items` grows by a row for every like] → The table is narrow and its index leads with the athlete. Measure the backfill on a copy of 100,000 likes.
- [The AppView keeps that someone once followed after they unfollow] → D3's limits: never served, one use, gone with either account.
- [A club could write memberships for athletes who never asked, and each would get a card] → The card names the club and does nothing until Open. A club that is taken down, or that bans the athlete, gives none. Invites carry the same risk today.
- [A place is missed because something changed the waitlist without working it out again] → One function does it. A test compares `waiting` with the event page after each kind of change.
- [The seen time is one for all, so opening the Inbox in an older app marks as seen what that app can't show] → Accepted. The items are still listed after the update, without a dot.
- [An organiser who is going is told of their own cancellation] → Accepted. The club wrote it, and the AppView doesn't know which organiser did.

## Migration Plan

1. Deploy the AppView with the migration, both backfills and the new fields. Shipped clients send no token and see no change.
2. Release clients with `inbox-reactions`, then with `inbox-clubs`, or both together.

To roll back, release clients without the tokens. The rows can stay, since nothing else reads them.
