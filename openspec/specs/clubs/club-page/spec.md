# clubs/club-page Specification

## Purpose

Defines what athletes see of clubs in the clients: the Clubs tab, the club page in each membership state, creating a club, and the admin settings. These are drawn in each platform's own idiom from the shared design system.

## Requirements

### Requirement: A Clubs tab
The app SHALL have a Clubs top-level destination between Explore and You on every platform, switching two views, Your clubs and Discover, as `ui/card-pages` says a page's views switch. Your clubs SHALL show, in order:
1. the invite row, while invites are pending (`clubs/club-invites`)
2. Coming up, when there is any (`clubs/club-events`)
3. the athlete's clubs with their role, then those asked to join, marked Pending

Discover SHALL be club search (`clubs/club-search`). Create club SHALL be the bar's add icon in both views.

#### Scenario: New athlete
- **WHEN** an athlete with no clubs opens the Clubs tab
- **THEN** they see a line on what clubs are, club search and Create club

#### Scenario: Pending request
- **WHEN** Bob has asked to join an approval club
- **THEN** that club is in his list marked Pending

#### Scenario: Member opens the tab
- **WHEN** Alice, owner of one club and admin of another, opens the Clubs tab
- **THEN** it shows Your clubs, with both clubs badged Owner and Admin, and Discover one tap away

#### Scenario: Many clubs
- **WHEN** an athlete in twelve clubs opens the Clubs tab
- **THEN** Create club is in the bar, and no Create club button follows the list

### Requirement: The club page follows membership state
The club page's one main action SHALL depend on the viewer's state:

| Viewer | Main action |
|---|---|
| Not a member, `open` club | Join |
| Not a member, `approval` club | Request to join, which becomes Requested with Cancel |
| Not a member, `invite` club | An "Invite only" note, or Accept and Decline when they hold an invite |
| Member | A Member menu with Leave, plus Invite people and Manage club for owners, admins and moderators |

A club that isn't public SHALL carry its visibility badge.

#### Scenario: Member menu
- **WHEN** a member opens their club
- **THEN** the page shows a Member menu instead of Join

### Requirement: The club page's content
The club page SHALL show, on every view and to every viewer, one header holding:
- the cover photo when the club has one, else the club's ridge
- the avatar, the name as the page's headline, and a line with the sports, place and member count
- the badges the club has
- for a member, this week's figures
- for anyone else, the main action

About SHALL hold About, Rules, Home area and Members, each under its heading: About's text, the rules numbered, the home area on a map when the club has one, and Members as person rows with role badges, the first 8 then a way to all of them.

#### Scenario: Member on Feed
- **WHEN** a member opens Lone Peak Riders' Feed
- **THEN** the header shows the avatar, "Lone Peak Riders" as the headline, "Ride, Run · Draper, Utah · 37 members" and this week's figures, and the bar holds the Member menu

#### Scenario: Non-member
- **WHEN** a non-member opens an open club
- **THEN** the same header shows with Join in place of the figures

#### Scenario: No cover
- **WHEN** a club has a home area and no cover photo
- **THEN** the header shows the club's ridge, and the home-area map is on About

#### Scenario: Home area
- **WHEN** a viewer opens About of a club with a home area
- **THEN** its map is under Home area on About, and no map is in the header

### Requirement: Creating a club
Create club SHALL ask for:
- a name
- at least one sport
- optionally a home place and area, an avatar, a cover and a description
- who can find the club: Public, Unlisted or Private, default Public
- who can join: Anyone, Approve requests or Invite only, default Approve requests
- for a Public or Unlisted club, "Show members to anyone", default off, saying that non-members then see only the members who choose to be listed

Create SHALL be disabled until there is a name and a sport.

#### Scenario: Missing sport
- **WHEN** an athlete has entered a name and no sport
- **THEN** Create club is disabled

#### Scenario: Private club
- **WHEN** an athlete chooses Private
- **THEN** Show members to anyone is not offered, and the club is created without it

