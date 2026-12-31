# segments/segment-leaderboards Specification

## Purpose

Defines segment leaderboards: which boards a segment has, which efforts are ranked on them and in what order, what each viewer sees, how athletes keep themselves or one activity off them, and how implausible efforts are kept off.

## Requirements

### Requirement: Only active segments have leaderboards
`feed.getSegmentLeaderboard` SHALL return a segment's board only while it is `active`, derived or pinned (`segments/segment-pins`), and a `run` or a ranked `track` (`segments/lap-tracks`). Any other segment SHALL return no entries; one not indexed or not served to the viewer SHALL be `NotFound`. An `archived` pin SHALL keep its efforts, so its board returns once it is `active` again; a `duplicate` pin SHALL remove them, so only efforts matched after it is live again rank.

#### Scenario: Proposed segment
- **WHEN** a viewer asks for the leaderboard of a proposed segment that three efforts are on
- **THEN** the AppView returns no entries

#### Scenario: Unknown segment
- **WHEN** a viewer asks for the leaderboard of a segment URI the AppView hasn't indexed
- **THEN** the AppView answers `NotFound`

#### Scenario: Active lift
- **WHEN** a viewer asks for the leaderboard of an active lift that many athletes have ridden
- **THEN** the AppView returns no entries

#### Scenario: Active alpine run
- **WHEN** a viewer asks for the leaderboard of an active `alpine` run
- **THEN** the AppView returns its board like any other segment's, with `ski` and `snowboard` as separate board types

#### Scenario: Pinned active with one rider
- **WHEN** a proposed segment with efforts from one athlete is pinned `active`
- **THEN** its leaderboard lists that athlete's best effort the viewer may see

#### Scenario: Pinned archived and unpinned
- **WHEN** an active segment with 40 athletes on its board is pinned `archived`, and later unpinned
- **THEN** its board returns no entries while pinned, and after the unpin lists again each of the 40 who still has an effort on it

#### Scenario: Pinned duplicate
- **WHEN** an active segment is pinned `duplicate` of another
- **THEN** its board returns no entries, and its efforts no longer rank on any board or count for its Mayors

#### Scenario: Short running track
- **WHEN** a viewer asks for the leaderboard of an active 400 m running track with 300 sessions on it
- **THEN** the AppView returns no entries

#### Scenario: Circuit
- **WHEN** a viewer asks for the leaderboard of an active 3.6 km circuit
- **THEN** the AppView returns no entries

### Requirement: A board ranks each athlete's best effort
A leaderboard SHALL hold one entry per athlete: their fastest ranked effort on the segment that the viewer may see, fastest first. Each entry SHALL give its rank, the athlete, the effort's elapsed time, its activity and the activity's date, and SHALL NOT give a time of day. Athletes with equal times SHALL share a rank, the next rank SHALL skip accordingly, and the earlier effort SHALL be listed first. An athlete with two equally fast efforts SHALL be shown with the earlier one.

#### Scenario: Three athletes
- **WHEN** athlete A has efforts of 300 s and 280 s, B one of 290 s and C one of 310 s on a segment
- **THEN** the board lists A (280 s) 1st, B 2nd and C 3rd, each once

#### Scenario: Tie
- **WHEN** two athletes both have a best of 290 s, after one at 280 s
- **THEN** both are ranked 2nd, the earlier effort listed first, and the next athlete is 4th

### Requirement: Boards are paged and show the viewer's own place
A leaderboard SHALL be paged fastest first, at most 100 entries per page, with a cursor. Ranks SHALL count every athlete on the board, not only those on the page. For a signed-in viewer who is on the board, the response SHALL also give the viewer's own entry with its rank, whichever page is asked for.

#### Scenario: Second page
- **WHEN** a viewer asks for the second page of 30 on a board of 75 athletes
- **THEN** the first entry on it is ranked 31st

#### Scenario: Viewer far down
- **WHEN** a viewer ranked 140th opens the first page
- **THEN** the response holds the first page and the viewer's own entry ranked 140th

### Requirement: Boards are filtered by period
A leaderboard SHALL cover all time by default, or, when asked, the windows a Mayors board offers (`segments/segment-mayors`): today, this or last week, this or last calendar month, the last 90 days, or this or last calendar year. An effort SHALL belong to a window by its activity's local date, compared with the AppView's current date in UTC, and weeks SHALL start on Monday.

#### Scenario: This month
- **WHEN** a viewer asks for this month's board and an athlete's best is from last year, but they rode it slower this month
- **THEN** the athlete is ranked by this month's effort

