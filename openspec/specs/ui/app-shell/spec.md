# ui/app-shell Specification

## Purpose

The pieces every signed-in app shell shares on Android, iOS and desktop: the shell's colours, the Your week card at the head of the feed, Add as the shell's own action, and the athlete's avatar as You. Each platform's shell places them; the web keeps its own shell (`ui/web-shell`).

## Requirements

### Requirement: The shell's colours
The shells on Android, iOS and desktop SHALL draw from one palette, the same values as the web shell's: dusk (#2B2140) as the ground of navigation and of the Your week card, Ridgeline Violet (#5B3FC4) for the selected destination's pill and for Add, #9C86F0 for past days' bars and white for today. In dark mode the page SHALL be Night Ground (#141316), the Your week card and floating navigation dusk one step up (#2A2140) edged by a 1px #CABEFF hairline at 15%, attached navigation (Android's bar and rail) a deeper dusk (#1E1830), and past days' bars #8E78E0. Text and icons on dusk SHALL meet WCAG AA contrast.

#### Scenario: Dark mode card
- **WHEN** the athlete opens the feed on desktop in dark mode
- **THEN** the Your week card is dusk #2A2140 with a faint violet hairline on the near-black page, its past days' bars #8E78E0 and today white

#### Scenario: Same colours on every platform
- **WHEN** Android's bar, the iPhone's week pill and desktop's panel are shown in light mode
- **THEN** all three stand on the same dusk #2B2140

### Requirement: The Your week card heads the feed
The athlete's own feed SHALL open with the Your week card on desktop, drawn from the athlete's week (`goals/athlete-week`): "Your week" and the week's dates, this week's time, distance and number of activities in the athlete's units, then seven day bars Monday to Sunday with their initials, today's bar white and its initial bold. On a window under 600dp wide the figures SHALL sit above the bars; wider, the figures SHALL sit at the start and the bars beside them. The card SHALL scroll with the feed, and no other feed or tab SHALL show it. Android and iOS SHALL show the week in the feed's sky instead (`ui/phone-sky`).

#### Scenario: A phone's feed
- **WHEN** the athlete opens the feed on a phone
- **THEN** the feed's sky holds the week and no Your week card shows

#### Scenario: A narrow window
- **WHEN** the athlete with 6 h 12, 31.4 mi and 4 activities this week opens the feed in a 500dp-wide desktop window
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
While the athlete has no activity this week, the Your week card SHALL fold to one line: "Your week" over "No activities yet", with an Add button that opens Add's choices. With the first activity of the week it SHALL open to the full card.

#### Scenario: Monday morning
- **WHEN** the athlete opens the feed on Monday before any activity
- **THEN** the card is one dusk row reading "No activities yet" with Add

#### Scenario: The first save
- **WHEN** the athlete saves a manual run from that row's Add
- **THEN** the card opens to its full form with the run's time, distance and one activity, and Monday's bar drawn

### Requirement: The card reads as one sentence
A screen reader SHALL read the Your week card as one element: the week's dates, then its time, distance and activities, then which days had activity. The folded card SHALL read "Your week, no activities yet" and its Add as a separate button.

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
- **WHEN** the athlete presses ⌘O on Explore
- **THEN** the file import opens

### Requirement: You is the athlete's avatar
Every shell's navigation SHALL show You as the athlete's profile photo, cropped round, falling back to the person icon when they have none or it fails to load. When You is selected the photo SHALL sit in the same selected pill (or tint, on iOS) as the other destinations, inside a 2px ring: white on dusk, violet on the iOS tab bar's glass. A screen reader SHALL name it "You".

#### Scenario: Selected on Android
- **WHEN** the athlete opens their profile on an Android phone
- **THEN** You shows their photo in a violet pill with a white ring around the photo

#### Scenario: No photo
- **WHEN** the athlete has no profile photo
- **THEN** You shows the person icon, selected like any other destination

### Requirement: Android phones navigate from a dusk bar
On Android in a window under 600dp wide, the shell SHALL show an attached navigation bar across the window's foot on dusk, with no shadow: Feed, Explore, Clubs and You (the athlete's avatar), each with its label. The selected destination SHALL be a violet pill with its icon and label in white, the others white at reduced emphasis. In dark mode the bar SHALL be the deeper attached dusk. The bar's dusk SHALL run under the system's gesture or button bar. Its top edge SHALL carry no week mark.

#### Scenario: A phone's feed
- **WHEN** the athlete opens the feed on an Android phone
- **THEN** a dusk bar at the foot shows Feed, Explore, Clubs and their avatar as You, with Feed in a violet pill

#### Scenario: Gesture navigation
- **WHEN** the phone uses gesture navigation
- **THEN** the bar's dusk continues under the gesture handle to the screen's edge

