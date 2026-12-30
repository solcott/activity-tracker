# clubs/club-feed Specification

## Purpose

Defines a club's feed: which of its members' activities it shows each viewer, who may read it, its order and paging, and the two ways an athlete keeps activities off club feeds.

## Requirements

### Requirement: A club feed holds members' activities the viewer can already see
A club's feed SHALL list its confirmed members' activities, newest first by start time, each only when the viewer could already open it from the member's profile: tier, blocks either way, the viewer's mutes and labels SHALL apply as they do elsewhere, and each activity SHALL be served at the viewer's own view of it. Joining a club SHALL never widen who sees an activity.

#### Scenario: Followers-only activity
- **WHEN** a club member posts a Followers activity, and one club member follows them and another doesn't
- **THEN** the follower sees it in the club feed and the other member doesn't

#### Scenario: Muted member
- **WHEN** a viewer has muted a club member
- **THEN** that member's activities are left out of the viewer's club feed

#### Scenario: Taken down
- **WHEN** a member's activity carries a `!takedown` label
- **THEN** it shows in no club feed

### Requirement: Club feed membership is checked when read
Whose activities a club feed holds SHALL follow the club's confirmed members (both the membership and its confirmation) when the feed is read: an activity recorded before the athlete joined SHALL show, and an athlete who has left SHALL drop out at once. An app half of a membership (`app` with at most `member` beside it) SHALL contribute no activities.

#### Scenario: Recorded before joining
- **WHEN** an athlete joins a club, having recorded a Public activity the day before
- **THEN** that activity shows in the club feed

#### Scenario: Left the club
- **WHEN** a member leaves the club
- **THEN** none of their activities show in its feed any more

### Requirement: Who may read a club feed
A club feed SHALL be served to the club's confirmed members, and to a signed-in non-member who may see a club that shows its members. To anyone else, and for a club taken down or that the AppView can't fully read (Limited or Unavailable), it SHALL be refused as it is for the club's members.

#### Scenario: Members only
- **WHEN** a non-member asks for the feed of a club that doesn't show its members
- **THEN** the AppView refuses it

#### Scenario: Members listed to anyone
- **WHEN** a signed-in non-member asks for the feed of a club that shows its members
- **THEN** they get the feed, holding only listed members' activities they can already see

### Requirement: A club feed pages like the timeline
A club feed SHALL return pages of up to the requested limit with a cursor for the next page, ordered by start time then by URI, so that paging never repeats or skips an activity while nothing changes.

#### Scenario: Next page
- **WHEN** a viewer asks for the next page with the cursor the first page returned
- **THEN** it continues with the activities older than the first page's last, with none repeated

### Requirement: An activity can be kept off club feeds
An athlete SHALL be able to keep one activity off every club feed with "Show in club feeds", on the Save step, Manual activity, a single-file import and Edit activity, inside Who sees it. The switch SHALL be offered only to an athlete in at least one club, and SHALL start from their default. An activity kept off SHALL show in no club feed and SHALL keep its visibility everywhere else; only the fact that it's kept off clubs SHALL be public.

#### Scenario: Kept off
- **WHEN** an athlete saves an activity with Show in club feeds off
- **THEN** it shows in none of their clubs' feeds and still shows on their profile and in followers' timelines as its visibility allows

#### Scenario: Not in a club
- **WHEN** an athlete in no club opens the Save step
- **THEN** Who sees it offers no club feed switch

### Requirement: Club feed defaults
An athlete SHALL be able to choose whether their activities show in club feeds by default, and to turn their activities off for one club. Both choices SHALL be kept privately in their own space, follow them across devices, and be read only by them and the AppView. Turning a club off SHALL hide all their activities, past and future, from that club's feed until turned back on. A new activity SHALL take "Show in club feeds" from the default. The default SHALL be on.

#### Scenario: One club off
- **WHEN** an athlete turns their activities off for one club
- **THEN** none of their activities show in that club's feed, and their other clubs' feeds are unchanged

#### Scenario: Default off
- **WHEN** an athlete turns the default off and saves a new activity
- **THEN** its Show in club feeds switch starts off

### Requirement: The club page's Feed
The club page SHALL offer Feed, Events, Discussions, Stats and About as one control, About holding About, Rules and Members. On compact widths the control's pills SHALL scroll in one row, keeping the selected one in view. A member SHALL land on Feed and a non-member on About. Each tab SHALL be offered only to viewers who may read it (Events: clubs/club-events; Discussions: confirmed members).

#### Scenario: Empty feed
- **WHEN** a viewer opens Feed and no activity in it is one they may see
- **THEN** it says "No activities you can see yet", drawing activities, when there are some, with the timeline's activity card

#### Scenario: Member opens their club
- **WHEN** a member opens their club
- **THEN** the page opens on the Feed tab, with Events, Discussions, Stats and About beside it

#### Scenario: Non-member
- **WHEN** a non-member opens a club that doesn't show its members and isn't Public
- **THEN** the page shows About, Rules and Members with no Feed, Events, Discussions or Stats tab

