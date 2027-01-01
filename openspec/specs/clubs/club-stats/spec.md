# clubs/club-stats Specification

## Purpose

Defines a club's stats: which members' activities count toward its totals and leaderboards, the sports, periods and figures, how a member leaves them, who may read them, and the club page's Stats view.

## Requirements

### Requirement: What counts in a club's stats
A club's stats SHALL count an activity only when all of the following hold:
- it belongs to a confirmed member of the club who is listed in its stats
- its visibility is Public, Followers or Mutuals
- it is not a second recording of another activity that is still indexed at the same visibility (as feeds show it)
- neither it nor its account is taken down
- neither it nor its account is hidden by label, except for its own athlete
- its average speed is within its sport's cap, where the sport has one

#### Scenario: Followers activity counts for everyone
- **WHEN** a listed member records a Followers ride, and a club member who doesn't follow them opens the club's stats
- **THEN** the ride is in the totals that member sees

#### Scenario: Implausible speed
- **WHEN** a member's ride averages faster than the ride cap
- **THEN** it counts in no total and on no board

#### Scenario: Hidden activity
- **WHEN** bob's ride carries `!hide`
- **THEN** it counts in no total and on no board other members see, and still counts in those bob sees

#### Scenario: Combined recordings count once
- **WHEN** a member combines two devices' recordings of one ride
- **THEN** the ride counts once

### Requirement: Only me never counts in club stats
An Only me activity SHALL never count in a club's stats. Whether the activity is kept off club feeds SHALL NOT change whether it counts.

#### Scenario: Only me never counts
- **WHEN** a listed member records an Only me run
- **THEN** it is in no club total and on no board

#### Scenario: Visibility narrowed to Only me
- **WHEN** a member narrows a counted Public activity to Only me
- **THEN** it leaves every club total and board on the next read

#### Scenario: Kept off club feeds
- **WHEN** a listed member saves an activity with Show in club feeds off
- **THEN** it still counts in their clubs' stats

### Requirement: Stats never reveal an activity
Club stats SHALL serve only totals per member and per club: distance, moving time, elevation gain and an activity count, with the number of members contributing. Totals SHALL count only the members the club's leaderboard shows the viewer, so blocked and hidden members are left out of both. They SHALL never serve an activity, its URI, its start time, its place or its own figures.

#### Scenario: One activity in the period
- **WHEN** a member has a single counted activity this week
- **THEN** their board entry shows its totals for the week and nothing that identifies or opens the activity

### Requirement: Club sports and periods
Stats SHALL be kept per club sport:
- ride, including indoor and virtual rides
- e-bike
- run
- swim
- hike
- paddle
- nordic
- alpine
- other

Every activity type SHALL belong to exactly one.

