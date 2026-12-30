# segments/segment-efforts Specification

## Purpose

Defines segment efforts: how the AppView finds where a consenting athlete's activity rode, ran or skied a segment from start to end, how long it took, when efforts are recomputed or removed, who may see each one, and how activity and segment pages show them.

## Requirements

### Requirement: Efforts come only from usable segment tracks
The AppView SHALL match an activity against segments only from its athlete's segment track, and only while that athlete's segment matching is on. It SHALL NOT match from polylines, streams or anything else, and an activity without a usable segment track SHALL have no efforts.

#### Scenario: Matching off
- **WHEN** an athlete with matching off publishes a ride along a segment
- **THEN** the ride has no effort on it

#### Scenario: Matching turned on later
- **WHEN** an athlete turns matching on and their earlier ride's segment track arrives
- **THEN** the ride gets its efforts

### Requirement: A malformed segment track gives no efforts
A segment track SHALL NOT be usable when its data can't be read, a piece's arrays differ in length, or a piece's times are negative or go backwards; times that repeat SHALL be allowed. Such a track SHALL give no efforts and no candidate riders, and SHALL remove those an earlier version of it gave.

#### Scenario: Times going backwards
- **WHEN** a segment track's piece has a time earlier than the one before it
- **THEN** its activity has no efforts and its track is counted as a rider of no candidate

#### Scenario: Negative times
- **WHEN** a segment track's piece starts at a negative time and passes a segment twice
- **THEN** its activity has no efforts, and the AppView doesn't keep retrying the track

#### Scenario: Repeated times
- **WHEN** a phone records several samples within one second, so a segment track's piece repeats a time, and the piece passes a segment
- **THEN** the activity gets its effort on the segment

#### Scenario: Valid track replaced by a malformed one
- **WHEN** an activity with efforts gets a new segment track whose data can't be read
- **THEN** the activity's earlier efforts are removed

### Requirement: An effort is a pass from start to end
An activity SHALL get an effort on a segment of its sport group each time one piece of its segment track passes within 25 m of the segment's start, then follows the segment's line in order to within 25 m of its end, staying within 30 m of every point of the line. For an `alpine` run the distances SHALL be 40 m at the start and end and 50 m along the line, since skiers cross a piste's width. Following the line in reverse SHALL NOT count, and a pass SHALL NOT span two pieces.

#### Scenario: Full pass
- **WHEN** a run's segment track follows a segment from its start to its end
- **THEN** the run gets one effort on it

#### Scenario: Two laps
- **WHEN** a ride does a loop segment twice
- **THEN** the ride gets two efforts on it

#### Scenario: Wrong direction
- **WHEN** a ride covers a segment from its end to its start
- **THEN** the ride gets no effort on it

#### Scenario: Shortcut
- **WHEN** a run leaves a segment's line by more than 30 m in the middle and rejoins it
- **THEN** the run gets no effort on it

#### Scenario: Across a privacy zone
- **WHEN** a segment passes through one of the athlete's privacy zones, so their segment track has a gap there
- **THEN** the activity gets no effort on it

#### Scenario: Carving across a wide piste
- **WHEN** a skier's track swings up to 45 m either side of an `alpine` run's line while following it from top to bottom
- **THEN** the ski day gets an effort on the run

#### Scenario: Lift keeps the usual corridor
- **WHEN** a track passes 40 m to the side of a lift's line all the way up
- **THEN** it gets no effort on the lift

### Requirement: An effort's time is measured from the track
An effort SHALL start the last time the track crosses the segment's start line going forward before it follows the segment. It SHALL end the first time the track then crosses the end line. Each line SHALL run across the segment, at right angles to its first or last stretch. Each crossing SHALL be interpolated between the samples either side of it. Elapsed time SHALL be in whole seconds.

#### Scenario: Elapsed time
- **WHEN** a run reaches a segment's start 120.4 s into the run and its end 731.6 s in
- **THEN** its effort's elapsed time is 611 s, starting 120 s into the activity

