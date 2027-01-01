# segments/segment-favorites Specification

## Purpose

Lets an athlete keep a private list of starred segments: where each star is stored, who can read it, and how the app stars, unstars and lists them.

## Requirements

### Requirement: A star is stored only in the self space
Starring a segment SHALL write one `feed.segmentStar` record, holding a strong ref to the segment, in the athlete's `self` space. It SHALL NOT be in the repo or any other space.

#### Scenario: Star a segment
- **WHEN** an athlete stars a segment
- **THEN** a `feed.segmentStar` for it is in their `self` space, and their repo and other spaces hold no record of it

### Requirement: One star per segment
A segment's star SHALL have a record key derived from the segment's URI alone, so starring the same segment again, on any device, writes the same record. Unstarring SHALL delete that record.

#### Scenario: Starred on two devices
- **WHEN** an athlete stars the same segment on their phone and on their desktop
- **THEN** their `self` space holds one `feed.segmentStar` for it

#### Scenario: Unstar
- **WHEN** an athlete unstars a segment they starred on another device
- **THEN** its `feed.segmentStar` is gone from their `self` space

### Requirement: Star and unstar from the segment screen
The segment screen SHALL show whether the athlete has starred the segment and let them star or unstar it. A change SHALL show at once and be queued, so it is written when the app is next online, even after a restart.

#### Scenario: Star offline
- **WHEN** an athlete stars a segment while offline, then reconnects
- **THEN** the segment shows as starred at once, and its `feed.segmentStar` is written once the app is online

#### Scenario: Unstar then star again before sending
- **WHEN** an athlete unstars and stars a segment again while offline
- **THEN** once online their `self` space holds one star for it

### Requirement: The starred list
The athlete's own profile SHALL open a list of their starred segments, read from their `self` space, newest star first. Each entry SHALL show the segment as `feed.getSegment` returns it for that athlete and open the segment screen. Other athletes' profiles SHALL NOT offer it.

#### Scenario: Open the list
- **WHEN** an athlete who starred three segments opens "Starred segments" from their profile
- **THEN** the three segments are listed, the most recently starred first, each with its line, name, sport group and length

#### Scenario: Another athlete's profile
- **WHEN** an athlete views someone else's profile
- **THEN** no starred segments list is offered

#### Scenario: Star elsewhere shows in the list
- **WHEN** an athlete stars a segment and then opens the list on the same device before the star is sent
- **THEN** the segment is in the list

### Requirement: A starred segment that is gone
A star whose segment `feed.getSegment` reports `NotFound`, whether deleted, never indexed, or taken down, SHALL be listed as unavailable and SHALL still be removable. The other starred segments SHALL list as usual. A lookup that fails for any other reason SHALL NOT list its segment as unavailable: the page it is on fails to load, with a retry.

#### Scenario: Segment deleted by its creator
- **WHEN** a segment an athlete starred is deleted
- **THEN** their list shows it as unavailable with an option to unstar, and their other stars are unaffected

#### Scenario: Lookup fails offline
- **WHEN** an athlete opens their starred segments, their stars are read, and the device goes offline before the segments are looked up
- **THEN** no segment is shown as unavailable, and the list says it couldn't load their starred segments because the server couldn't be reached, and offers to try again

### Requirement: Unreadable stars are not shown as none
When the athlete's `self` space can't be read, the starred list SHALL report that it couldn't load and why, and offer a retry instead of showing an empty list. Trying again SHALL show that it is loading, then the list once the space can be read. The segment screen SHALL then offer no star state rather than show the segment as unstarred.

#### Scenario: Offline list
- **WHEN** an athlete opens "Starred segments" while the device is offline, so their PDS can't be reached
- **THEN** the list reports it couldn't load their starred segments because the server couldn't be reached, and offers a retry

#### Scenario: Retry once online
- **WHEN** the athlete then tries again once their PDS can be reached
- **THEN** the list shows that it is loading, then their starred segments, and no error

#### Scenario: Offline segment screen
- **WHEN** an athlete opens a segment they starred while their PDS can't be reached
- **THEN** the screen doesn't show it as unstarred

### Requirement: Stars need the space grant
A session whose `space:` grant doesn't cover `feed.segmentStar` SHALL NOT offer starring, and its starred list SHALL tell the athlete to sign in again to use stars. Other segment features SHALL keep working on that session.

#### Scenario: Session from before stars
- **WHEN** an athlete signed in before `feed.segmentStar` was declared opens a segment
- **THEN** no star control is shown, and the segment and their efforts on it show as usual

### Requirement: The AppView never stores or serves stars
The AppView SHALL NOT store anything from a `feed.segmentStar` record, and no AppView view or count SHALL reveal whether anyone starred a segment. Only the athlete SHALL read their stars.

#### Scenario: Segment view
- **WHEN** any viewer, the starring athlete included, gets a segment from `feed.getSegment`
- **THEN** the view holds no star state and no star count