### Requirement: The pill moves as Material's own
Choosing another destination SHALL move the selection with Material 3's navigation bar and rail motion: the old pill fades as the new one grows from its centre. With reduced motion on, the selection SHALL change at once.

#### Scenario: Feed to Clubs
- **WHEN** the athlete taps Clubs on the feed
- **THEN** Feed's pill fades while Clubs' grows in place, and Clubs' first page shows

### Requirement: Add floats above the phone's bar
On an Android phone the shell's Add SHALL be the violet Add (Material 3 Expressive's toggle FAB, read aloud as Add activity) above the bar at the right, on every page that shows the bar, opening Add's choices as the FAB menu (`app-shell-foundation`). It SHALL hide while the page scrolls down and come back on any scroll up or when the page can't scroll further. Pages SHALL leave room at the end of their content so their last item can scroll clear of Add. A page with a bottom bar of its own (a Save bar, a comment field) SHALL hold the window's foot, and Add SHALL step aside while it shows, as it SHALL on Explore, whose sheet holds the foot of the page.

#### Scenario: Reading the feed
- **WHEN** the athlete scrolls down the feed
- **THEN** Add slides away, and it returns as soon as they scroll up a little

#### Scenario: The end of a list
- **WHEN** the athlete scrolls to the last card of a profile's activities
- **THEN** the card's action row is clear of Add

#### Scenario: A tab with nothing to scroll
- **WHEN** the athlete opens a club with two members
- **THEN** Add shows above the bar

### Requirement: Android tablets navigate from a dusk rail
On Android in a window from 600dp wide, the shell SHALL show Material 3 Expressive's collapsed navigation rail, 96dp wide and the window's full height on dusk, with no shadow: Add as a 56dp violet button at its top opening Add's choices as the FAB menu beside it, then Feed, Explore, Clubs and You with their labels, the selected one a violet pill. In dark mode the rail SHALL be the deeper attached dusk. The rail SHALL carry no week; the feed's sky is the week. The rail SHALL sit inside the display cutout and the system bars.

#### Scenario: A tablet upright
- **WHEN** the athlete opens the feed on an 800dp-wide tablet
- **THEN** a 96dp dusk rail runs down the left edge with Add at its top and Feed selected, and the feed's sky spans the top beside it

#### Scenario: Add from the rail
- **WHEN** the athlete taps the rail's Add on a tablet that can record
- **THEN** Record, Manual activity and Import a file open beside it

### Requirement: The bar and rail step aside
Full-screen flows (`TopLevelDestination.FullScreenFlows`) SHALL show neither the bar, the rail nor Add. While the on-screen keyboard is open on a phone the bar and Add SHALL hide, so the page's field sits just above the keyboard.

#### Scenario: Recording
- **WHEN** the athlete opens Record from Add
- **THEN** the recording screen fills the window with no bar and no Add

#### Scenario: Typing a comment
- **WHEN** the athlete focuses the comment field on a phone
- **THEN** the bar and Add hide and the field sits above the keyboard

### Requirement: The feed's accessory on iOS
On iOS 26.1 and later the Feed tab SHALL show the tab bar's bottom accessory as a dusk pill: this week's time, seven mini bars (today white) and a white Add opening Add's choices as the system menu. The other tabs SHALL show no accessory while nothing is recording. While the feed shows the pill, the feed's navigation bar SHALL NOT show Add. Before iOS 26.1 there SHALL be no accessory, and the feed's navigation bar SHALL keep its Add.

#### Scenario: The feed on iOS 26.1
- **WHEN** the athlete opens the feed on an iPhone with iOS 26.1
- **THEN** a dusk pill above the tab bar reads this week's time with its bars and Add, and the feed's bar has no Add

#### Scenario: Clubs
- **WHEN** the athlete switches to Clubs
- **THEN** no accessory shows

#### Scenario: iOS 18
- **WHEN** the athlete opens the feed on iOS 18
- **THEN** the feed's navigation bar has Add and there is no pill

### Requirement: The recording as the accessory
On iOS 26.1 and later, while a recording runs, every tab SHALL show the accessory as the live recording: a red dot, the elapsed time, the distance and the sport, and a Pause button (Resume while paused). A tap on the pill outside the button SHALL open Record. When the recording is saved or discarded the accessory SHALL return to the feed's pill on Feed and go away on the other tabs.

#### Scenario: Pausing from Clubs
- **WHEN** the athlete, recording a run, taps Pause in the accessory on Clubs
- **THEN** the recording pauses, the button becomes Resume, and Clubs stays on screen

#### Scenario: Opening Record
- **WHEN** the athlete taps the recording pill's time
- **THEN** Record opens

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the recording pill
- **THEN** it reads "Recording run, 24 minutes 31 seconds, 3.2 miles" and then the Pause button