#### Scenario: Non-member of a club that shows members
- **WHEN** a signed-in non-member opens a club that shows its members
- **THEN** the page opens on About and offers Feed beside it, with no Discussions or Stats tab

#### Scenario: Non-member of a Public club
- **WHEN** a signed-in non-member opens a Public club
- **THEN** the page opens on About and offers Events beside it, with no Discussions or Stats tab

#### Scenario: Phone width
- **WHEN** a member opens Stats on a phone
- **THEN** the control scrolls so Stats is in view

### Requirement: The club page's header on Feed
Every viewer SHALL see the same full header on every tab (`clubs/club-page`), followed on every tab but About by a member's club week (in a wide window the week is in the trailing column on every tab). The header and the week SHALL scroll away with the view, the tab control SHALL pin under the bar once it reaches it, and the bar SHALL take the club's name once the header has gone. In a wide window the header SHALL run across the page and scroll away with it, over two columns: the tab control and its view, and a trailing column holding the club's week or a visitor's goals. With nothing for the trailing column, the view SHALL take one readable column.

#### Scenario: Scrolling the feed
- **WHEN** a member scrolls their club's feed
- **THEN** the header and the club's week scroll away, the tab control stays under the bar, and the bar shows the club's name

#### Scenario: Scrolling the board
- **WHEN** a member scrolls their club's leaderboard
- **THEN** the control stays under the bar and the header stays out of view

#### Scenario: Scrolling threads
- **WHEN** a member scrolls their club's threads
- **THEN** the control stays under the bar and the header stays out of view

#### Scenario: Scrolling events
- **WHEN** a member scrolls their club's events
- **THEN** the control stays under the bar and the header stays out of view

#### Scenario: Non-member scrolls About
- **WHEN** a non-member scrolls a club's About
- **THEN** the header, with the main action, scrolls away and the control stays under the bar

#### Scenario: Wide window
- **WHEN** a member opens their club on a tablet in landscape
- **THEN** the header runs across the page with the Member menu in the bar, Feed and its control are under it, and the club's week is in the trailing column

### Requirement: Club feed settings
Settings SHALL have a Clubs page holding:
- the default "Show my activities in club feeds"
- the default "List me in club stats"
- for each club the athlete is in, a strip whose summary names that club's choices, opening to a Feed switch, a Stats switch and, for a club that shows its members, a "Show me to non-members" switch

Each choice SHALL show at once, and when it can't be queued SHALL show the earlier value with what failed.

#### Scenario: Both choices summarised
- **WHEN** an athlete is in a club's feed and not in its stats
- **THEN** that club's strip summary says so

#### Scenario: From the club page
- **WHEN** a member turns off Show my activities here in the Member menu
- **THEN** Settings → Clubs shows that club's Feed switch off

#### Scenario: Changed offline
- **WHEN** an athlete turns a club's Feed switch off while offline
- **THEN** the switch shows off at once, and the choice is published once the device is back online

#### Scenario: Save fails
- **WHEN** a per-club switch can't be queued because the session can't reach the athlete's spaces
- **THEN** it returns to its earlier value and the page says it couldn't save

#### Scenario: Listing offered only where it applies
- **WHEN** an athlete is in one club that shows its members and one that doesn't
- **THEN** only the first club's strip offers Show me to non-members

### Requirement: Stats switches follow the default
While "List me in club stats" is off, each club's Stats switch in Settings → Clubs SHALL stay shown, dimmed, saying it is off for every club.

#### Scenario: Stats default off
- **WHEN** an athlete turns off List me in club stats
- **THEN** every club's Stats switch is dimmed and says it is off for every club

### Requirement: Club choices in the Member menu
A member's Member menu on the club page SHALL offer "Show my activities here" and "List me in this club's stats", and, in a club that shows its members, "Show me to non-members", which are the same per-club choices as Settings → Clubs.

#### Scenario: Stats from the club page
- **WHEN** a member turns off List me in this club's stats in the Member menu
- **THEN** Settings → Clubs shows that club's strip as not in stats

#### Scenario: Listing from the club page
- **WHEN** a member turns on Show me to non-members in the Member menu
- **THEN** non-members see them in that club's member list, and Settings → Clubs shows the switch on

### Requirement: A non-member's club feed holds listed members only
A club feed served to a non-member SHALL hold only the activities of members who chose to be listed in that club, each under the same rules as for a member (tier, blocks, mutes, labels, kept off club feeds), so that the feed reveals no membership the member list doesn't.

#### Scenario: Unlisted member's public activity
- **WHEN** Bob, a member not listed in a club that shows its members, saves a Public activity
- **THEN** it shows in members' view of the club feed and not in a non-member's

### Requirement: Club choices are queued
A choice on the Clubs page SHALL be queued (`data/outbox`), also offline, and published when the device can reach the server. One the server refuses SHALL be listed in the upload queue as the Clubs settings, with Retry and Discard.

#### Scenario: Refused choice
- **WHEN** the server refuses a queued change to a club's Stats switch
- **THEN** the switch keeps its new value and the upload queue lists the refused Clubs settings change
