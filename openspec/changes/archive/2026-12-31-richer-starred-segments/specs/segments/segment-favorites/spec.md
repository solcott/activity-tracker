# segments/segment-favorites

## ADDED Requirements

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

## MODIFIED Requirements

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

### Requirement: Starred rows read as place rows
Each star in the starred list SHALL be drawn as a row in one open list: a tile holding its segment's line, then its current name over a muted line of its sport groups, with its status after them only while it is proposed, a duplicate or archived, and its length with its unit under that; then the athlete's best time, and the star. A star whose segment is gone SHALL show no tile, length or time, and keep its wording.

#### Scenario: A ride segment
- **WHEN** an athlete using kilometres has starred an active 2.10 km ride and run segment rated Intermediate, which they have ridden in 6:32
- **THEN** its row shows its line in blue, its name over "Ride, Run" and "2.10 km", then "6:32" over "Your best", and the filled star

#### Scenario: An archived segment
- **WHEN** an athlete has starred an archived ride segment
- **THEN** its row's line reads "Ride · Archived"