### Requirement: The starred list is native on iOS
On iOS the starred segments list SHALL be drawn with the system's own list and navigation bar, and SHALL show what the shared list shows, in the same words: each star with its segment's line, current name, type, length and the athlete's best time, opening the segment, and a star that unstars it. It SHALL load page by page following `ui/content-loading`, asking for the next page only once the last star loaded is on screen.

#### Scenario: Two starred segments
- **WHEN** an athlete with a metric profile has starred a 1.6 km ride segment and a ski lift
- **THEN** the page is titled "Starred segments" and lists each by name beside its line, one reading "Ride" and "1.60 km" and the other "Ski lift" and its length

#### Scenario: Opening a starred segment
- **WHEN** the athlete taps a starred segment outside its star
- **THEN** that segment's page opens, as from the shared list

#### Scenario: No stars
- **WHEN** the athlete has starred nothing
- **THEN** the page reads "Star a segment to keep it here"

### Requirement: Unstarring and unavailable stars on iOS
On iOS a star's button SHALL unstar it, and SHALL be unavailable while that unstar is written. A star whose segment is gone SHALL read "This segment is no longer available", open nothing, and still offer its star. A failed unstar SHALL show above the stars, which stay. A session that must sign in again to read stars SHALL say so instead of the empty message.

#### Scenario: An unstar in flight
- **WHEN** the athlete has tapped the star of one segment and the unstar is being written
- **THEN** that star can't be tapped and the other stars can

#### Scenario: A gone segment
- **WHEN** a starred segment has been deleted
- **THEN** its row reads "This segment is no longer available", tapping it opens nothing, and its star can still be tapped

#### Scenario: Signing in again
- **WHEN** the session predates the grant stars need
- **THEN** the page says to sign in again and shows no empty message

### Requirement: Starred rows read as place rows
Each star in the starred list SHALL be drawn as a row in one open list: a tile holding its segment's line, then its current name over a muted line of its sport groups, with its status after them only while it is proposed, a duplicate or archived, and its length with its unit under that; then the athlete's best time, and the star. The time SHALL move under the length where beside it the name would take more than two lines. A star whose segment is gone SHALL show no tile, length or time, and keep its wording.

#### Scenario: A ride segment
- **WHEN** an athlete using kilometres has starred an active 2.10 km ride and run segment rated Intermediate, which they have ridden in 6:32
- **THEN** its row shows its line in blue, its name over "Ride, Run" and "2.10 km", then "6:32" over "Your best", and the filled star

#### Scenario: An archived segment
- **WHEN** an athlete has starred an archived ride segment
- **THEN** its row's line reads "Ride · Archived"

### Requirement: A starred row draws the segment's line
Each starred row's tile SHALL draw the segment's whole line, north up and in proportion, in the colour of its trail rating with that colour's casing, or in the unrated colour. It SHALL be drawn on the device from the segment already loaded, with no map and no request. It SHALL be hidden from screen readers, and a rated segment's rating SHALL be read in the row instead. A segment whose line can't be read SHALL keep an empty tile.

#### Scenario: An unrated climb
- **WHEN** the athlete has starred a climb with no trail rating
- **THEN** its row draws its line in grey

#### Scenario: A rated segment with VoiceOver
- **WHEN** VoiceOver reaches a starred segment rated Difficult
- **THEN** it reads the rating with the name, type, length and best time, and says nothing of the drawing

### Requirement: A starred row shows the athlete's own best
A starred row SHALL show the athlete's own fastest time on the segment over "Your best": on a ranked lap track, their fastest lap to the tenth over "Your best lap". A segment they have no effort on SHALL read "No time yet". A segment nobody is ranked on (a lift, an unranked track, a snowmobile segment) SHALL show neither. The time SHALL be the one `feed.getSegment` serves that athlete, shown only on their own list.

#### Scenario: Not ridden yet
- **WHEN** the athlete has starred a segment they have never ridden
- **THEN** its row reads "No time yet"

#### Scenario: A ranked pump track
- **WHEN** the athlete's fastest lap on a starred ranked track is 56.2 seconds
- **THEN** its row reads "56.2" over "Your best lap"

#### Scenario: A ski lift
- **WHEN** the athlete has starred a ski lift they have ridden
- **THEN** its row shows no time and doesn't read "No time yet"

### Requirement: Starred rows hold at large text
When the text is too large for the name and the time side by side, the time SHALL move under the length, with the star staying at the row's trailing edge. At large text (the system's accessibility sizes on iPhone, 1.3 times and up elsewhere) the words SHALL go under the tile, across the row. The name SHALL wrap between words and never be cut off.

#### Scenario: Largest text
- **WHEN** the text is at its largest size on a phone
- **THEN** each row reads its name, type, length and time in one column under its tile, with the star level with the tile, and no word in "Flagstaff Climb" is broken