#### Scenario: Stop just past the start
- **WHEN** a ride crosses a segment's start line, stops 8 m past it for 60 s, then rides on to the end
- **THEN** the stop counts toward its effort

#### Scenario: Stop at the end
- **WHEN** a run crosses a segment's end line 731 s in and then stands within 25 m of the end until 900 s
- **THEN** its effort ends at 731 s

#### Scenario: Switchbacks just past the start
- **WHEN** a segment starts with tight switchbacks, and a later leg crosses the start line again going forward within 25 m of the start
- **THEN** its effort still starts where the track first set off along the segment

#### Scenario: Switchbacks just before the end
- **WHEN** a segment ends with tight switchbacks, and an earlier leg crosses the end line going forward within 25 m of the end
- **THEN** its effort doesn't end until the track crosses the end line on the segment's last stretch

#### Scenario: Sparse samples
- **WHEN** a ride sampled every 40 m at a steady speed passes a segment's start halfway between two samples
- **THEN** its effort starts at the time halfway between those two samples

### Requirement: An effort records when it began only as an offset
An effort SHALL record when it began as a whole number of seconds from the activity's start, and SHALL NOT be stored with a wall-clock time.

#### Scenario: Effort stored
- **WHEN** a run's effort on a segment starts 120.4 s into the run
- **THEN** the effort records that it began 120 s into the activity, and no date or time of day

### Requirement: A stop at a segment's start or end isn't timed
When the track moves slower than walking pace between the samples either side of a start or end crossing (a stop or a recording gap), the start SHALL take the later sample's time and the end the earlier one's.

#### Scenario: Stop short of the start
- **WHEN** a ride stops 8 m short of a segment's start from 4812 s to 4956 s into the ride, recording all the while, then rides the segment and crosses its end line at 5448 s
- **THEN** its effort starts within one second of 4956 s into the activity and its elapsed time is within one second of 492 s

#### Scenario: Recording paused at the start
- **WHEN** a ride's last sample before a 144 s recording gap is 4812 s in, 8 m short of a segment's start, its next is 4956 s in, 7 m past the start, and it then rides the segment and crosses its end line at 5448 s
- **THEN** its effort starts 4956 s into the activity and its elapsed time is 492 s

### Requirement: Members of a combined activity get no efforts
An activity that is a valid member of a combined activity SHALL get no efforts. The combined activity SHALL get them instead, from its own segment track.

#### Scenario: Two recordings combined
- **WHEN** an athlete combines a watch run and a phone run of the same outing
- **THEN** only the combined activity has efforts, so the outing doesn't count twice

### Requirement: Efforts follow their sources
Efforts SHALL be recomputed when an activity's segment track, the activity, or a segment changes. A new segment SHALL be matched against the existing usable segment tracks that pass near it. Deleting an activity, its segment track or a segment, turning the athlete's matching off, deleting their `self` space or deleting their account SHALL remove the efforts that came from it.

#### Scenario: New segment
- **WHEN** a segment is created along a trail that 40 consenting athletes' earlier runs followed
- **THEN** each of those runs gets its effort without the athletes doing anything

#### Scenario: Track re-trimmed
- **WHEN** an athlete adds a privacy zone that cuts through a segment, and their segment tracks are rewritten
- **THEN** their efforts on that segment are removed

#### Scenario: Matching off
- **WHEN** an athlete turns matching off
- **THEN** once the AppView indexes the setting, it serves none of their efforts

### Requirement: An effort is visible at its narrowest tier
An effort SHALL be visible at the narrowest of three visibilities: the activity's, its Map category's and its Pace/Speed category's. The AppView SHALL serve an effort only to viewers admitted to that tier. It SHALL serve nothing about an effort to anyone else, its existence included, and SHALL re-evaluate the tier when any of the three changes.