#### Scenario: Today
- **WHEN** a viewer asks for today's board on 22 October 2026
- **THEN** only efforts dated 22 October 2026 are ranked

#### Scenario: Last week
- **WHEN** a viewer asks for last week's board on Thursday 22 October 2026
- **THEN** only efforts dated Monday 12 October to Sunday 18 October 2026 are ranked

### Requirement: Older and unknown periods
The period values `year` and `month` that older clients send SHALL mean this year and this month. An unknown period SHALL be refused.

#### Scenario: An older client
- **WHEN** a client asks for the period `year`
- **THEN** it gets this year's board

### Requirement: Boards can be limited to people the viewer follows
A leaderboard SHALL cover everyone by default, or, when asked, only the viewer and the athletes they effectively follow. Asking for the following scope without being signed in SHALL be refused.

#### Scenario: Following scope
- **WHEN** a signed-in viewer asks for the following scope
- **THEN** the board holds only the viewer and athletes whose follow by the viewer counts, ranked among themselves

#### Scenario: Signed out
- **WHEN** a viewer who isn't signed in asks for the following scope
- **THEN** the AppView refuses the request

### Requirement: Each activity type has its own board
A leaderboard SHALL rank only efforts of one board type: the activity's sport, except that an e-bike or e-mountain-bike ride's type SHALL be `eBike`. An effort SHALL be ranked only on its own type's board.

#### Scenario: Hike segment
- **WHEN** athletes hike, walk and ruck the same hike segment
- **THEN** the `hike`, `walk` and `rucking` boards each rank only their own efforts

#### Scenario: E-mountain-bike ride
- **WHEN** an athlete's e-mountain-bike ride has the fastest time on a ride segment
- **THEN** it leads the `eBike` board and isn't on the `ride` board

#### Scenario: Unknown board
- **WHEN** a viewer asks for a board token that isn't a sport and isn't `eBike`
- **THEN** the AppView refuses the request

### Requirement: Boards list the segment's types
A leaderboard response SHALL give the board type it served and the types the viewer can see ranked efforts of on the segment over all time, whatever period, scope and brackets were asked for, most efforts first. A type asked for by name SHALL be served and listed even with no such efforts.

#### Scenario: Types listed
- **WHEN** a viewer may see 9 `ride`, 2 `handcycle` and 1 `eBike` efforts on a segment and asks for this month's board
- **THEN** the response lists `ride`, `handcycle` and `eBike`, in that order

#### Scenario: Requested type with no efforts
- **WHEN** a viewer asks for the `canoe` board of a paddle segment that only has kayak efforts
- **THEN** the response serves an empty `canoe` board and lists `kayak` and `canoe`

### Requirement: The busiest type is the default board
A leaderboard request without a board type SHALL be served the listed type with the most efforts, the earliest token on a tie. With no efforts to list, it SHALL return no entries and name no board.

#### Scenario: No type asked for
- **WHEN** a viewer asks for a hike segment's board without a type and may see 5 `walk` and 3 `hike` efforts on it
- **THEN** the `walk` board is served

### Requirement: Boards open on the type you came from
A segment opened from an activity's segment list SHALL carry that activity's board type to its leaderboard, which SHALL open on it. A segment opened any other way SHALL open its leaderboard on the AppView's default type.

#### Scenario: From a canoe trip
- **WHEN** a viewer opens a paddle segment from a canoe activity and then its leaderboard
- **THEN** the `canoe` board is shown, even if kayaks have more efforts there

#### Scenario: From search
- **WHEN** a viewer opens the same segment from search and then its leaderboard
- **THEN** the board of the type with the most efforts is shown

### Requirement: Boards can be filtered by age group, weight class and gender
A leaderboard SHALL cover every bracket by default, or, when asked, only athletes in a given age group, weight class or gender bucket (`segments/leaderboard-brackets`), with any combination of the three. A filtered board SHALL list only athletes whose indexed brackets match every filter, ranked among themselves, together with the period, scope and e-bike choices. An unknown bracket value SHALL be refused.

#### Scenario: Age group board
- **WHEN** a viewer asks for the `35-44` board and athletes A (`35-44`), B (`45-54`) and C (no brackets record) have efforts on it
- **THEN** the board lists only A, ranked 1st

#### Scenario: Combined filters
- **WHEN** a viewer asks for the `female`, `55-64` kg board for this year
- **THEN** it lists only athletes in both brackets, by their efforts this year

