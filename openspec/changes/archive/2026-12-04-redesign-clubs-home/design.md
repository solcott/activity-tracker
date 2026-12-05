# Design

## Context

Clubs home (`ClubsHomeUi`, iOS `ClubsHomeView`) is one `ListScreen` with a bare Invites row, Your clubs rows with a role badge, a Find clubs row that opens `ClubSearchScreen`, Near you and a full-width Create club button. Club search (`ClubSearchUi`, `ClubSearchView`) is a separate page with a field, sport chips and divided rows. Neither uses the redesigned vocabulary: section headings over cards of rows, the Inbox's lilac tint for things waiting, a page's views on a segmented control, neutral `MarkBadge`s (DESIGN.md).

The state already carries everything this layout shows: `ClubsHomeContent` (clubs, invites as `ClubInvite` with their `ClubViewBasic`, requested, nearby) and `ClubSearchState` (query, sport, Near me, paged results). An invite doesn't carry who sent it. `add-club-events` adds Coming up (`club.getUpcomingEvents`), which this layout places.

## Goals / Non-Goals

**Goals:**
- One layout for the tab on Android, desktop, web and iOS, from the decision round.
- One club row for every list of clubs.
- Room for `add-club-events`' Coming up without a second redesign.

**Non-Goals:**
- No new data: no unread counts, no "who invited you", no new queries. Lines show only what the state holds.
- The club page and club management (`redesign-club-page`, `redesign-club-management`).
- Changing what search matches or who sees which club (`clubs/club-search`).

## Decisions

### D1. The layout: Your clubs | Discover
The decision round dealt three structures (seed:da464bc2f8c46802): two views on a segmented control, a map of nearby clubs under an avatar rail, and search first. The athlete chose **Your clubs | Discover**. The map put a large picture in front of members who mostly want to open their own club. Search first did the same with a field.

The tab is a large title ("Clubs") with a search icon, then an `AppSegmentedControl` (iOS a segmented `Picker`) with two segments, following DESIGN.md's "A page's views":
- **Your clubs:** in this order, the invite row (D3), Coming up (D4), then "Your clubs (n)" over one card of club rows (D2), with the clubs asked to join last, marked Pending, then Create club.
- **Discover:** club search drawn in the tab (D5).

The tab opens on Your clubs when the athlete has any club, request or invite, and on Discover otherwise (`isNew`). The chosen view is held by the presenter for the session (retained across tab switches), not saved. The search icon switches to Discover and focuses the field.

*Alternatives:* a single long list (today's). Rejected because search and Near you push the athlete's own clubs down, and the two jobs (open mine, find more) rarely happen in the same visit.

### D2. One club row
`ClubRow` (Compose in `feature/club/ui`, iOS in `iosApp/iosApp/Design`), drawn like a person row in a card of rows split by hairlines:
- a 40px avatar with 12px corners, so a club never reads as a person's round avatar; with no avatar, the club's initial on a tone picked from its DID
- the name in semibold, up to two lines
- one muted line, chosen by `ClubTexts.rowLine` in `-api` so both UIs say the same:
  - your clubs: the place and member count ("Draper, Utah · 37 members")
  - asked to join: "Waiting for approval"
  - search and Near you: sports, distance when ranked by distance, member count, then "Ask to join" or "Invite only" when not open ("Ski touring · 18 km · 23 members · Ask to join")
- trailing: a neutral `MarkBadge` with the role (Owner, Admin, Moderator; none for a member) or Pending; nothing in search rows. The whole row opens the club.

No Join button on rows: joining stays on the club page, where its state and rules are (`clubs/club-page`).

### D3. Invites lead, in the Inbox's tint
While any club invite waits, Your clubs opens with one row on the Inbox's quiet lilac (DESIGN.md's Inbox banner tint):
- one invite: the club's avatar, its name, and its sports and member count, with a filled **View**
- several: the first three clubs' avatars overlapped, "3 club invites", with a filled View

The whole row and View open the Inbox (`graph/people-inbox`), where invites are answered. It is the one filled action on the view, so what waits on the athlete is the loudest thing on it.

*Alternative:* View opening the club page. Rejected: answering happens in the Inbox, and the club page already shows an invited viewer Accept and Decline.

### D4. Coming up
`add-club-events` defines the section. On this layout it sits between the invite row and Your clubs: the heading "Coming up", then up to three cards in a row that scrolls sideways, each the event's date block (`EventDateBlock`), title, club name and the athlete's answer. It is absent until that change lands and whenever nothing is coming. This change leaves a slot in the Your clubs view's order, so `add-club-events` only fills it.

### D5. Discover is club search, in the tab
Discover draws `ClubSearchScreen`'s content: the search field, a row of choice chips (Near me first, then each sport group), then results under a heading: "Near you (n)" with Near me and no query, "Clubs (n)" otherwise, as club rows in a card, paged. Create club follows the results as an outlined button, so an athlete who finds nothing can start one.

The search presenter becomes a SubCircuit sub-screen (`ClubDiscoverSubScreen`, `compose-screens.md`) that Clubs home composes and `ClubSearchScreen` also draws, so search has one presenter and one UI. `ClubSearchScreen` stays, with its back bar, for its link and for anywhere that opens search directly. Near me is on by default in Discover when the app knows where the athlete goes. Clubs home's own `nearby` list leaves the Your clubs view and its content: Discover's Near you replaces it.

*Alternative:* keep Discover as a row that opens `ClubSearchScreen`. Rejected: that is today's Find clubs row, and the view would hold nothing.

### D6. A new athlete
With no clubs, requests or invites, the tab opens on Discover with a notice above the field ("Clubs" and one line on what they are, DESIGN.md's Notices), then search, Near you and Create club. Your clubs, if chosen, shows the same line and Create club.

### D7. Create club
An outlined pill with a violet label, centred at the end of each view (Your clubs after the card, Discover after the results). It is hidden for a session that must sign in again, whose notice replaces the view's intro (`signInAgainItem`, iOS `SignInAgainNoticeRow`) as today.

### D8. Platforms and sizes
One readable column (720dp) at every width, as the feed. On iOS, a grouped `List` with `SectionHeader`s, the segmented `Picker` under the navigation title, the search icon as a toolbar item, and the invite row as a section of its own. Loading, failure and refresh follow `ui/content-loading` per view: Your clubs as `ClubsHomeState.content`, Discover as the search's paged state.

### D9. Accessibility
The segmented control reads as two tabs with the selected one said. A club row reads as one element: name, role or Pending, then its line. The invite row reads "Invite from Sandy Trail Runners, View" or "3 club invites, View". Avatars are decorative.

## Risks / Trade-offs

- [Discover is one tap away, so an athlete with clubs may never browse] → The search icon is always on the bar, and the tab opens on Discover for athletes with no clubs.
- [The sub-screen moves search's presenter, so `ClubSearchPresenterTest` and the search fixtures move with it] → The tasks move the tests with the code, and `ClubSearchScreen`'s link keeps working.
- [Dropping Clubs home's `nearby` loses a query on the Your clubs view] → Discover's search ranks by distance already; the presenter loads nothing until the view is shown.