### Requirement: Desktop navigates from an inset dusk panel
On desktop the shell SHALL show a dusk sidebar panel, rounded and inset 10dp from the window's edges: Feed, Explore, Clubs and You in 32dp rows with the selected one a violet pill, then a Your clubs section listing the athlete's clubs with their logos and names, each opening the club's page on the Clubs tab. A club whose discussions have threads that moved since the athlete last opened its Discussions on this computer SHALL show their number as a badge. Rows SHALL show a hover state. With no clubs the section SHALL NOT show.

#### Scenario: Opening a club
- **WHEN** the athlete clicks Bonneville Cycling in the panel
- **THEN** the Clubs tab shows that club's page

#### Scenario: Unread discussions
- **WHEN** three threads in Wasatch Trail Runners' Discussions moved since the athlete last opened them on this computer
- **THEN** its row shows 3, and the badge clears when they open Discussions

### Requirement: Narrow windows collapse the panel to icons
Under 840dp wide the panel SHALL collapse to a 64dp column of icons, the destinations then the clubs' logos, each with a tooltip naming it and, for clubs, an unread dot for a non-zero count. Hiding the sidebar SHALL remove the panel at any width, and showing it SHALL bring back the form its width calls for.

#### Scenario: A 760dp window
- **WHEN** the athlete narrows the window to 760dp
- **THEN** the panel shows icons only, and hovering the second club's logo shows "Bonneville Cycling"

### Requirement: The desktop toolbar
Across the content's top the desktop shell SHALL show one toolbar: the sidebar button, Back and Forward, the shown page's title once its large title has scrolled away, a search field reading "Find athletes" with its shortcut, and Add activity as the foundation's split button. Return in the search field SHALL open Find athletes with that query on the tab shown, or search again where it is already open. Pages SHALL NOT draw a second bar of their own above their large title; their actions SHALL sit in the toolbar after the title.

#### Scenario: Scrolling an activity
- **WHEN** the athlete scrolls an activity's page until its title passes under the toolbar
- **THEN** the toolbar shows the activity's title

#### Scenario: Searching from Clubs
- **WHEN** the athlete, on Clubs, types "sam" in the toolbar's field and presses Return
- **THEN** Find athletes opens on Clubs showing results for "sam"

#### Scenario: Forward
- **WHEN** the athlete goes back from an activity to the feed
- **THEN** Forward is enabled and returns to the activity

### Requirement: You is marked while the Inbox holds something
While the Inbox entry's count (`graph/people-inbox`) is above zero, You SHALL carry a mark in every shell, whether or not You is selected. A screen reader SHALL read the count with You.

#### Scenario: A mention arrives
- **WHEN** alice is on the feed and has one new mention
- **THEN** You carries the mark, and a screen reader reads "You, 1 in Inbox"

#### Scenario: Read
- **WHEN** nothing waits and she opens the Inbox with that mention
- **THEN** the mark goes

#### Scenario: Something still waits
- **WHEN** a follow request waits and she has seen every mention
- **THEN** the mark stays until she answers the request

#### Scenario: Signed out
- **WHEN** no one is signed in
- **THEN** nothing is marked

#### Scenario: Only likes
- **WHEN** nothing waits and all that is new is likes and reposts
- **THEN** nothing is marked

### Requirement: How the mark looks on each platform
On Android, on the web and in desktop's narrow panel the mark SHALL be a small dot at the picture's top corner, near-white in a ring of the bar's own colour. Where a narrow web window keeps You in its menu, the menu's button SHALL carry the dot. Desktop's wide panel SHALL show the count at the row's trailing end instead, as it does for clubs. On iOS it SHALL be the system's own badge with the count, on the tab bar and in the iPad's sidebar. Where new items number more than 100, the count SHALL read 100+.

#### Scenario: An Android phone
- **WHEN** the Inbox holds something on an Android phone
- **THEN** a near-white dot ringed in dusk sits at the corner of the picture on You

#### Scenario: Desktop's two panels
- **WHEN** the count is 3 and the athlete narrows the desktop window under 840dp
- **THEN** the 3 beside You becomes the dot

#### Scenario: An iPhone
- **WHEN** the count is 3 on an iPhone
- **THEN** the You tab has the system's badge with 3

### Requirement: When the mark is brought up to date
The count behind the mark SHALL be read when a session opens, when the app returns to the foreground, and at least every 5 minutes while it is in the foreground, and never while it is in the background. An answer given or items seen on this device SHALL change it at once. A read that fails SHALL leave the mark as it was. The profile's entry, the Inbox and the mark SHALL agree.

#### Scenario: Left open on a desktop
- **WHEN** the desktop app stays open and someone mentions alice
- **THEN** You is marked within about 5 minutes, without her doing anything

#### Scenario: Offline
- **WHEN** the count can't be read
- **THEN** the mark stays as it was and nothing says it failed