#### Scenario: Missing bracket
- **WHEN** an athlete has brackets on but gave no weight
- **THEN** they are on age-group and gender boards and on no weight-class board

#### Scenario: Unknown value
- **WHEN** a viewer asks for age group `40-49`
- **THEN** the AppView refuses the request

#### Scenario: Viewer's own entry
- **WHEN** a signed-in viewer outside the `25-34` group asks for the `25-34` board
- **THEN** the response has no viewer entry

### Requirement: Viewers see only the efforts they may see
A leaderboard SHALL hold only efforts the viewer may see under `segments/segment-efforts`: at the narrowest of the activity's, its Map category's and its Pace/Speed category's visibility, never across a block, never from an account or activity that isn't served, and, for viewers other than its athlete, never from an account or activity labelled `!hide`. A viewer who isn't signed in SHALL see only fully public efforts.

#### Scenario: Only me
- **WHEN** an athlete's only effort on a segment is on an Only me ride
- **THEN** the athlete sees themselves on the board, and no one else does

#### Scenario: Blocked
- **WHEN** an athlete has blocked the viewer
- **THEN** the viewer's board doesn't list the athlete, and the athlete's board doesn't list the viewer

#### Scenario: Hidden by a label
- **WHEN** an athlete's fastest effort is on a ride labelled `!hide`, and a slower one on an unlabelled ride
- **THEN** other viewers see the slower one on the board, and the athlete still sees the fastest

### Requirement: An athlete's entry is their fastest visible effort
An athlete's best entry on a leaderboard SHALL be their fastest effort that the viewer may see, so different viewers MAY see different times for the same athlete.

#### Scenario: Followers-only map
- **WHEN** an athlete's fastest effort is on a Public run whose Map category is Followers, and a slower one on a fully Public run
- **THEN** their followers see the fastest on the board, and others see the slower one

### Requirement: Athletes can keep off every leaderboard
An athlete SHALL be able to choose, in their `actor.segmentPrefs`, not to appear on leaderboards. Athletes appear by default. While the athlete has chosen this, no board SHALL list them, to anyone, themselves included, and they SHALL keep their efforts and PRs on their own activities. The AppView SHALL NOT serve the choice to anyone else, and segment statuses SHALL still count the athlete's efforts.

#### Scenario: Hidden athlete
- **WHEN** an athlete with the fastest Public effort on a segment hides from leaderboards
- **THEN** no viewer's board lists them, and their activity still shows the effort marked as their PR

#### Scenario: Back on
- **WHEN** the athlete turns the choice off again
- **THEN** once the AppView indexes the setting, boards list them again

### Requirement: Athletes can keep one activity off leaderboards
An athlete SHALL be able to mark one of their activities as excluded from leaderboards. The mark SHALL be on its segment track, so it SHALL be private and SHALL exist only while the athlete's matching is on. No board SHALL rank an effort from an excluded activity, and the activity SHALL keep its efforts.

#### Scenario: Group ride
- **WHEN** an athlete excludes a drafted group ride from leaderboards
- **THEN** its efforts are on no board, and the ride still lists them

#### Scenario: Next best
- **WHEN** the excluded ride held the athlete's best time on a segment
- **THEN** boards rank the athlete by their next fastest effort that isn't excluded

### Requirement: Implausibly fast efforts are not ranked
An effort SHALL NOT be ranked when its average speed over the segment's computed length is above its sport group's cap: 100 km/h for `ride`, 40 km/h for `run`, 30 km/h for `hike`, 120 km/h for `ski`, 120 km/h for `alpine` and 25 km/h for `paddle`. It SHALL stay on its activity. The caps SHALL apply as they stand when a board is read, without rematching.

#### Scenario: Run in a car
- **WHEN** a run's effort covers a 2 km segment in 60 s
- **THEN** it is on no board, and the run still lists it

#### Scenario: Fast descent
- **WHEN** a ride covers a 3 km descent at an average of 85 km/h
- **THEN** the effort is ranked

#### Scenario: Ski run on a snowmobile
- **WHEN** an `alpine` effort covers a 1 km run in 25 s, an average of 144 km/h
- **THEN** it is on no board, and the ski day still lists it

### Requirement: The leaderboard screen
The segment screen of an `active` segment SHALL open its leaderboard, which SHALL list the entries with rank, athlete, time and date, let the viewer choose the period and scope, and show the board's type, a menu when several types are listed; a new type SHALL show from the first page. It SHALL load more pages as the viewer scrolls and show the viewer's own entry when it isn't among those listed. Tapping an entry SHALL open its activity. A failed load SHALL show an error with a retry.

