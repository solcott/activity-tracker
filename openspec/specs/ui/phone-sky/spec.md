# ui/phone-sky Specification

## Purpose

The violet sky over mountain ranges that a tab's first page and sign-in open with on Android and iOS, and how the feed's sky shows the athlete's week.

## Requirements

### Requirement: Where the sky shows
On Android and iOS the first page of Feed, Clubs and You SHALL open in a violet sky that runs under the status bar and ends in two mountain ranges, holding the page's title and actions in white. Explore, pages opened over a tab's first page and full-screen flows SHALL NOT open in the sky. Desktop and web SHALL look as they did.

#### Scenario: A tab and a page over it
- **WHEN** the athlete opens Clubs and then a club
- **THEN** Clubs shows under the violet sky, and the club's page opens on the club's own header (`clubs/club-page`)

### Requirement: The sky's colours
The sky SHALL use the web sky's colours: #5B3FC4 with ranges #7C63DC and #B9A8FF, and in dark mode #33267A with ranges #4A3A9E and #6E5AC8. Text on the sky and on the near range SHALL meet WCAG AA contrast, and the status bar's icons SHALL be light over it.

#### Scenario: Dark mode
- **WHEN** the device is in dark mode
- **THEN** the sky is #33267A and its text is white

### Requirement: The sky scrolls away
The scene SHALL scroll away with the page, leaving the title and actions on a violet bar. In a window too short for it, Android SHALL open with the bar alone. On an iPad wide enough for the feed's side pane one lower sky SHALL stay above both columns, with the title in the bar.

#### Scenario: Reading down the feed
- **WHEN** the athlete scrolls the feed down
- **THEN** the ranges and figures leave the screen and "Following" stays on a violet bar

### Requirement: The feed's sky shows the week
The feed's sky SHALL show the week's dates and this week's time, distance and number of activities over ranges drawn from the athlete's days: this week's in front, today's peak white, last week's behind, with the weekdays' initials along the foot. The tallest of last week's peaks that stands clear of this week's SHALL be labelled "Last week", except while a day's own label shows. Full height SHALL be the longest day of either week. With no activity this week it SHALL say so in place of the figures, and with none in either week it SHALL show the default ranges. The sky SHALL keep its height while the week loads.

#### Scenario: Four activities
- **WHEN** the athlete with 6 h 12, 31.4 mi and 4 activities this week opens the feed on a phone
- **THEN** the sky reads "Your week, Dec 8 – 14", 6 h 12, 31.4 mi and 4 over seven days, and no Your week card shows

#### Scenario: Monday morning
- **WHEN** the athlete opens the feed before any activity this week
- **THEN** the sky reads "Nothing recorded this week" over last week's range, its tallest peak labelled "Last week"

### Requirement: Reading a day
A tap or a sideways slide on the feed's ranges SHALL show that day's time over its peak, with a light haptic each time the day changes, and SHALL clear shortly after the finger lifts. A slide that starts up or down SHALL scroll the page. Days still to come SHALL show nothing.

#### Scenario: Sliding across the week
- **WHEN** the athlete slides from Monday to Wednesday
- **THEN** each day's time shows in turn, with a tick at each

### Requirement: The ranges move only to say something
The ranges SHALL rise from the ground the first time the feed shows the week in a visit. When the athlete comes back to a longer today, today's peak SHALL grow from its last height and show its time for a moment. With reduced motion on, both SHALL appear at once.

#### Scenario: After saving a run
- **WHEN** the athlete saves a run and returns to the feed
- **THEN** today's peak grows and its label shows for a moment

### Requirement: The week in words
A screen reader SHALL read the figures as one sentence and the ranges as one element describing both weeks.

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the figures
- **THEN** it reads "Your week, Dec 8 to 14: 1 hour 10 minutes, 8.7 miles, 2 activities. Active Monday and Wednesday."

### Requirement: You and sign-in
In a one-column window the athlete's photo SHALL stand on the edge of You's sky with their name under it, and the bar SHALL show the name only once it has scrolled away. Sign-in SHALL show the app's name and its headline in the sky over the default ranges, both giving way in a short window or at large text so a notice shows whole.

#### Scenario: Opening You on a phone
- **WHEN** the athlete opens You
- **THEN** their photo overlaps the ranges' foot, their name is under it, and the bar shows no title
