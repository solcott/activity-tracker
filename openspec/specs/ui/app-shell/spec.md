# ui/app-shell Specification

## Purpose

The pieces every signed-in app shell shares on Android, iOS and desktop: the shell's colours, the Your week card at the head of the feed, Add as the shell's own action, and the athlete's avatar as You. Each platform's shell places them; the web keeps its own shell (`ui/web-shell`).

## Requirements

### Requirement: The shell's colours
The shells on Android, iOS and desktop SHALL draw from one palette, the same values as the web shell's: dusk (#2B2140) as the ground of navigation and of the Your week card, Ridgeline Violet (#5B3FC4) for the selected destination's pill and for Add, #9C86F0 for past days' bars and white for today. In dark mode the page SHALL be Night Ground (#141316), the Your week card and floating navigation dusk one step up (#2A2140) edged by a 1px #CABEFF hairline at 15%, attached navigation (Android's bar and rail) a deeper dusk (#1E1830), and past days' bars #8E78E0. Text and icons on dusk SHALL meet WCAG AA contrast.

#### Scenario: Dark mode card
- **WHEN** the athlete opens the feed with the device in dark mode
- **THEN** the Your week card is dusk #2A2140 with a faint violet hairline on the near-black page, its past days' bars #8E78E0 and today white

#### Scenario: Same colours on every platform
- **WHEN** the feed is shown on an Android phone, an iPhone and a desktop window
- **THEN** the Your week card's ground, bars and today's bar are the same colours on all three

### Requirement: The Your week card heads the feed
The athlete's own feed SHALL open with the Your week card on Android, iOS and desktop, drawn from the athlete's week (`goals/athlete-week`): "Your week" and the week's dates, this week's time, distance and number of activities in the athlete's units, then seven day bars Monday to Sunday with their initials, today's bar white and its initial bold. On a window under 600dp wide the figures SHALL sit above the bars; wider, the figures SHALL sit at the start and the bars beside them. The card SHALL scroll with the feed, and no other feed or tab SHALL show it.

#### Scenario: A phone's feed
- **WHEN** the athlete with 6 h 12, 31.4 mi and 4 activities this week opens the feed on a phone
- **THEN** the feed's first item is the Your week card reading "Your week", "Dec 8 – 14", 6 h 12, 31.4 mi and 4 over seven bars with today's white

#### Scenario: A wide window
- **WHEN** the athlete opens the feed in a 1200dp-wide desktop window
- **THEN** the card's figures sit at its start and the seven bars beside them on one row

#### Scenario: Another athlete's feed
- **WHEN** the athlete opens a club's feed or another athlete's profile
- **THEN** no Your week card shows

### Requirement: The day bars' scale
A day's bar SHALL be drawn from its time, full height being the longest day of this week or last week, whichever is longer. A day with no activity SHALL show a low empty bar, and days after today a fainter one.

#### Scenario: One short run
- **WHEN** the athlete's only activity this week is a 32-minute run on Wednesday and last week's longest day was 1 h 28
- **THEN** Wednesday's bar is about a third of full height

#### Scenario: A new best day
- **WHEN** the athlete rides 3 h on Saturday, longer than any day of either week
- **THEN** Saturday's bar is full height and the other days' bars shrink to its scale

### Requirement: The empty week folds to one line
While the athlete has no activity this week, the Your week card SHALL fold to one line: "Your week" over "Nothing yet this week", with an Add button that opens Add's choices. With the first activity of the week it SHALL open to the full card.

#### Scenario: Monday morning
- **WHEN** the athlete opens the feed on Monday before any activity
- **THEN** the card is one dusk row reading "Nothing yet this week" with Add

#### Scenario: The first save
- **WHEN** the athlete saves a manual run from that row's Add
- **THEN** the card opens to its full form with the run's time, distance and one activity, and Monday's bar drawn

### Requirement: The card reads as one sentence
A screen reader SHALL read the Your week card as one element: the week's dates, then its time, distance and activities, then which days had activity. The folded card SHALL read "Your week, nothing yet this week" and its Add as a separate button.

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the card with runs on Monday and Wednesday
- **THEN** it reads "Your week, Dec 8 to 14: 1 hour 10 minutes, 8.7 miles, 2 activities. Active Monday and Wednesday."

### Requirement: Add is the shell's action
Android's and desktop's shells SHALL offer Add beside their navigation on every tab, and iOS's where its shell places it (the feed's accessory, the iPad sidebar), offering Record where the device can record, Manual activity and Import a file, in that order; desktop and the web have no Record. A choice SHALL open its screen on the current tab's stack. While its shell offers Add, the feed SHALL NOT draw an Add of its own, nor Android's Record button.

#### Scenario: Add from Clubs
- **WHEN** the athlete, on a club's page, chooses Add then Manual activity
- **THEN** the manual activity form opens over the club's page

#### Scenario: Desktop has no Record
- **WHEN** the athlete opens Add on desktop
- **THEN** it offers Manual activity and Import a file only

### Requirement: How Add's choices open on each platform
On an Android phone Add SHALL open Material 3 Expressive's FAB menu: the extended Add becomes a close button and the choices rise above it as labelled pills over a scrim. On iOS Add SHALL open the system menu with the three choices. On desktop Add activity SHALL be a split button: its main part opens Manual activity (⌘N on macOS, Ctrl+N elsewhere), and its arrow lists Manual activity and Import a file (⌘O, Ctrl+O). The keyboard shortcuts SHALL work from any tab.

#### Scenario: Android FAB menu
- **WHEN** the athlete taps Add on an Android phone that can record
- **THEN** Record, Manual activity and Import a file rise above a close button, and Back or the close button folds them away

#### Scenario: Desktop shortcut
- **WHEN** the athlete presses ⌘O on Search
- **THEN** the file import opens

### Requirement: You is the athlete's avatar
Every shell's navigation SHALL show You as the athlete's profile photo, cropped round, falling back to the person icon when they have none or it fails to load. When You is selected the photo SHALL sit in the same selected pill (or tint, on iOS) as the other destinations, inside a 2px ring: white on dusk, violet on the iOS tab bar's glass. A screen reader SHALL name it "You".

#### Scenario: Selected on Android
- **WHEN** the athlete opens their profile on an Android phone
- **THEN** You shows their photo in a violet pill with a white ring around the photo

#### Scenario: No photo
- **WHEN** the athlete has no profile photo
- **THEN** You shows the person icon, selected like any other destination