#### Scenario: Open from segment
- **WHEN** a viewer opens an active segment and chooses the leaderboard
- **THEN** the all-time, everyone board is shown

#### Scenario: Proposed segment
- **WHEN** a viewer opens a proposed segment
- **THEN** the screen offers no leaderboard

#### Scenario: Own place pinned
- **WHEN** a viewer ranked 140th opens the leaderboard
- **THEN** their own entry is shown apart from the first page

#### Scenario: Switching to the e-bike board
- **WHEN** a viewer on a ride segment's `ride` board chooses `eBike` from the type menu
- **THEN** the `ride` entries and the viewer's `ride` entry leave the screen, and the `eBike` board and the viewer's `eBike` entry, if any, show once it answers

#### Scenario: One type
- **WHEN** every effort a viewer may see on a segment is a run
- **THEN** the screen shows the type as a label, not a menu

### Requirement: The leaderboard screen offers the bracket filters
The leaderboard screen SHALL let the viewer choose an age group, a weight class and a gender, each "All" by default, showing weight classes in the viewer's units. A choice SHALL show its board from the first page, as a new period does.

#### Scenario: Choosing an age group
- **WHEN** a viewer on the all-time board chooses the `45-54` age group
- **THEN** the unfiltered entries leave the screen, and the `45-54` board shows from its first page once it answers

#### Scenario: Weight in pounds
- **WHEN** a viewer whose units are imperial opens the weight-class choice
- **THEN** the classes are labelled in pounds

### Requirement: The leaderboard choice is in Settings
While the athlete's segment matching is on, Settings SHALL offer showing them on leaderboards, on by default. Saving it SHALL be a direct write that reports a failure and keeps the earlier choice, like the matching setting, and SHALL keep the matching setting as it is.

#### Scenario: Hide
- **WHEN** an athlete with matching on turns off showing them on leaderboards
- **THEN** their `actor.segmentPrefs` says they're hidden and matching is still on

#### Scenario: Matching off
- **WHEN** an athlete's matching is off
- **THEN** Settings doesn't offer the leaderboard choice

### Requirement: The exclusion is in the activity editor
The activity editor SHALL offer excluding the activity from leaderboards on the athlete's own activity that has a segment track, showing the activity's current choice. It SHALL NOT offer it while that choice can't be read. Saving SHALL change only the mark on the segment track and SHALL queue the write like other edits.

#### Scenario: Exclude a ride
- **WHEN** an athlete edits their ride and excludes it from leaderboards
- **THEN** its segment track is rewritten with the mark, with the same points

#### Scenario: No segment track
- **WHEN** an athlete edits an activity without a segment track, such as one recorded while matching was off
- **THEN** the editor doesn't offer the exclusion

### Requirement: The leaderboard screen is native on iOS
On iOS a segment's leaderboard SHALL be drawn with the system's own list, segmented control, menus and navigation bar, titled with the segment's name, and SHALL list what the shared screen lists, in the same words: the winner's band, then each other entry's rank, the athlete's picture and name, the day of the effort and its time over its gap to first, opening the activity, the viewer's own place pinned as the shared screen pins it, and the empty message. It SHALL load page by page following `ui/content-loading`.

#### Scenario: Three entries
- **WHEN** a viewer opens a leaderboard where Bob rode it in 3:50, Alice in 4:05 and Carol in 4:22
- **THEN** the band shows Bob and 3:50, and under it are 2 Alice 4:05 and 3 Carol 4:22 with gold medallions, each with the day of the effort

#### Scenario: Opening an entry
- **WHEN** the viewer taps the band
- **THEN** the activity his effort came from opens, as from the shared screen

#### Scenario: Own place pinned on iOS
- **WHEN** a viewer ranked 140th opens the leaderboard
- **THEN** their own entry shows under "Your place" in a bar at the bottom of the screen, with their gap to first

#### Scenario: An empty board
- **WHEN** no one the viewer may see has an effort for the chosen filters
- **THEN** it reads "No one is on this leaderboard yet"

### Requirement: The leaderboard's choices on iOS
On iOS the leaderboard SHALL offer its choices as the shared screen's row of chips (menus, each a capsule naming its choice and filled while it narrows the board), in a bar fixed under the navigation bar, with no segmented control. Weight classes SHALL read in the viewer's units.