#### Scenario: Public activity, followers map
- **WHEN** an athlete's Public run has its Map category at Followers
- **THEN** its efforts are shown to the athlete's effective followers and to no one else

#### Scenario: Only me
- **WHEN** an athlete's Only me ride has efforts
- **THEN** only the athlete sees them

#### Scenario: Activity narrowed
- **WHEN** an athlete changes a Public run to Mutuals
- **THEN** its efforts stop being shown to anyone who isn't a mutual

### Requirement: Hidden efforts are left out for others
Like a feed, the AppView SHALL leave out, for viewers other than their athlete, efforts from an activity or account labelled `!hide` (`moderation/labels`), and efforts on a segment the viewer isn't served.

#### Scenario: Hidden activity's efforts
- **WHEN** an athlete's Public ride carries `!hide`
- **THEN** its efforts are left out of every board and effort list for others, and the athlete still sees them

### Requirement: Every effort list applies one rule
Leaderboards, Mayors boards, an activity's and an athlete's effort lists and a dive site's visits (`sites/site-regulars`) SHALL all apply one rule for which efforts a viewer may see: an effort's narrowest tier, less hidden efforts.

#### Scenario: Only me effort on boards
- **WHEN** an athlete's Only me ride has an effort on a segment
- **THEN** no leaderboard, Mayors board or effort list shows it to anyone but the athlete

### Requirement: An activity's efforts are listed with it
`feed.getActivitySegments` SHALL list the efforts on an activity that the viewer may see, in the order they began. Each SHALL have the segment's view, the elapsed time, when it began, whether it is the athlete's fastest effort on that segment among those the viewer may see, and its personal mark with any time gained (`segments/personal-marks`). An activity the viewer may not see SHALL be `NotFound`.

#### Scenario: Activity page
- **WHEN** a follower opens an athlete's Public ride that passed three segments
- **THEN** they see three efforts, in order, with the fastest of the athlete's visible efforts on each marked, and each effort's personal mark

#### Scenario: Hidden activity
- **WHEN** a stranger asks for the segments of an athlete's Followers ride
- **THEN** the AppView answers `NotFound`

### Requirement: An athlete's efforts on a segment are listed
`feed.getSegmentEfforts` SHALL list one athlete's efforts on a segment that the viewer may see, fastest first, with a cursor; on a ranked track by best lap, and on any other track newest first. Each SHALL name the activity it came from, its elapsed time, and the activity's date, and a track effort its laps and best lap as `segments/lap-tracks` serves them.

#### Scenario: Own history
- **WHEN** an athlete opens a segment they've run five times
- **THEN** they see all five efforts, fastest first

#### Scenario: Another athlete's efforts
- **WHEN** a viewer asks for a stranger's efforts on a segment, and two of the stranger's three efforts are on Public activities
- **THEN** they see those two only

#### Scenario: Sessions on a short track
- **WHEN** an athlete opens a 400 m running track they've run on three days
- **THEN** they see the three sessions, newest first, each with its laps and time on the track

### Requirement: The app shows efforts on the activity page
The activity page SHALL list the activity's efforts on run segments that the viewer is given, each with its segment's name and the effort's time, and its personal mark (`segments/personal-marks`). An effort on a segment that isn't `active` SHALL also show the segment's status. Tapping one SHALL open the segment screen. An activity with no efforts on run segments SHALL show no segments section. Efforts on lifts SHALL be shown only in the Lifts section (`segments/segment-lifts`).

#### Scenario: Activity with efforts
- **WHEN** an athlete opens their own ride with two efforts
- **THEN** the page lists both segments with their times, and opens a segment's screen when one is tapped

#### Scenario: Effort on a proposed segment
- **WHEN** an athlete opens a run with an effort on a proposed segment
- **THEN** the effort is listed and marked as proposed

#### Scenario: Activity without efforts
- **WHEN** a viewer opens an activity with no efforts they may see
- **THEN** the page shows no segments section