Stats SHALL be offered for these periods: This week, Last week, This month, This year and All time. Each activity SHALL count on its local start date, against the viewer's current date when the client sends one within a day of the AppView's current date in UTC (the club page's This week card does), else the AppView's current date in UTC, with weeks starting on Monday. The sport "other" SHALL offer moving time and activity count only.

#### Scenario: Indoor ride
- **WHEN** a listed member records a virtual ride
- **THEN** it counts in the club's ride totals

#### Scenario: E-bike apart
- **WHEN** a listed member records an e-mountain-bike ride
- **THEN** it counts in e-bike totals and not in ride totals

#### Scenario: Local date
- **WHEN** a member in UTC−8 starts a run at 11 PM on a Sunday
- **THEN** it counts in the week that Sunday ends

### Requirement: A club's leaderboard
A club's leaderboard for a sport and period SHALL rank its listed members by distance, moving time, elevation gain or activity count, highest first, with ties ordered stably. Each entry SHALL have:
- its rank
- the member's profile
- their four totals

The board SHALL page with a cursor. A member who is on the board SHALL also get their own entry with every page. The board SHALL leave out members blocked either way with the viewer, or hidden by label, and SHALL rank without them.

#### Scenario: Own place below the page
- **WHEN** a member ranked 73rd opens the board, which shows 50 rows
- **THEN** their own entry, ranked 73rd, is pinned under the rows

#### Scenario: Blocked member
- **WHEN** a viewer has blocked a member who leads the board
- **THEN** the viewer's board starts with the next member, ranked 1st

#### Scenario: Paging
- **WHEN** a viewer asks for the next page with the cursor the first page returned
- **THEN** it continues at rank 51 with no member repeated

### Requirement: Leaving club stats
An athlete SHALL be able to be left out of club stats for every club and for one club. Both choices SHALL:
- be kept privately in their own space
- follow them across devices
- be read only by them and the AppView
- default to listed

#### Scenario: One club off
- **WHEN** a member turns off "List me in this club's stats" for one club
- **THEN** that club's totals and board leave them out, and their other clubs' stats are unchanged

#### Scenario: Every club off
- **WHEN** an athlete turns off "List me in club stats"
- **THEN** no club's totals or board include them

### Requirement: An unlisted member is left out at once
An athlete who isn't listed in a club SHALL be on none of its boards, and none of their activities, past or future, SHALL count in its totals, from the next read. They SHALL still see the club's stats without themselves, with their own place saying they're not listed.

#### Scenario: Past activities leave
- **WHEN** a member with a month of counted rides turns off their stats for a club
- **THEN** that club's This month totals drop by those rides on the next read

#### Scenario: Not listed sees the club
- **WHEN** an unlisted member opens their club's stats
- **THEN** they see its totals and board, and in their own place "You're not listed in this club's stats" with List me

### Requirement: Who may read club stats
A club's stats SHALL be served only to its confirmed members, whether or not the club shows its members to non-members. They SHALL be refused to anyone else, and for a club taken down, Limited or Unavailable.

#### Scenario: Members only
- **WHEN** a non-member asks for the stats of a club that doesn't show its members
- **THEN** the AppView refuses them

#### Scenario: Open club
- **WHEN** a signed-in non-member asks for the stats of a club that shows its members
- **THEN** the AppView refuses them, though it serves them the club's feed

### Requirement: The club page's Stats view
The club page SHALL offer a Stats view to every viewer who may read its stats. The view SHALL offer three choices, each naming its current choice:
- the sport: the club's sports with activity in the period, busiest first
- the period
- what to rank by

It SHALL open on the first of the club's own sports with activity (else the busiest), This week, ranked by distance.

#### Scenario: Other sport
- **WHEN** a member chooses the sport "other"
- **THEN** the totals show moving time and activities, and the rank-by choice offers Time and Activities only

### Requirement: The Stats view's totals
The Stats view SHALL show the period's span, then distance, moving time and elevation gain as figures, value over label, and how many activities and members they come from, with a footer saying which activities count. When the choices change, it SHALL keep showing the earlier totals and board until the new ones arrive.

#### Scenario: Switching period
- **WHEN** a member switches the period from This week to This year
- **THEN** the week's figures stay on screen until the year's arrive

### Requirement: The Stats view's board
The Stats view's leaderboard SHALL show the top three ranks as gold medallions, with no winner's band, and mark the viewer's own row. When the viewer's own place isn't among the rows shown, it SHALL be pinned under them. Each row SHALL open the member's profile.

#### Scenario: Opening a member
- **WHEN** a member taps a row on the board
- **THEN** that member's profile opens

#### Scenario: Podium
- **WHEN** a member opens a board with five members on it
- **THEN** the first three ranks are gold medallions and the other two are plain numbers, all five as rows

### Requirement: The Stats view with nothing to count
With no counted activity in the period, the Stats view's totals SHALL read zero and its board SHALL say "No activities this week yet", or the period's wording. With no counted activity ever, the view SHALL say "Stats appear once members record activities" and offer no choices.

#### Scenario: Monday morning
- **WHEN** a member opens Stats on a Monday before anyone has recorded
- **THEN** This week's totals read zero, the board says no activities this week yet, and Last week is one choice away

#### Scenario: New club
- **WHEN** a member opens Stats in a club whose members have never recorded
- **THEN** the view says stats appear once members record activities