#### Scenario: Choosing a period
- **WHEN** a viewer on the all-time board opens the date chip and chooses Today
- **THEN** the all-time entries leave the screen, and today's board shows from its first page once it answers

#### Scenario: Choosing Following on iOS
- **WHEN** a viewer opens the scope menu and chooses Following
- **THEN** the menu reads Following and is filled, and the following board shows from its first page once it answers

#### Scenario: Two types
- **WHEN** a ride segment lists the `ride` and `eBike` boards
- **THEN** the type reads "Ride" and opens a menu of Ride and E-bike

#### Scenario: Weight in pounds on iOS
- **WHEN** a viewer whose units are imperial opens the weight menu
- **THEN** it offers "All weights" and the classes in pounds, such as "Under 121 lb"

### Requirement: The segment screen shows its leaderboard's leader
The screen of an `active` segment that isn't a lift SHALL show a Leaderboard card in the boards row (`segments/segment-page`): the all-time, everyone board's fastest time and athlete, of the board type the screen carries or the AppView's default, and the viewer's own time and place when they're on that board. The card SHALL open the leaderboard on that type. While the board hasn't loaded, or when it fails to, the card SHALL still show and open the leaderboard.

#### Scenario: Leader and viewer
- **WHEN** a viewer ranked 18th with 5:03 opens an active segment whose fastest effort is Kate's 4:12
- **THEN** the Leaderboard card shows 4:12 and Kate, and "You: 5:03 · #18"

#### Scenario: Viewer not on the board
- **WHEN** a viewer with no effort on the board opens the segment
- **THEN** the card shows the leader and no line for the viewer

#### Scenario: Empty board
- **WHEN** no one the viewer may see is on the board
- **THEN** the card says no one is on the leaderboard yet and still opens it

#### Scenario: Board fails to load
- **WHEN** the leaderboard read fails
- **THEN** the card shows "Leaderboard" alone and still opens the leaderboard

#### Scenario: Opened from an e-bike ride
- **WHEN** a viewer opens a ride segment from an e-bike activity
- **THEN** the card shows the `eBike` board's leader, and the leaderboard opens on `eBike`

### Requirement: The Trail page's segments carry their leaders
`feed.getPath` SHALL return, for each listed segment with a leaderboard, its default board's type (all time, everyone), the leader's athlete and elapsed time, and a signed-in viewer's own elapsed time and rank when they're on that board. Each SHALL match what `feed.getSegmentLeaderboard` returns for that board, under the same rules. A segment with no leaderboard or no entries SHALL have no leader.

#### Scenario: Leader and viewer
- **WHEN** a viewer ranked 18th with 5:03 asks for a path holding an active segment Kate leads with 4:12
- **THEN** that segment's entry gives the board type, Kate and 4:12, and the viewer's 5:03 at rank 18

#### Scenario: Same as the board
- **WHEN** the leader of a segment's board hides from leaderboards
- **THEN** `getPath` gives the next athlete as leader, as `getSegmentLeaderboard` lists them first

#### Scenario: Proposed segment and lift
- **WHEN** a path lists a proposed segment and an active lift
- **THEN** neither has a leader in `getPath`

#### Scenario: Signed out
- **WHEN** a signed-out viewer asks for a path
- **THEN** each leader is given with no viewer's own entry

### Requirement: A ranked board's rows line up
Each row under the winner's band of a segment's leaderboard, a segment's Mayors board and a dive site's Regulars board SHALL show, in order, the rank in a column of one width, the athlete's picture, their name with the row's date under it, and the row's value (a time or a count) at the trailing edge, heavier than the name and in figures of equal width. At the largest text sizes the name SHALL wrap while the value stays whole.

#### Scenario: Times line up
- **WHEN** a leaderboard lists 4:05, 4:22 and 12:22 under the band
- **THEN** the three times end at the same trailing edge, each digit taking the same width

#### Scenario: Long name at a large text size
- **WHEN** an athlete with a long name is listed at the largest text size
- **THEN** their name wraps onto a second line and their time stays whole at the trailing edge

### Requirement: A ranked board's rows keep each platform's marks
Which ranks a ranked board accents SHALL stay as each board defines them. On iOS a row, and the winner's band, SHALL end with a disclosure chevron; Android, desktop and web SHALL show none.

#### Scenario: Chevron on iOS only
- **WHEN** the same leaderboard is opened on iOS and on Android
- **THEN** the band and each row end with a chevron on iOS, and neither does on Android