#### Scenario: Ski day with runs and lifts
- **WHEN** a viewer opens a ski day with efforts on two runs and on one lift
- **THEN** the segments section lists the two runs, and the lift appears only in the Lifts section

### Requirement: The segment screen shows the segment and the viewer's efforts
The segment screen SHALL show the segment's line on a map, its name, length, sport group and status, a link to the original for a `duplicate`, and the viewer's own efforts on it, fastest first.

#### Scenario: Duplicate segment's screen
- **WHEN** an athlete opens a segment marked `duplicate`
- **THEN** the screen shows that it's a duplicate and links to the original

### Requirement: Only proposed and active segments get new efforts
The AppView SHALL match segment tracks only against `proposed` and `active` segments. A segment marked `duplicate` SHALL lose its efforts. An `archived` segment SHALL keep the efforts it has but get no new ones, and a later change to an activity SHALL remove that activity's efforts on it rather than recompute them.

#### Scenario: Duplicate segment
- **WHEN** a ride passes both a segment and a duplicate of it
- **THEN** the ride gets an effort on the original only

#### Scenario: Archived segment
- **WHEN** an athlete rides an archived segment
- **THEN** the ride gets no effort on it, and their earlier efforts on it stay

### Requirement: An athlete's leaderboard entry carries a top-10 rank
In `feed.getActivitySegments`, the effort that is the athlete's entry on the segment's all-time, everyone board of the effort's own type, as `segments/segment-leaderboards` builds it for that viewer, SHALL carry its rank on that board when the rank is 10 or better. That entry is the athlete's fastest ranked effort the viewer may see, so it SHALL carry the rank even when a faster effort of theirs isn't ranked. No other effort SHALL carry a rank.

#### Scenario: Third place
- **WHEN** a viewer opens a Public ride whose effort is 3rd on the board they see
- **THEN** the effort carries rank 3

#### Scenario: Ranked among its own type
- **WHEN** a handcycle effort is 6th among all efforts on a ride segment but 1st among handcycles
- **THEN** it carries rank 1

#### Scenario: Outside the top 10
- **WHEN** the ride's effort is 11th on the viewer's board
- **THEN** it carries no rank

#### Scenario: Faster effort excluded
- **WHEN** an athlete's fastest effort is on an activity excluded from leaderboards, and their next fastest is 1st on the board
- **THEN** the next fastest carries rank 1, and the excluded one, which keeps its personal mark, carries none

#### Scenario: Proposed segment
- **WHEN** the ride's effort is on a proposed segment
- **THEN** it carries no rank

### Requirement: The athlete learns why an effort isn't ranked
When the viewer is the effort's own athlete and the segment is `active`, an effort that leaderboards don't rank SHALL say why: the athlete hides from leaderboards, the activity is excluded, or the effort is faster than plausible, in that order of precedence. No other viewer SHALL be told.

#### Scenario: Implausible effort
- **WHEN** an athlete opens their run with an effort faster than the run cap
- **THEN** the effort says it's faster than plausible

#### Scenario: Other viewer
- **WHEN** a follower opens the same run
- **THEN** the effort carries neither a rank nor a reason

### Requirement: The activity page shows ranks
The activity page SHALL show an effort's rank, when it has one, after its personal mark, as a place overall ("2nd overall"), and SHALL show the athlete their own effort's reason for not being ranked.

#### Scenario: Top-10 badge
- **WHEN** a viewer opens a ride whose effort carries rank 2
- **THEN** the effort is shown with "2nd overall"

#### Scenario: Excluded activity
- **WHEN** an athlete opens their own ride excluded from leaderboards
- **THEN** its efforts say they aren't on leaderboards because the ride is excluded

### Requirement: Overlapping efforts are grouped on the activity page
The activity page SHALL group two efforts whose time spans on the activity overlap by more than 2 seconds and by more than a quarter of the shorter one's span, together with any effort grouped with either, set apart from other groups. Efforts whose spans only meet end to end, or overlap by less, SHALL NOT be grouped. Groups SHALL be in the order they began. An effort that overlaps no other SHALL be shown as on its own, with no span bar.

