# club-goals Specification

## Purpose

Defines club goals: who sets them, how they're stored and served, a goal's progress against its target and an even pace, a member's share, the top riders, joining, and the club goal's page.

## Requirements

### Requirement: A club goal
A club goal SHALL have:
- a name;
- a measure: distance, moving time, elevation gain or activity count;
- one club stat sport among the club's sports, or every club sport;
- a whole-number target in metres, seconds or activities;
- one span, from a start date to an end date, of at most a year.

The sport "other" SHALL offer moving time and activity count only (clubs/club-stats). A club goal SHALL NOT repeat.

#### Scenario: December's distance
- **WHEN** an admin sets "10,000 km in December" for rides from Dec 1 to Dec 31
- **THEN** the club goal measures ride distance with a target of 10,000,000 metres over that span

#### Scenario: Every club sport
- **WHEN** an admin of a club with ride and run sets "500 hours this winter" for every club sport
- **THEN** the goal counts moving time in ride and run

### Requirement: Only owners and admins set club goals
The app SHALL offer New club goal, and Change, End and Delete for a club goal, only to the club's owners and admins. They SHALL write the goal as the club through its group session, so the goal stays with the club when the admin who set it leaves.

#### Scenario: Moderator
- **WHEN** a moderator with no other role opens their club
- **THEN** no New club goal is offered, and a club goal's page offers no Change, End or Delete

#### Scenario: Admin leaves
- **WHEN** the admin who set a club goal leaves the club
- **THEN** the goal stays, unchanged

### Requirement: An ended club goal keeps its outcome
Once a club goal's span has passed, the app SHALL offer no Change for it, and the AppView SHALL judge it against the target it had at the end of its span, whatever its record says later.

#### Scenario: Target lowered after the span
- **WHEN** "10,000 km in December" ended at 9,400 km and its record's target is later rewritten to 9,000 km
- **THEN** it is still served as missed, at 9,400 of 10,000 km

### Requirement: A club goal's progress is the club's stats total
A club goal's progress SHALL be the sum of the club's stats totals for its sport and measure over each local day of its span, counted by the rules of clubs/club-stats:
- only listed members;
- no Only me activities;
- implausible speeds left out;
- combined recordings counted once;
- takedowns and hides applied, a hidden activity still counting for its own athlete.

Like the stats, it SHALL count only the members the club's leaderboard shows the viewer, and SHALL serve totals and counts only. Joining SHALL NOT change what counts.

#### Scenario: A Followers ride counts
- **WHEN** a listed member who hasn't joined the goal records a Followers ride on Dec 10
- **THEN** its distance counts toward "10,000 km in December"

#### Scenario: An Only me ride
- **WHEN** a member who joined records an Only me ride
- **THEN** it counts in neither the club's total nor their share

#### Scenario: Blocked member
- **WHEN** a viewer has blocked a member who rode 400 km in December
- **THEN** the total that viewer is served leaves those 400 km out

### Requirement: Pace against the target
A club goal in its span SHALL say how its total stands against an even pace from its start to its end, in whole days ahead or behind ("1 day ahead", "On pace"), as goals/goal-progress says for an athlete's goal. A goal not yet started SHALL say when it starts. A goal whose span has passed SHALL say whether it was met.

#### Scenario: Ahead
- **WHEN** on Dec 11 "10,000 km in December" stands at 3,920 km
- **THEN** it reads "3,920 km · 1 day ahead"

#### Scenario: Over
- **WHEN** January 1 comes and the December total was 9,400 km
- **THEN** the goal reads "Missed · 9,400 of 10,000 km"

### Requirement: Who is served a club goal
The AppView SHALL serve a club goal and its total to the club's confirmed members and, when the club is Public, to any signed-in viewer. It SHALL refuse it to anyone else, and for a club that is taken down, Limited or Unavailable, as it refuses the club's stats. The top riders and the number who joined SHALL be served to confirmed members only.

#### Scenario: Non-member of a Public club
- **WHEN** a signed-in non-member opens a Public club with "10,000 km in December" in progress
- **THEN** they are served the goal and "3,920 km · 1 day ahead", and no riders or joined count

#### Scenario: Non-member of a members-only club
- **WHEN** a non-member asks for the goals of a club that isn't Public
- **THEN** the AppView refuses them

### Requirement: Joining a club goal
A confirmed member SHALL be able to join a club goal of their club in one tap. Joining SHALL save a goal of their own of kind `club` that names the club goal, at Only me unless they choose otherwise. It SHALL then show on their Goals page and their feed's goal tiles. Leaving SHALL delete that goal. A member SHALL be able to join a goal once.

#### Scenario: Join from the club page
- **WHEN** a member taps Join on "10,000 km in December" in their club's This week card
- **THEN** an Only me club goal is saved for them, the row says Joined, and their Goals page shows the goal in its Club card

#### Scenario: Leave the goal
- **WHEN** a member who joined chooses Leave goal from the club goal's page
- **THEN** their own goal is deleted, the club's total is unchanged, and the club page offers Join again

### Requirement: A member's share
A member who joined SHALL be served their share: their own total over the span under the same rules as the club's total. Only they SHALL be served it. An unlisted member SHALL see that they're not listed in the club's stats, with List me, instead of a share.