### Requirement: A ranked board marks the viewer's own row
Wherever the viewer's own entry shows on a ranked board, among the loaded rows or in the pinned bar, it SHALL be marked as theirs. In the winner's band the mark SHALL be a "You" tag beside the name, and the band SHALL keep its colour.

#### Scenario: Own row among those loaded
- **WHEN** the viewer is ranked 2nd and the first page is shown
- **THEN** their row is marked as theirs and no "Your place" bar shows

#### Scenario: The viewer leads
- **WHEN** the viewer is ranked 1st
- **THEN** the band shows their name with a "You" tag on the same dusk ground, and no "Your place" bar shows

### Requirement: The leaderboard pins the viewer's place
While the viewer is on a leaderboard but not among the entries loaded, their entry SHALL show under "Your place" in a bar fixed to the bottom of the screen, which stays while the list scrolls, and the list SHALL leave room so the bar never covers its last row. A viewer not on the board SHALL see no bar.

#### Scenario: Far down
- **WHEN** a viewer ranked 18th opens the leaderboard
- **THEN** a bar at the bottom shows their row, and it stays while the list scrolls

#### Scenario: Reaching their own row
- **WHEN** the viewer scrolls until the page holding their entry loads
- **THEN** the bar leaves and their row in the list is marked as theirs

### Requirement: The pinned place says how far behind first
When the board's first entry has loaded and the viewer isn't ranked first, the pinned bar SHALL add how far the viewer's time is behind that entry's: "<seconds> s behind 1st" under a minute, else the gap in a time's clock form, such as "1:05 behind 1st". The gap SHALL be to the first entry of the board as filtered.

#### Scenario: Under a minute
- **WHEN** the viewer's time is 5:03 and the leader's 4:12
- **THEN** the bar reads "51 s behind 1st"

#### Scenario: More than a minute behind
- **WHEN** the viewer's time is 5:17 and the leader's 4:12
- **THEN** the bar reads "1:05 behind 1st"

#### Scenario: Filtered board
- **WHEN** the viewer chooses the 35–44 age group, whose fastest is 4:30, and their time is 5:03
- **THEN** the bar reads "33 s behind 1st"

### Requirement: A segment board's choices are one row of chips
The leaderboard and the Mayors screen SHALL show every choice as its own menu chip in one row fixed under the screen's bar, which scrolls sideways when it doesn't fit and never wraps, in this order: the date range, the scope (Everyone, Following), the board's type only when two or more types are listed, then the age group, the weight class and the gender, then, on a raced segment's leaderboard only, race efforts, which instead leads the row while it hides race efforts, the row scrolled back to its start so it shows on a phone. The first row of the board SHALL start directly under the chip row.

#### Scenario: Narrow screen
- **WHEN** the chips don't fit across the screen
- **THEN** the row scrolls sideways and the board's first row stays where it was

#### Scenario: One type
- **WHEN** the segment lists only the `ride` board
- **THEN** no type chip or label shows

#### Scenario: Raced segment
- **WHEN** a viewer opens the leaderboard of a segment on a granted race's course
- **THEN** the last chip reads "Race efforts shown"

#### Scenario: Race efforts hidden on a phone
- **WHEN** a viewer on a phone scrolls the chip row to its end and hides race efforts
- **THEN** the row starts with the "Race efforts hidden" chip, in view

### Requirement: Each board chip names one choice
On the leaderboard and the Mayors screen, each chip SHALL name its choice ("This year", "Everyone", "35–44", "All weights") and be marked while it narrows the board. Neither screen SHALL show a segmented control or a chip that holds several choices.

#### Scenario: Choosing Following
- **WHEN** a viewer on the everyone board opens the scope chip and chooses Following
- **THEN** the chip reads Following and is marked, and the following board shows from its first page once it answers

#### Scenario: Choosing an age group
- **WHEN** a viewer opens the age chip and chooses 35–44
- **THEN** the chip reads 35–44 and is marked, and the 35–44 board shows from its first page once it answers

### Requirement: Snowmobile efforts are never ranked
An effort on a `snowmobile` segment SHALL be recorded and listed as any effort is, but SHALL NOT be marked as the athlete's fastest, SHALL NOT carry a rank, and SHALL NOT carry a reason for not being ranked, in `feed.getActivitySegments` or anywhere else. `feed.getSegmentLeaderboard` and the Mayors board SHALL return no entries for a `snowmobile` segment, whatever its status.