#### Scenario: Whole trail and its stretches
- **WHEN** a ride has an effort on a whole trail from 0:00 to 15:08 and efforts on its two stretches from 0:00 to 8:54 and 8:54 to 15:08
- **THEN** the three efforts are shown as one group

#### Scenario: Stretches end to end
- **WHEN** a run has efforts on two stretches, one ending at 10:00 and the next starting at 10:00, and no effort spanning both
- **THEN** they are shown as two separate groups

#### Scenario: Segments meeting at a junction
- **WHEN** "Ghost Falls Trail: Ghost Connector Trail to Corner Canyon Road" ends 3 seconds after "Corner Canyon Road: Ghost Falls Trail to Canyon Hollow Trail" (3:34) begins, because each is timed from its own start line to its own end line
- **THEN** they are shown as two separate groups

#### Scenario: Sharing a stretch of trail
- **WHEN** one effort runs from 0:00 to 10:00 and another from 5:00 to 15:00
- **THEN** they are shown as one group

#### Scenario: No overlaps
- **WHEN** an activity's efforts don't overlap one another
- **THEN** each is listed on its own, as before

### Requirement: An effort within another is nested under it
Within a group, an effort whose span lies within a longer effort's span, to within 2 seconds at each end, SHALL be shown indented under the shortest such effort, joined to it by a guide line. Efforts with equal spans, or that overlap without one containing the other, SHALL be shown at the same depth.

#### Scenario: Stretches nested under their trail
- **WHEN** a ride's whole-trail effort spans its two stretch efforts
- **THEN** both stretches are shown indented under the whole trail, in the order they began

#### Scenario: Rounded ends still nest
- **WHEN** a stretch effort ends 1 second after the whole-trail effort containing it, because each time is rounded to whole seconds
- **THEN** the stretch is still nested under the whole trail

#### Scenario: Overlapping siblings
- **WHEN** one effort runs from 0:00 to 10:00 and another from 5:00 to 15:00
- **THEN** they are shown at the same depth in one group, in the order they began

#### Scenario: Shorter effort starting together
- **WHEN** "Rush Trail via Exit Stage Left Section to Canyon Hollow Trail" (8:12) and "Rush Trail via Exit Stage Left Section to Bonneville Shoreline Trail" (9:34) start together
- **THEN** the Canyon Hollow effort is nested under the Bonneville one

### Requirement: A group lists each effort before those nested under it
A group SHALL list each effort directly above the efforts nested under it, whatever order they began in, and efforts at the same depth under one effort (or at the top of the group) in the order they began, the longer first when they began together.

#### Scenario: Stretch timed a second before its trail
- **WHEN** "Rush Trail - Limelight Section: Bonneville Shoreline Trail - Draper Section to Creek View Foot Path" (1:11) began 1 second before "Rush Trail - Limelight Section" (3:12), and "Rush Trail - Limelight Section: Creek View Foot Path to Lower Corner Canyon Trail" (2:00) began after it
- **THEN** the group lists "Rush Trail - Limelight Section" first, then under it "Bonneville Shoreline Trail - Draper Section to Creek View Foot Path" and "Creek View Foot Path to Lower Corner Canyon Trail", in that order

### Requirement: Grouped efforts show where they fall in their group
Each effort in a group of more than one SHALL show a bar marking its span's position within the span of the whole group.

#### Scenario: Second stretch
- **WHEN** a group's whole-trail effort runs from 0:00 to 15:08 and a stretch effort from 8:54 to 15:08
- **THEN** the trail's bar fills the width and the stretch's bar fills its last 41%

### Requirement: Nested efforts drop their parent's trail name
A nested effort SHALL show its segment's name without the trail name it shares with the effort it's nested under, when its name is that trail name followed by ": " or " - ". The trail name of the effort above SHALL be its name up to the first ": ", " (", " › ", " → ", " via " or " from ". Every other effort SHALL show its full name, and the segment screen SHALL always show the full name.

