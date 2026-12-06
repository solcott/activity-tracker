# Design

## Context

The club page (`ClubUi`, iOS `ClubPage`) grew one tab at a time:
- a header card under the mosaic
- the main action on a line of its own
- a segmented control of Feed, Discussions, Stats and About
- each view drawn in its own style

`add-club-events` adds Events and turns the control into `AppViewRow`, a row of pills that scrolls on compact widths. The thread page (`ClubThreadUi`, iOS `ClubThreadPageView`) shows the post's fields one after another, followed by the comments block.

Neither page was designed against DESIGN.md's vocabulary:
- cards of rows
- section headings
- figures as value over label
- neutral badges
- one filled action per region

A member opening their club sees the header card and the Member button before any content.

The data this layout needs is already loaded or queryable:
- `ClubView` (identity, membership, rules, members)
- the club feed
- `club.getClubStats` (this week's totals per club sport)
- `club.getThreads` and `club.getThread`
- from `add-club-events`, `club.getEvents` (upcoming and past)

## Goals / Non-Goals

**Goals:**
- One layout on Android, desktop, web and iOS, from the decision round.
- A member sees the club's week first: the next ride and how the week is going.
- The header gets out of the way: folded for members, gone once scrolled.
- A thread reads as a post with replies, never as a chat.

**Non-Goals:**
- No new queries, lexicon fields or AppView changes.
- Nothing per day or per activity from stats (`clubs/club-stats` "Stats never reveal an activity").
- The Events view and event page, which `add-club-events` designs; this change places them.
- Club management screens (`redesign-club-management`).

## Decisions

### D1. The layout: This week at the club
The decision round dealt three structures (seed:27caf6f14ff077a2):
- **This week at the club**
- **Two pages: outside and in:** the member's page is the feed, and the other views are links to pages of their own.
- **Views in the title menu:** the views are picked from a menu in the bar's title.

The athlete chose **This week at the club**. Two pages would have replaced the view row that `add-club-events` builds and deepened every view by one page. The title menu hides Discussions and Stats from new members.

The page by viewer:
- **Member, any view but About:** the bar (back, ⋯), the identity row (D2), the This week card (D3), the view row, then the view.
- **Non-member, or anyone on About:** the full header (D2), the main action, the view row, then the view. A non-member opens on About, as today (`clubs/club-feed`).

The identity row, This week card and full header scroll away with the content. The view row pins under the bar once it reaches it, and the bar takes the club's name once the header is gone. Nothing above the view stays on screen while reading it.

### D2. Identity: a row for members, the full header for others
**The identity row** (members, every view but About) is one line:
- the 40px club avatar (with `ClubRow`'s corners)
- the name, semibold
- a muted line with the place and member count
- the trailing Member menu (outlined pill with a chevron)

**The full header** (non-members, and About for everyone):
- the mosaic (cover and home-area map), unchanged
- the 64px avatar overlapping the mosaic's lower edge
- the name in headline
- a muted line with sports icons, place and member count
- the visibility badge for a club that isn't public
- the main action at full width under the header: Join filled; Request to join, then Requested with Cancel; the "Invite only" note; Accept and Decline

The old header card goes. The identity sits on the page ground, as the activity page's title block does.

### D3. The This week card
Members only. It sits between the identity row and the view row on every view but About. It is a card with the heading "This week" holding:

1. **The next ride:** the first upcoming event that isn't cancelled (`club.getEvents`, `when: upcoming`), drawn as the Events view's card body:
   - the `EventDateBlock`
   - the name, with time and meeting place under it
   - the Going count as an `AppStat`
   - the member's answer as a neutral badge
   
   Tapping it opens the event page. With no upcoming event, this part is absent.
2. **The week strip:** Monday to Sunday, the week the stats use:
   - each day's initial over a mark
   - a ring in ink on a day with an event this week (from the same upcoming page and the past page, limited to this week)
   - today's initial in bold, and past days' marks muted
   
   Tapping a ringed day opens that event, or the Events view when the day has several.
3. **The week line:** a muted line from `club.getClubStats` for this week and the club's default sport: "9 members · 14 activities · 412 km". It is absent when stats are off for the viewer or nothing counted.

The strip shows only when the viewer can see the club's events. The card is hidden when its parts are all absent: no upcoming event, no events to see, and nothing counted this week.

**The strip marks event days only, not the days members rode.** The chosen sketch put a dot on each day a member rode. Stats serve totals only and never an activity's start time (`clubs/club-stats`), so the strip shows the club's planned rides instead. The week line carries what members did as totals. Showing ridden days would need a per-day aggregate from the AppView and a decision that a day's count doesn't reveal an activity. That is left as an open question.

*Alternative:* the next ride alone, with no strip. Rejected because the strip shows the week's rhythm (Tuesday and Saturday rides) at a glance, and the chosen sketch is built around it.

### D4. The view row
`AppViewRow` from `add-club-events`, unchanged:
- Feed, Events, Discussions, Stats and About, each offered by the same rules
- scrolls on compact widths
- pins under the bar

This change only moves it under the This week card, or under the main action.

### D5. The views
Each view keeps its behaviour and moves to the page vocabulary:
- **Feed:** the timeline's activity cards, 12dp apart. The empty line is as today.
- **Events:** as `add-club-events` designs it.
- **Discussions:**
  - New thread as the region's one filled pill, for members
  - a heading "Threads (n)" over one card of thread rows split by hairlines
  - each row: title (two lines), then the author and the start of the text muted, with the reply count and last activity trailing as a small stat
  - pinned threads first with the Pin icon; announcements with a neutral "Announcement" badge
  - an unread thread's title in semibold, with a 6px ink dot
- **Stats:**
  - the three choices (sport, period, rank by) as `AppMenuChip`s in a wrapping row
  - the totals as a `StatBlock` card (distance, time, elevation, activities)
  - "Board" over one card of rank rows (`RankRow`), the viewer's own row in the "you" tint
- **About:**
  - About text in a card
  - "Rules" over a card of numbered rule rows (title semibold, explanation muted)
  - "Members (n)" over a card of person rows with role badges, the first 8 then "All 37"

### D6. The thread page
A post with its replies, not a chat:
- **The bar:** back, with the title "Discussions", and ⋯ (Pin, Delete, Report by role).
- **The post card:**
  - the author's person line (avatar, name, role badge, time)
  - the title in title-large
  - the text
  - photos as the activity page's photo strip
  - the embed card
  - the like and reply counts as the shared `SocialCountsRow`
- **Replies:** under a "Replies (n)" heading, as cards of their own under the post card (the comments block's: one card per reply thread), since that block's paging, confirmations and moderation come with its layout and a lazy list can't page inside one card.
  - Each comment is a row with a 32px avatar, name and time, then its text, then Reply and its like.
  - Replies indent one level under their comment.
  - No bubbles, no right-aligned own messages, no grouping by time.
- **The reply field:** pinned at the bottom (`CommentComposer` on iOS, the comment field in Compose), reading "Reply to Carol's thread". Its paging and confirmations are the existing comments block's.
- **Wide windows:** the thread list stays beside the open thread, as today.

### D7. Wide windows
From 840dp (iOS: `sidePaneFits`):
- **The side pane** (400dp) holds the full header, the main action and, for members, the This week card.
- **The content pane** holds the view row and the view.

The identity row is not used on wide windows, since the side pane always shows the full header.

### D8. Platforms
Compose builds the page from `ui/adaptive` and `:app-common-ui`.

On iOS the page is a `List`:
- the identity row, This week card and header as rows of their own sections
- the view row as capsules in a horizontal `ScrollView` (from `add-club-events`) in a pinned section header
- each view's rows as sections

The new pieces go where the second use will find them:
- `WeekStrip` in `:app-common-ui` and `iosApp/iosApp/Design`
- the identity row as `ClubIdentityRow` beside `ClubRow`

Text with a rule is chosen in Kotlin (`ClubPageTexts` in `feature/club/api`):
- the week line
- the strip's day labels and accessibility text
- the reply field's hint

### D9. Accessibility
- The identity row reads "Lone Peak Riders, Draper, Utah, 37 members", then the Member menu as a button.
- The week strip reads as one element: "This week: rides Tuesday and Saturday, today is Thursday".
- Each day with an event is also its own button, named for the event.
- A thread row reads its title, "unread" when it is, then author, replies and last activity.
- A comment reads its author, time and text, then its actions.

## Risks / Trade-offs

- **The strip shows planned rides, not ridden days, which the chosen sketch suggested** → D3 explains why. The open question stays on the tracker, and ridden days can be added later without moving anything.
- **The This week card pushes the feed down on a phone** → It is at most about 170dp, it scrolls away, and it is hidden when empty.
- **The page now loads the club's first events page and this week's stats even on Feed** → Both are small, retained, and load beside the feed. A failure hides that part of the card rather than showing an error.
- **This change depends on `add-club-events`** (view row, `EventDateBlock`, `club.getEvents`) → It lands after that change, as the proposal says. Until events are on for a club, the card shows the week line alone.

## Open Questions

- Should the strip also mark the days members rode? It needs a per-day count from the AppView, and a rule that a day with one counted activity shows nothing or is rounded, so no activity's date is revealed.