#### Scenario: Fastest ride on a corridor
- **WHEN** an athlete's snowmobile ride has their fastest time ever on an active `snowmobile` segment
- **THEN** `feed.getActivitySegments` lists the effort with no fastest mark and no rank

#### Scenario: Asking for a snowmobile board
- **WHEN** a viewer asks for the leaderboard or the Mayors board of an active `snowmobile` segment with 214 efforts
- **THEN** the AppView returns no entries

#### Scenario: Snowmobile segment on a Trail page
- **WHEN** a Trail page lists a segment group holding a `ride` and a `snowmobile` segment
- **THEN** the ride segment carries its leader and the snowmobile segment carries none

### Requirement: A ranked track's board ranks best laps
On a ranked track a leaderboard SHALL rank each athlete by their fastest best lap, in milliseconds, among their ranked efforts the viewer may see, with ties judged to the tenth of a second. Each entry SHALL also give that effort's lap count. An effort SHALL NOT be ranked when its best lap's average speed over the lap length is above the sport group's cap. Every other rule of a board (types, periods, scope, brackets, the viewer's own entry, consent and exclusions) SHALL apply unchanged.

#### Scenario: Best laps ranked
- **WHEN** on a 2.1 km cycle circuit A's best laps are 3:02.4 and 2:58.1, B's 2:59.0 and C's 3:05.7
- **THEN** the board lists A (2:58.1) 1st, B 2nd and C 3rd, each once with the lap count of that session

#### Scenario: Tie to the tenth
- **WHEN** two riders' best laps are 2:59.04 and 2:59.08
- **THEN** both are ranked equal, the earlier effort listed first

#### Scenario: Implausible lap
- **WHEN** a rider's best lap on a 2.1 km circuit is 45 s, an average of 168 km/h
- **THEN** it is on no board, and the activity still lists it

### Requirement: The best-lap board on screen
A ranked track's leaderboard screen SHALL be titled "Best laps", show each entry's best lap to the tenth ("52.8", "2:58.1") with the session's laps after the day ("May 31 · 18 laps") and the gap to first under each lap but the leader's, both in the muted ink, and give the pinned place's gap behind first to the tenth ("3.4 s behind 1st", "1:05.2 behind 1st"). The native leaderboard SHALL show the same.

#### Scenario: Kart-length laps
- **WHEN** a viewer opens a ranked cycle circuit's board led by a 2:58.1 lap from an 18-lap session
- **THEN** the band reads "2:58.1" with "18 laps" after its day, under the title "Best laps"

#### Scenario: Gap in tenths
- **WHEN** the viewer's best lap is 3:01.5 and the leader's 2:58.1
- **THEN** the pinned bar reads "3.4 s behind 1st"

### Requirement: Race efforts count on every board
An effort SHALL be a race effort when its segment is on the course of a race whose course grant an operator approved and hasn't revoked, the race isn't cancelled, and the effort started inside the race window. Race efforts SHALL count on every board as any effort does: leaderboards, activity ranks, trail leaders, Mayors, Regulars and the race board.

#### Scenario: Race day counts
- **WHEN** Maya sets the fastest Clark's time during Corner Canyon Classic
- **THEN** Clark's leaderboard ranks her first with that time, and the race board lists her race time

#### Scenario: Grant revoked
- **WHEN** an operator revokes the race's grant
- **THEN** its efforts are no longer race efforts and show unmarked

#### Scenario: No grant
- **WHEN** a race with no approved course grant runs on Clark's
- **THEN** none of its efforts is a race effort

### Requirement: A viewer can hide race efforts on a raced segment's leaderboard
A segment's leaderboard SHALL offer a race efforts chip, "Race efforts shown" by default or "Race efforts hidden", marked while hidden, only when the segment has been on a granted race's course. Hidden, the board SHALL rank each athlete by their fastest effort that isn't a race effort, with ranks, the viewer's own place and the board's types counted without race efforts. The choice SHALL be kept with the board's other choices while the screen is open, and start shown each time it opens.

#### Scenario: Hiding
- **WHEN** a viewer hides race efforts on Clark's, where Maya's race effort leads and her best other effort would place 4th
- **THEN** the board shows Maya 4th and the athletes ahead of her move up

#### Scenario: Ordinary segment
- **WHEN** a viewer opens the leaderboard of a segment no granted race has used
- **THEN** no race efforts chip shows

#### Scenario: Opened again
- **WHEN** a viewer who hid race efforts leaves the leaderboard and opens it again
- **THEN** race efforts are shown