#### Scenario: Stretch under its trail
- **WHEN** "Rattler: Upper Rattler Connector → Ghost Falls" is nested under "Rattler (eastbound)"
- **THEN** it is shown as "Upper Rattler Connector → Ghost Falls"

#### Scenario: Section under a parent trail
- **WHEN** "Rush - Exit Stage Left" is nested under "Rush › Exit Stage Left → Canyon Hollow"
- **THEN** it is shown as "Exit Stage Left"

#### Scenario: Section under a span from a section
- **WHEN** "Rush - 2112" is nested under "Rush from Mystic Rhythms → Canyon Hollow"
- **THEN** it is shown as "2112"

#### Scenario: Section under a span to a junction
- **WHEN** "Rush - Dreamline" is nested under "Rush → Bonneville Shoreline"
- **THEN** it is shown as "Dreamline"

#### Scenario: Name published before shortening
- **WHEN** "Rush Trail - Exit Stage Left Section" is nested under "Rush Trail via Exit Stage Left Section to Canyon Hollow Trail"
- **THEN** it is shown as "Exit Stage Left Section"

#### Scenario: Different trail
- **WHEN** "Ghost Falls: Ghost Connector → Corner Canyon Road" is nested under "Rattler (eastbound)"
- **THEN** it is shown with its full name

### Requirement: The segment page is native on iOS
On iOS a segment's page SHALL be drawn with the system's own list and bar, titled with the segment's current name, with Star in the bar when offered, its line on the native route map, its heading, its figures, its elevation profile, its boards, its Trail details, its names, its efforts and its creator, credit and status, in the shared page's order and words (`segments/segment-page`), its loading and failures as `ui/content-loading` says.

#### Scenario: An active run
- **WHEN** a viewer opens an active ride segment with a Mayor
- **THEN** the page shows the map, the heading, the length in the figure row, the Leaderboard and Mayor cards, the names and the creator

#### Scenario: A lift
- **WHEN** a viewer opens a ski lift segment
- **THEN** the page shows "Ski lift" with the lift's icon, no Leaderboard or Mayor card, no names, and "Your rides" over its efforts

### Requirement: The native segment page opens what the shared page opens
Expanding the native page's map SHALL open the enlarged map, the Leaderboard card the leaderboard, the Mayor card the Mayors board, a trail's name in the heading its Trail page, Open the original the earlier segment, and an effort its activity.

#### Scenario: Opening an effort
- **WHEN** a viewer taps one of their efforts on the native segment page
- **THEN** that effort's activity opens over the page

#### Scenario: Opening the trail
- **WHEN** a viewer taps "Hogback Ridge Trail" in the heading of the native segment page
- **THEN** that trail's native Trail page opens over the page

### Requirement: The native segment page lists the viewer's efforts
The native page SHALL list the viewer's own efforts fastest first, each with its date, its time, Best on their fastest, PR on any other that was one, its rank when in the top 10, why it isn't ranked when the shared rules say, and e-bike when it was one, or say there are none.

#### Scenario: No efforts
- **WHEN** the viewer has no efforts on the segment
- **THEN** the native page reads the shared page's empty message under the efforts' heading

### Requirement: Live results on Record are never efforts
The phone's live segment results while recording (`record/live-segments`) SHALL NOT be efforts. The AppView's matching of uploaded segment tracks SHALL stay the only source of efforts, bests, ranks, leaderboards and Mayors boards. The AppView SHALL accept no effort from a client.

#### Scenario: Different from the live time
- **WHEN** Record showed alice 6:31 on a segment and the AppView's matching of her uploaded track gives 6:32
- **THEN** her effort, her best and her rank use 6:32

#### Scenario: Live only
- **WHEN** Record showed alice a segment done that the AppView doesn't match after upload
- **THEN** she has no effort on it