#### Scenario: Creator's own listing
- **WHEN** an athlete creates a club with Show members to anyone on
- **THEN** they are asked once, as any member joining it is, whether non-members may see them in its list

### Requirement: A failed create keeps the form
A failed create SHALL keep everything entered and say what failed.

#### Scenario: Create fails
- **WHEN** creating a club fails
- **THEN** everything the athlete entered is kept, and the page says what failed

### Requirement: Managing a club
An admin SHALL be able to:
- edit the club's about and profile
- approve and deny join requests
- make and remove moderators and members
- add, edit, reorder and delete rules

A moderator SHALL see only join requests and members. Each change SHALL be saved to the club's host at once, and a failure SHALL leave the earlier value shown and say what failed. An edited profile SHALL be saved whole or not at all wherever the host can be reached: its name, photo and description are kept in one record and the rest in another, so a write that fails SHALL be read back, and the other undone unless both were saved.

#### Scenario: Moderator
- **WHEN** a moderator opens Manage club
- **THEN** they see Join requests and Members & roles, and no profile, access or delete settings

#### Scenario: Offline
- **WHEN** an admin changes the join policy with no connection
- **THEN** the app says it couldn't save, and the earlier policy stays shown

#### Scenario: Half an edited profile is refused
- **WHEN** an admin saves a new name and new sports and the host takes the sports but refuses the name
- **THEN** the sports are put back, the app says it couldn't save, and the form keeps the edit

#### Scenario: Leaving while a profile saves
- **WHEN** an admin goes back while an edited profile is being written
- **THEN** both the name and the rest are still saved

### Requirement: Owners also manage admins and owners
An owner SHALL also be able to make and remove admins and owners, set the access choices (who can find the club, who can join, and for a Public or Unlisted club "Show members to anyone") and "Show this club in Activity Tracker", hand the club over, and delete the club. No one else SHALL be offered these.

#### Scenario: Admin's view
- **WHEN** an admin opens Manage club
- **THEN** they see no access choices, Hand over, Delete club, Make admin or Make owner

#### Scenario: Going Private
- **WHEN** an owner makes a club that shows its members Private
- **THEN** Show members to anyone is turned off and no longer offered, so making the club Public again doesn't show its members until an owner turns it back on