### Requirement: Race efforts are marked on the leaderboard
A leaderboard row whose effort is a race effort SHALL carry a Race mark after its date, naming no race. The mark and the hidden board SHALL treat an effort as a race effort only for viewers who may see its activity's start time; for others it SHALL be an ordinary effort, unmarked and kept when race efforts are hidden.

#### Scenario: Marked
- **WHEN** a viewer sees Maya's race effort on Clark's leaderboard
- **THEN** its row shows the Race mark, and not the race's name

#### Scenario: Start time hidden
- **WHEN** an athlete's race effort is on a Public ride whose Start time is Only me
- **THEN** other viewers see it unmarked, and it stays on their board when they hide race efforts

### Requirement: The race efforts chip is native on iOS
The iOS leaderboard SHALL offer the race efforts chip in its board menu row and the Race mark on rows, from the same states and texts as Compose.

#### Scenario: Same chip
- **WHEN** a viewer hides race efforts on iOS
- **THEN** the chip reads "Race efforts hidden" and is marked, as on Compose

### Requirement: A board opens on its leader
A segment's leaderboard, a segment's Mayors board, a site's Regulars board and a race's board SHALL open with a band holding the first entry the board lists, in place of that entry's row: the athlete's picture, their name, the entry's day line, and its time or count as the largest figure on the screen.

#### Scenario: The fastest rider
- **WHEN** a viewer opens a leaderboard Bob leads with 3:50, set on May 31
- **THEN** the band shows Bob's picture, "Bob", "May 31" and 3:50 in gold, and the first row under it is ranked 2

#### Scenario: One entry
- **WHEN** a board lists one athlete
- **THEN** the band shows them and no row follows

#### Scenario: Tied first
- **WHEN** Bob and Carol share 1st at 3:50 and Bob's effort was earlier
- **THEN** the band shows Bob, and Carol's row under it is ranked 1 with a medallion and no gap

#### Scenario: An empty board
- **WHEN** a board lists no one
- **THEN** no band shows, and the empty message does

#### Scenario: Another filter
- **WHEN** a viewer narrows the board to 35–44
- **THEN** the band leaves with the old rows and returns with the 35–44 board's first entry

### Requirement: The winner's band at every size
The band SHALL be drawn on the app's dusk with white words and the figure in gold, the same in light and dark. It SHALL run from edge to edge on a phone, scroll with the rows, and open what the entry's row opens. In a window at least 600dp wide it SHALL keep to the list's width with the figure at the trailing edge, on the picture's line.

The figure SHALL never wrap or be cut off: it SHALL shrink to fit. At large text sizes the name SHALL wrap. A screen reader SHALL read the band as one element with the rank, name, figure and day.

#### Scenario: Phone and wide window
- **WHEN** the same board opens on a phone and in a 1200dp window
- **THEN** the phone's band spans the screen with the time under the name, and the wide one is as wide as the rows with the time at its trailing edge

#### Scenario: Long name at the largest text size
- **WHEN** Erin Castellanos-Whitfield leads and the text is at its largest size
- **THEN** her name wraps and 1:42:18 stays on one line inside the band

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the band of a board Bob leads
- **THEN** it reads the rank, "Bob", the time and the day as one element that opens his activity

### Requirement: Podium ranks are gold medallions
A rank a board accents SHALL show in its row as a medallion: the number in dark ink on a filled gold circle, the same in light and dark. Every other rank SHALL be a plain number, on the same centre line.

#### Scenario: Second, third and fourth
- **WHEN** a leaderboard lists four athletes
- **THEN** ranks 2 and 3 are gold medallions and 4 is a plain number

### Requirement: Rows say how far behind first they are
On a board ranked by time, each row whose time is behind the first entry's SHALL show the gap under its time, in the muted ink, as "+0:15", or to the tenth on a best-lap board ("+3.4"). The gap SHALL be to the first entry of the board as filtered. A screen reader SHALL hear it in words ("15 s behind 1st"). The pinned place's own line SHALL stay as it is, and SHALL NOT repeat the gap under the time.

#### Scenario: Behind first
- **WHEN** the leader's time is 3:50 and Alice's 4:05
- **THEN** Alice's row reads 4:05 over "+0:15"

#### Scenario: An hour behind
- **WHEN** a time is 1 h 2 min 5 s behind the leader's
- **THEN** its row reads "+1:02:05"

#### Scenario: Level with first
- **WHEN** an athlete's time equals the leader's
- **THEN** their row shows no gap