### Requirement: A track gives one effort per activity
Unlike other segments, a `track` SHALL give an activity at most one effort, from its laps or its time on the track (`segments/lap-tracks`), however many times it goes round.

#### Scenario: Laps of a track
- **WHEN** a ride does 12 laps of a cycle circuit of kind `track`
- **THEN** the ride gets one effort on it, with 12 laps

### Requirement: Track efforts stay out of the segments section
The activity page's segments section SHALL leave out efforts on tracks, which show only in the Tracks card (`segments/lap-tracks`).

#### Scenario: Track session only
- **WHEN** a viewer opens a run whose only effort is on a running track
- **THEN** the page shows no segments section, and the track in its Tracks card

### Requirement: An effort row shows its marks under its name
An effort's marks SHALL show on one line under its segment's name, wrapping when they don't fit, so its time keeps its place at the end of the row: its personal mark, the time gained, then its leaderboard place. A PR SHALL be a solid badge, ink under light text (light under dark text in a dark theme), with a trophy and "PR". 2nd best, 3rd best and First time SHALL be muted text. An effort with none SHALL show no line.

#### Scenario: PR with a place
- **WHEN** alice opens her ride whose effort on Rattler is a PR by 12 seconds and 2nd on the leaderboard
- **THEN** the row reads "Rattler", then the PR badge, "12 s faster" and "2nd overall" under it, with 15:08 at the end

#### Scenario: Nothing special
- **WHEN** an effort has no mark and no place
- **THEN** its row shows only its name and time

#### Scenario: Large text
- **WHEN** the row is shown on a narrow phone at the largest text size
- **THEN** its marks wrap onto more lines and none is cut off

### Requirement: Marks don't rely on colour
Every mark SHALL be told apart by its words, and SHALL be read by a screen reader as part of its row in full ("Personal record, 12 seconds faster, 2nd overall"). A PR SHALL NOT be amber. Only a top 3 leaderboard place SHALL have an amber medal.

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the row of a PR that is 2nd overall
- **THEN** it reads the segment's name, "Personal record", the time gained, "2nd overall" and the time as one row

#### Scenario: Fifth place
- **WHEN** an effort is 5th on the leaderboard
- **THEN** its row reads "5th overall" with no medal

### Requirement: The segments heading sums up the marks
The activity page's Segments heading SHALL say how many PRs and first times its efforts hold, leaving out either at zero, and nothing with neither.

#### Scenario: A mixed ride
- **WHEN** a ride's efforts hold two PRs and three first times
- **THEN** the heading reads "Segments" with "2 PRs, 3 first times"

#### Scenario: No marks
- **WHEN** no effort is a PR or a first time
- **THEN** the heading reads "Segments" alone

### Requirement: The segment page tells the best from past PRs
On a segment's page the viewer's fastest effort SHALL be marked "Best", and any other effort of theirs that was a PR SHALL be marked "PR". No effort SHALL carry both. Best SHALL take the solid badge with the trophy, and PR the quiet neutral one, so the time that stands leads.

#### Scenario: Three times faster
- **GIVEN** alice rode Rattler in 15:40, then 15:20, then 15:08
- **WHEN** she opens its page
- **THEN** 15:08 is marked Best in the solid badge, 15:20 PR in the quiet one, and 15:40 neither

### Requirement: Efforts move with their activity
When an activity's start or UTC offset is corrected (`feed/time-correction`), its efforts SHALL keep their times and take their date from the new start. Period leaderboards, Mayors, first times and personal records SHALL count them on that date.

#### Scenario: Into this month
- **WHEN** alice moves a ride from January 1, 2000 to this month
- **THEN** its efforts have the same times and rank on this month's leaderboards

#### Scenario: Record in the right order
- **WHEN** the moved ride's best climb is faster than any of hers before its new date, and she has since beaten it
- **THEN** it was a personal record on its day, and her later effort still is one