#### Scenario: You gave
- **WHEN** a member who joined has ridden 214 counted km in December
- **THEN** their Goals page's Club card says "You gave 214 km"

#### Scenario: Not listed
- **WHEN** a member who joined has turned off "List me in this club's stats"
- **THEN** in place of the share they see "You're not listed in this club's stats" with List me

### Requirement: The goal's board and who joined
A member SHALL be served the goal's board: listed members ranked by their totals over the span, highest first, with ties ordered stably, paged with a cursor. Their own entry SHALL be served with every page. The ranking SHALL leave out members blocked either way with the viewer, or hidden by label. They SHALL also be served how many members joined, as a count only.

#### Scenario: Own place
- **WHEN** a member ranked 9th opens the goal's page
- **THEN** it shows ranks 1 to 3 and their own row, ranked 9th, marked as theirs

### Requirement: A joined goal follows the club goal
A member's club-kind goal SHALL follow the club goal it names:
- it shows the club goal's current name, target and span;
- it is ended once the club goal's span has passed, keeping whether it was met;
- it says "This club goal was removed" when the club goal is deleted;
- it says "You're no longer in this club" when they leave the club.

In the last two cases it SHALL have no progress and SHALL be offered for deletion.

#### Scenario: Target raised
- **WHEN** an admin raises the target from 10,000 km to 12,000 km
- **THEN** each member's joined goal shows 12,000 km on the next read

#### Scenario: Left the club
- **WHEN** a member who joined leaves the club
- **THEN** their goal says "You're no longer in this club", with Delete

### Requirement: A club goal's page
Opening a club goal SHALL show its page:
- a kicker naming the club, sport and span ("WASATCH RIDERS · RIDE · DECEMBER") over the goal's name;
- a card with the total against the target and its pace, and the span's cumulative chart against a dashed even-pace line with a Today rule;
- for members, three figures: You gave (or Join), how many counted ("Riders counted") and Joined;
- for members, the board's card ("Top riders") with the first three ranks and the member's own row, then the whole first page ("All riders");
- a footer saying which activities count.

The count's label, the board's title and its All button SHALL name the board's people by the goal's sport: riders for Ride and E-bike, runners for Run, swimmers for Swim, hikers for Hike, paddlers for Paddle, skiers for Nordic and Alpine, athletes for Other, and members for a goal counting every club sport.

A member who joined SHALL find Leave goal in the page's menu. Owners and admins SHALL find Change, End and Delete there. A non-member SHALL see only the kicker, name, card and footer.

#### Scenario: A member's page
- **WHEN** a member who joined opens "10,000 km in December" on Dec 11
- **THEN** it shows "3,920 km of 10,000 · 1 day ahead", the chart, 214 km You gave, 41 Riders counted, 38 Joined and Top riders with their own row

#### Scenario: The board named by sport
- **WHEN** a member opens a Run goal, and then a goal counting every club sport
- **THEN** the first says Runners counted, Top runners and All runners, and the second Members counted, Top members and All members

### Requirement: The new club goal form
New club goal SHALL show:
- the club;
- the goal's name, sport, measure, target and span;
- a line of what the club did in the two most recent spans of the same length;
- a line saying who will see the goal, which follows the club's visibility.

It SHALL commit from the save bar, which names the goal and its sport beside Add goal. Cancel SHALL ask before dropping entered fields.

#### Scenario: Public club
- **WHEN** an admin of a Public club opens New club goal
- **THEN** the form says anyone signed in sees the goal and the club's total, and only members see who gave what

#### Scenario: What the club did before
- **WHEN** an admin sets ride distance from Dec 1 to Dec 31, and the club rode 9,105 km from Sep 30 to Oct 30 and 8,240 km from Oct 31 to Nov 30
- **THEN** the form says "In the last two 31-day spans the club did 9,105 km, then 8,240 km", counted as the club's stats count for them, and says it again for the measure or sport they choose next

#### Scenario: Spans end before today
- **WHEN** an admin sets a goal that starts after today
- **THEN** the two spans end yesterday, never counting today or later

#### Scenario: No line without a span
- **WHEN** the end comes before the start, or the AppView can't answer
- **THEN** the form shows no line of what the club did

### Requirement: Club goals are native on every platform
The club goal screens SHALL be drawn with the shared Compose UI on Android, desktop and web and natively in SwiftUI on iOS, with the same order, words and taps. Every chart SHALL be read by assistive technology as one sentence ("10,000 km in December: 3,920 km, 1 day ahead").

#### Scenario: Screen reader on the Club card
- **WHEN** a screen reader reaches a club goal's chart on the Goals page
- **THEN** it reads "10,000 km in December: 3,920 km, 1 day ahead"

### Requirement: The goal's board shows its podium
On a club goal's page the first three ranks SHALL be gold medallions (`segments/segment-leaderboards`), each member a row with no winner's band, on every platform.

#### Scenario: Top riders
- **WHEN** a member ranked 9th opens the goal's page
- **THEN** ranks 1 to 3 show as gold medallions, and their own row shows a plain 9, marked as theirs