### Requirement: Clubs open from links
A club SHALL open from `/club/{handle or DID}`, and `/clubs/invites` SHALL open the Inbox over the Clubs tab, on the web app's own paths, the app's https links and the app's scheme. A club the AppView can't read SHALL open on an "Unavailable in Activity Tracker" state. A link to a page over a club (Manage club and its pages, Invite people, an event, a race's results, a goal or a thread) SHALL open the same page whether it names the club by handle or DID; when the handle can't be resolved, it SHALL open the club page alone, which says the club couldn't be shown.

#### Scenario: Shared link
- **WHEN** someone opens a link to a public club
- **THEN** the app opens that club's page on the Clubs tab

#### Scenario: Club sub-page by handle
- **WHEN** someone opens `/club/trails.example.com/settings/verified`
- **THEN** the club's Verified organizations page opens over Manage club, as it does from the link with the club's DID

#### Scenario: Unknown club handle
- **WHEN** a link to a club's event names a handle that doesn't resolve
- **THEN** the club page opens alone and says the club couldn't be shown

### Requirement: Club screens load like every other screen
Every club screen SHALL load, fail and retry as ui/content-loading defines. On iOS, every club screen SHALL be drawn natively in SwiftUI in the shared screens' words.

#### Scenario: Load failure
- **WHEN** the club page fails to load
- **THEN** it shows the shared error with Retry

### Requirement: The Clubs tab opens on the right view
The Clubs tab SHALL open on Your clubs when the athlete has any club, request or invite, and on Discover otherwise, and SHALL keep the view chosen while the session lasts. Its bar SHALL offer search on both views, switching to Discover with the field focused.

#### Scenario: Search from Your clubs
- **WHEN** Alice taps search on the bar while Your clubs shows
- **THEN** the tab switches to Discover with the search field focused

#### Scenario: Back to the tab
- **WHEN** Alice chooses Discover, opens another tab, and comes back
- **THEN** the Clubs tab still shows Discover

### Requirement: Manage club has a People and a Club view
Manage club SHALL switch two views (`ui/card-pages`), opening on People: People holds join requests, pending invites and members with their roles; Club holds the profile, access, rules, features and ownership. A viewer who may manage only people SHALL get People with no control.

#### Scenario: Owner opens Manage club
- **WHEN** an owner opens Manage club with two join requests
- **THEN** it opens on People, with "2 waiting to join" and a card for each request

#### Scenario: Moderator's view
- **WHEN** a moderator opens Manage club
- **THEN** they see People alone, with no view control

### Requirement: Join requests are decided on cards
Each join request SHALL be a card with the person, Decline and Approve, under a count of those waiting. With none waiting the People view SHALL say "No one is waiting to join".

#### Scenario: Approving
- **WHEN** an admin approves Tess's request
- **THEN** her card leaves the requests, and she is listed among the members on the next load

### Requirement: Members carry their role and a menu
Each member SHALL be a person row with their role as a neutral badge and a menu holding only the role changes and removal the viewer may make to them.

#### Scenario: Admin's menu on a moderator
- **WHEN** an admin opens the menu on a moderator's row
- **THEN** it offers Remove role and Remove from club, and no Make admin or Make owner

### Requirement: The club's week leads for members
On every view but About, and on About too in a wide window, where the week has a trailing column of its own, a member SHALL see the club's week between the header and the views, holding, each only when there is something to show:
- the club's next upcoming event that isn't cancelled, with its date, name, time, meeting place, Going count and the member's own answer, opening the event page
- the week from Monday to Sunday, marking today and each day with one of the club's events, a marked day opening its event (or Events when it has several)
- a row per club goal in progress, under a rule: its name, its total, how it stands against even pace and how many joined, a bar with an ink tick at even pace, and Join, or Joined once the member has; the row opens the club goal's page

The week SHALL show nothing about which days members were active, and SHALL be absent when none of its parts has anything to show. A non-member SHALL never see it.

#### Scenario: Next ride
- **WHEN** a member opens their club on Thursday and the next event is Saturday's ride, which they answered Going
- **THEN** Saturday's ride shows under the header with "You're going", and the week marks Tuesday and Saturday with Thursday as today

#### Scenario: No events
- **WHEN** a member opens a club with events off and 14 counted activities this week
- **THEN** the header shows this week's figures and the views follow it

#### Scenario: Nothing this week
- **WHEN** a member opens a club with no events, no goal in progress and nothing counted this week
- **THEN** the header has no figures, and the views follow it

#### Scenario: Ridden days stay private
- **WHEN** a member opens the club after another member rode on Wednesday
- **THEN** Wednesday is not marked

#### Scenario: A club goal in progress
- **WHEN** a member opens Wasatch Riders on Dec 11 with "10,000 km in December" at 3,920 km and 38 joined
- **THEN** the goal's row reads "3,920 km · 1 day ahead · 38 joined" with its bar and Join

### Requirement: Steward clubs show Our trails
An approved steward club's page SHALL offer an Our trails view after Events, listing every trail and segment it looks after, closed first then open. Each row SHALL show the name, the notice or tags with when it was last updated, and its status. For members who may post, a row's status SHALL open the status sheet: Open or Closed, a reopening date, a notice, condition tags and up to 4 photos, posted as the club. Those members SHALL also be able to post one update to several trails.

#### Scenario: Closing a trail
- **WHEN** an admin taps Corner Canyon's Open, chooses Closed until May 3 and posts
- **THEN** the update is posted as the club, and Corner Canyon moves under Closed

#### Scenario: A rider looks
- **WHEN** a rider who isn't a member opens Our trails
- **THEN** they see the trails and statuses, and tapping a row opens the trail

### Requirement: Manage club's Stewardship section
An organization club's Manage club SHALL show, in its Club view, a Stewardship section with its domain, its application or stewardship state, and who may post updates.

#### Scenario: Before verifying
- **WHEN** an owner of an organization club with no domain opens Manage club's Club view
- **THEN** Stewardship offers "Use your own domain", and Apply is held back until it verifies

### Requirement: Our trails marks status with a status badge
Each Our trails row's status SHALL be a status badge: Closed in the error tint with the closed icon, as the trail page's band shows it, and Open in the notice tint with the check. It SHALL never be drawn in trail-sign black or another trail-rating colour.

#### Scenario: Closed reads as the trail page does
- **WHEN** a rider sees Corner Canyon closed on Our trails and then opens the trail
- **THEN** both show Closed in the error tint with the closed icon

#### Scenario: Open
- **WHEN** a rider sees Round Valley open on Our trails
- **THEN** its status is Open in the notice tint with the check, not an outlined pill

### Requirement: A Public club shows its goals to non-members
A signed-in non-member of a Public club SHALL see, under the club's main action and above the views, a card per club goal in progress: a kicker with the goal's span, its name, its total and how it stands against even pace, a bar with an ink tick at even pace, and a line saying how many members' activities it comes from and to join the club to take part. It SHALL offer no Join for the goal, no riders and no joined count.

#### Scenario: Visitor
- **WHEN** a signed-in non-member opens Public Wasatch Riders with "10,000 km in December" in progress
- **THEN** they see "DECEMBER GOAL", the goal's name, "3,920 km · 1 day ahead", its bar and "From 41 members' rides. Join the club to take part."

### Requirement: Owners and admins set club goals from the club page
A club's owners and admins SHALL find New club goal in the club page's member menu and, while the club has no goal in progress, as a row at the foot of the club's week ("Set a club goal"). Both SHALL open the new club goal form (`goals/club-goals`). No other member SHALL be offered either.

#### Scenario: Admin with no goal
- **WHEN** an admin opens their club, which has no goal in progress
- **THEN** the club's week ends with "Set a club goal", and the member menu offers New club goal

### Requirement: Create club and Edit club warn about a reserved name
Create club and Edit club SHALL check the name against reservations shortly after typing stops, and while it is reserved for someone else SHALL show under the name field, in the warning tone, that the name is reserved and that unless the club belongs to that organization it will show as its handle. Create and Save SHALL stay enabled. A failed check SHALL show nothing.

#### Scenario: Typing a reserved name
- **WHEN** an athlete types "Specialized" as a new club's name
- **THEN** the field says "Specialized" is a reserved name and the club will show as its handle unless it belongs to Specialized, and Create club stays enabled

#### Scenario: Check fails
- **WHEN** the name check can't reach the AppView
- **THEN** no warning shows and the form works as before

### Requirement: The club page shows outside verification and withheld names
The club page's header SHALL show a counted outside verification as the "Verified by" chip, and its handle with the Name reserved chip when its name is withheld.

#### Scenario: Withheld club
- **WHEN** a viewer opens a club whose name "Specialized" is withheld
- **THEN** the header shows its handle and the Name reserved chip

### Requirement: A club's description takes mentions
The description in Create club and Edit club SHALL take mentions (`feed/mentions`), and About SHALL show them as links to whoever they may be links for. Edit club SHALL open with every mention the description holds, and saving SHALL keep those whose words were left alone. The description SHALL be saved with its mentions as the rest of the profile is, whole or not at all.

#### Scenario: Naming who leads
- **WHEN** an admin writes "Tuesday rides are led by @dana.test" with Dana picked, and saves
- **THEN** a member who opens About can choose "@dana.test" to open Dana's profile

#### Scenario: Another word changed
- **WHEN** another admin later corrects a word elsewhere in it and saves
- **THEN** Dana's mention is as it was

#### Scenario: Creating a club
- **WHEN** an athlete mentions a trail in a new club's description and creates it
- **THEN** the new club's About shows the trail's name as a link

#### Scenario: Half the save is refused
- **WHEN** the host takes the mentions and refuses the description's new words
- **THEN** the form keeps the edit, and About shows the earlier words with their earlier mentions

#### Scenario: The connection drops halfway
- **WHEN** the mentions were written and the host can't be reached for the words, nor to undo it
- **THEN** About shows the earlier words with no links until the edit is saved again, and never a link over the wrong words

### Requirement: A description doesn't tell who is a member
To a reader who isn't a confirmed member of the club, a person mentioned in its description SHALL be a link only if they admit everyone's mentions, or if the club shows its members to that reader and the person is one who chose to be listed (`clubs/club-membership`). Otherwise the name SHALL be plain text, whether that is because the person is a member who isn't shown or because the mention doesn't count, and nothing SHALL tell the two apart. A place SHALL be a link as in any text.

#### Scenario: A member who isn't listed
- **WHEN** a non-member reads a description that mentions Dana, a member who admits only mutuals and isn't listed
- **THEN** "@dana.test" is plain text, as it would be had Dana left

#### Scenario: A listed member
- **WHEN** the club shows its members, Wanda chose to be listed, and a signed-in non-member reads the description that mentions them
- **THEN** "@wanda.test" is a link

#### Scenario: In a non-member's Inbox
- **WHEN** a description mentions Dana, who isn't listed, and someone outside the club who admits everyone's mentions
- **THEN** that person's Inbox lists it with their own name as a link and "@dana.test" as plain text

#### Scenario: Signed out
- **WHEN** someone signed out reads it
- **THEN** Wanda's name is plain text, and that of an organization that admits everyone is a link

#### Scenario: The club stops showing its members
- **WHEN** an owner turns off Show members to anyone
- **THEN** "@wanda.test" becomes plain text for non-members, and stays a link for members

### Requirement: The writer is told that anyone can read it
While a club that isn't Private has a person mentioned in its description, one line under the field SHALL read "Anyone can read this, including the names of people you mention." It SHALL follow the club's visibility as it's chosen in Create club, SHALL be the same whoever is mentioned, and SHALL NOT stop the club being saved.

#### Scenario: In a Public club
- **WHEN** an admin picks Dana in the description
- **THEN** the line shows, whether or not Dana lets non-members see them, and Save still works

#### Scenario: Only a trail
- **WHEN** the description mentions a trail and no person
- **THEN** no line shows

#### Scenario: Creating a Private club
- **WHEN** an athlete mentions someone in a new club's description and then chooses Private
- **THEN** the line goes, and returns if they choose Unlisted

### Requirement: The Member menu stays in reach
The Member menu SHALL be in the page's bar on every view, and SHALL stay there once the header has scrolled away. On the web, whose pages have no bar of their own, it SHALL stand beside the club's name, and in a phone-width window under the header's words, where a non-member's main action is, so the name keeps the width.

#### Scenario: Far down the feed
- **WHEN** a member has scrolled well down their club's feed on a phone
- **THEN** the bar shows the club's name and the Member menu

#### Scenario: A long name on a phone-width web page
- **WHEN** a member opens "Draper Trail Alliance" in a web window 390dp wide
- **THEN** the name has the row to itself beside the avatar, and the Member menu stands under the header's words

### Requirement: The header holds the week's figures
A member's header SHALL show this week's club totals for the club's default sport, headed "This week", as up to three figures: members, activities and, for a sport with one, distance. With nothing counted this week the figures and their heading SHALL be absent. A non-member SHALL never see them.

#### Scenario: A busy week
- **WHEN** 17 members have counted 48 rides over 413 km this week
- **THEN** the header shows 17, 48 and 413 km as figures under "This week"

#### Scenario: A sport without distance
- **WHEN** a climbing club's one member has counted one session this week
- **THEN** the header shows 1 member and 1 activity, and no distance

### Requirement: The club's colour
The header SHALL be drawn on the club's own colour: a deep step of the quiet tone its avatar takes (sage, sand, slate or clay), the same on every platform and at every visit, whether or not the club has an avatar picture. The same ground SHALL be used in light and dark. Its text SHALL be white or muted white and meet 4.5:1, and its marks and buttons SHALL be white, never violet or amber.

#### Scenario: Two platforms
- **WHEN** a member opens the same club on an iPhone and on the web
- **THEN** both headers are the same colour

#### Scenario: Join on the club's colour
- **WHEN** a non-member opens a club whose colour is clay
- **THEN** Join is a white button with a clay label

### Requirement: A club without a cover photo has its own ridge
A club with no cover photo SHALL show three mountain ranges at the header's foot, in steps of the club's colour, lighter toward the front. The ranges SHALL have pointed summits and straight, broken slopes, never curves. Their skyline SHALL come from the club's identity alone: the same at every visit and on every platform, unchanged by its name, members or activity. A wider window SHALL show more of the skyline, not a stretched one. The ridge SHALL be decoration, unread by screen readers.

#### Scenario: Two clubs
- **WHEN** a member opens Android Smoke and then Lone Peak Riders, neither with a cover photo
- **THEN** each opens on a skyline of its own

#### Scenario: Renaming
- **WHEN** an admin renames the club
- **THEN** its colour and skyline stay as they were

#### Scenario: A club of one
- **WHEN** the only member of a club with no photo and no events opens it
- **THEN** the header shows its name, figures and ridge, as a busy club's does

### Requirement: The sun is up on a day with a club event
While one of the club's events that isn't cancelled falls on the member's today, the ridge SHALL show a sun over its far range. It SHALL rise the first time the page shows it in a visit, and stand in place at once with reduced motion on. The event's own row or its marked day SHALL say the same in words. A viewer who may not see the club's events SHALL never see the sun.

#### Scenario: Ride day
- **WHEN** a member opens the club on the morning of its Saturday ride
- **THEN** the sun rises over the ridge, and Saturday's ride leads the club's week

#### Scenario: Cancelled
- **WHEN** today's only event is cancelled
- **THEN** there is no sun

#### Scenario: Outsider
- **WHEN** a viewer who can't see the club's events opens it on a ride day
- **THEN** the ridge has no sun

### Requirement: A cover photo stands alone
A club with a cover photo SHALL show no ridge, sun or other artwork anywhere in its header, and no text SHALL be set on the photo. Below 600dp the photo SHALL run edge to edge from the window's top, under the bar, with the words under it on the club's colour. From 600dp it SHALL stand beside the words in one frame with rounded corners. The bar's buttons SHALL stay readable over any photo. While the photo loads, or when it can't be loaded, its place SHALL be the club's plain colour.

#### Scenario: Member of a club with a cover
- **WHEN** a member opens the Feed of a club with a cover photo on a phone
- **THEN** the photo fills the top of the page edge to edge, the name and this week's figures are under it on the club's colour, and there are no mountains

#### Scenario: Harsh photo
- **WHEN** the cover is a high-contrast picture of rock
- **THEN** Back and Member still read clearly over it

#### Scenario: Photo fails
- **WHEN** the cover can't be loaded
- **THEN** its place is the club's plain colour, with no ridge

#### Scenario: Adding a cover
- **WHEN** an admin adds a cover in Edit club to a club without one, and returns
- **THEN** the photo has taken the ridge's place

### Requirement: Every view starts the same distance under the tabs
The first thing in each of the club page's views SHALL sit 16 under the tab line as it is seen, whether it is a heading, a button, a row of chips or a card. Space around a control that only makes it easier to press SHALL NOT add to that distance.

#### Scenario: Going between views
- **WHEN** a member goes from Feed to Events to Stats at the default text size
- **THEN** the first card's avatar, New event and the row of chips each start 16 under the tab line

#### Scenario: No button to lead
- **WHEN** a viewer who can't add events opens Events
- **THEN** the Upcoming heading starts where the button would
