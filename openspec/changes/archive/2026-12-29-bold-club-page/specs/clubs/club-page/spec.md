# clubs/club-page

## MODIFIED Requirements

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

### Requirement: Owners and admins set club goals from the club page
A club's owners and admins SHALL find New club goal in the club page's member menu and, while the club has no goal in progress, as a row at the foot of the club's week ("Set a club goal"). Both SHALL open the new club goal form (`goals/club-goals`). No other member SHALL be offered either.

#### Scenario: Admin with no goal
- **WHEN** an admin opens their club, which has no goal in progress
- **THEN** the club's week ends with "Set a club goal", and the member menu offers New club goal

## ADDED Requirements

### Requirement: The Member menu stays in reach
The Member menu SHALL be in the page's bar on every view, and SHALL stay there once the header has scrolled away. On the web, whose pages have no bar of their own, it SHALL stand beside the club's name.

#### Scenario: Far down the feed
- **WHEN** a member has scrolled well down their club's feed on a phone
- **THEN** the bar shows the club's name and the Member menu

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
