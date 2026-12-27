# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: An activity's efforts are listed with it
`feed.getActivitySegments` SHALL list the efforts on an activity that the viewer may see, in the order they began. Each SHALL have the segment's view, the elapsed time, when it began, whether it is the athlete's fastest effort on that segment among those the viewer may see, and its personal mark with any time gained (`segments/personal-marks`). An activity the viewer may not see SHALL be `NotFound`.

#### Scenario: Activity page
- **WHEN** a follower opens an athlete's Public ride that passed three segments
- **THEN** they see three efforts, in order, with the fastest of the athlete's visible efforts on each marked, and each effort's personal mark

#### Scenario: Hidden activity
- **WHEN** a stranger asks for the segments of an athlete's Followers ride
- **THEN** the AppView answers `NotFound`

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

### Requirement: The activity page shows ranks
The activity page SHALL show an effort's rank, when it has one, after its personal mark, as a place overall ("2nd overall"), and SHALL show the athlete their own effort's reason for not being ranked.

#### Scenario: Top-10 badge
- **WHEN** a viewer opens a ride whose effort carries rank 2
- **THEN** the effort is shown with "2nd overall"

#### Scenario: Excluded activity
- **WHEN** an athlete opens their own ride excluded from leaderboards
- **THEN** its efforts say they aren't on leaderboards because the ride is excluded

### Requirement: The native segment page lists the viewer's efforts
The native page SHALL list the viewer's own efforts fastest first, each with its date, its time, Best on their fastest, PR on any other that was one, its rank when in the top 10, why it isn't ranked when the shared rules say, and e-bike when it was one, or say there are none.

#### Scenario: No efforts
- **WHEN** the viewer has no efforts on the segment
- **THEN** the native page reads the shared page's empty message under the efforts' heading
